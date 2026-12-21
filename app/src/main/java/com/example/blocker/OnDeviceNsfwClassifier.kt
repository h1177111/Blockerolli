package com.example.blocker

import android.content.Context
import android.content.res.AssetFileDescriptor
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/**
 * 100% on-device, offline LiteRT (TensorFlow Lite) classifier running the quantized
 * Yahoo OpenNSFW ResNet-50 model (assets/nsfw_open.tflite, ~5.95 MB, zero network access).
 *
 * Accessed strictly from BlockerAccessibilityService's single-threaded visualExecutor so
 * a single reusable direct ByteBuffer (~602 KB) and output array are allocated with zero
 * per-scan heap churn.
 */
class OnDeviceNsfwClassifier {
    companion object {
        private const val TAG = "BlockerNsfwMl"
        const val MODEL_ASSET_NAME = "nsfw_open.tflite"
        const val INPUT_SIZE = 224
        private const val PIXEL_BYTES = INPUT_SIZE * INPUT_SIZE * 3 * 4

        // Yahoo OpenNSFW Caffe/VGG channel means in BGR order.
        private const val MEAN_B = 103.939f
        private const val MEAN_G = 116.779f
        private const val MEAN_R = 123.68f
    }

    private var interpreter: Interpreter? = null
    private var assetFd: AssetFileDescriptor? = null
    private var modelStream: FileInputStream? = null
    private var loadAttempted: Boolean = false
    private val inputBuffer: ByteBuffer = ByteBuffer.allocateDirect(PIXEL_BYTES).apply {
        order(ByteOrder.nativeOrder())
    }
    private val outputScores: Array<FloatArray> = Array(1) { FloatArray(2) }

    fun ensureLoaded(context: Context): Boolean {
        if (interpreter != null) return true
        if (loadAttempted) return false
        loadAttempted = true
        return try {
            val fd = context.assets.openFd(MODEL_ASSET_NAME)
            val stream = FileInputStream(fd.fileDescriptor)
            val mapped = stream.channel.map(
                FileChannel.MapMode.READ_ONLY,
                fd.startOffset,
                fd.declaredLength
            )
            val options = Interpreter.Options().apply {
                setNumThreads(2)
            }
            val interp = Interpreter(mapped, options)
            assetFd = fd
            modelStream = stream
            interpreter = interp
            BlockerLog.d(TAG) { "Loaded on-device OpenNSFW LiteRT model" }
            true
        } catch (e: Exception) {
            BlockerLog.w(TAG, "On-device OpenNSFW model unavailable", e)
            close()
            false
        }
    }

    /**
     * Evaluates two non-squashed 224x224 square crops spanning the active viewport content
     * (upper-center & lower-center in portrait, or left-center & right-center in landscape).
     * Short-circuits immediately if the first tile already exceeds the sensitivity threshold.
     */
    fun analyzeFrame(
        context: Context,
        pixels: IntArray,
        width: Int,
        height: Int,
        sensitivity: VisualNuditySensitivity
    ): VisualNudityResult? {
        if (width < INPUT_SIZE || height < INPUT_SIZE || pixels.size < width * height) {
            return null
        }
        if (!ensureLoaded(context)) return null
        val interp = interpreter ?: return null

        val tiles = buildCropTiles(width, height)
        var maxScore = 0f
        var bestBounds: NormalizedRect? = null

        for (tile in tiles) {
            val score = runCropInference(interp, pixels, width, tile.cropX, tile.cropY)
            if (score > maxScore) {
                maxScore = score
                bestBounds = tile.bounds
            }
            val decision = VisualNudityDetector.evaluateNsfwScore(score, sensitivity, tile.bounds)
            if (decision.detected) {
                return decision
            }
        }
        return VisualNudityDetector.evaluateNsfwScore(maxScore, sensitivity, bestBounds)
    }

    private data class CropTile(
        val cropX: Int,
        val cropY: Int,
        val bounds: NormalizedRect
    )

    private fun buildCropTiles(width: Int, height: Int): List<CropTile> {
        val invW = 1f / width.toFloat()
        val invH = 1f / height.toFloat()

        if (height >= width + 64) {
            // Portrait viewport (e.g. 224x448): skip top URL/status bar and bottom nav bar
            val x = ((width - INPUT_SIZE) / 2).coerceAtLeast(0)
            val topY = (height * 0.12f).toInt().coerceIn(0, height - INPUT_SIZE)
            val botY = (height * 0.88f - INPUT_SIZE).toInt().coerceIn(0, height - INPUT_SIZE)
            val t1 = CropTile(
                cropX = x,
                cropY = topY,
                bounds = NormalizedRect(
                    left = (x * invW).coerceIn(0f, 1f),
                    top = (topY * invH).coerceIn(0f, 1f),
                    right = ((x + INPUT_SIZE) * invW).coerceIn(0f, 1f),
                    bottom = ((topY + INPUT_SIZE) * invH).coerceIn(0f, 1f)
                )
            )
            if (botY - topY < 32) return listOf(t1)
            val t2 = CropTile(
                cropX = x,
                cropY = botY,
                bounds = NormalizedRect(
                    left = (x * invW).coerceIn(0f, 1f),
                    top = (botY * invH).coerceIn(0f, 1f),
                    right = ((x + INPUT_SIZE) * invW).coerceIn(0f, 1f),
                    bottom = ((botY + INPUT_SIZE) * invH).coerceIn(0f, 1f)
                )
            )
            return listOf(t1, t2)
        }

        if (width >= height + 64) {
            // Landscape viewport (e.g. 448x224)
            val y = ((height - INPUT_SIZE) / 2).coerceAtLeast(0)
            val leftX = (width * 0.12f).toInt().coerceIn(0, width - INPUT_SIZE)
            val rightX = (width * 0.88f - INPUT_SIZE).toInt().coerceIn(0, width - INPUT_SIZE)
            val t1 = CropTile(
                cropX = leftX,
                cropY = y,
                bounds = NormalizedRect(
                    left = (leftX * invW).coerceIn(0f, 1f),
                    top = (y * invH).coerceIn(0f, 1f),
                    right = ((leftX + INPUT_SIZE) * invW).coerceIn(0f, 1f),
                    bottom = ((y + INPUT_SIZE) * invH).coerceIn(0f, 1f)
                )
            )
            if (rightX - leftX < 32) return listOf(t1)
            val t2 = CropTile(
                cropX = rightX,
                cropY = y,
                bounds = NormalizedRect(
                    left = (rightX * invW).coerceIn(0f, 1f),
                    top = (y * invH).coerceIn(0f, 1f),
                    right = ((rightX + INPUT_SIZE) * invW).coerceIn(0f, 1f),
                    bottom = ((y + INPUT_SIZE) * invH).coerceIn(0f, 1f)
                )
            )
            return listOf(t1, t2)
        }

        val cx = ((width - INPUT_SIZE) / 2).coerceAtLeast(0)
        val cy = ((height - INPUT_SIZE) / 2).coerceAtLeast(0)
        return listOf(
            CropTile(
                cropX = cx,
                cropY = cy,
                bounds = NormalizedRect(0.06f, 0.14f, 0.94f, 0.86f)
            )
        )
    }

    private fun runCropInference(
        interp: Interpreter,
        pixels: IntArray,
        stride: Int,
        cropX: Int,
        cropY: Int
    ): Float {
        inputBuffer.rewind()
        for (y in 0 until INPUT_SIZE) {
            val rowOffset = (cropY + y) * stride + cropX
            for (x in 0 until INPUT_SIZE) {
                val argb = pixels[rowOffset + x]
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                inputBuffer.putFloat(b.toFloat() - MEAN_B)
                inputBuffer.putFloat(g.toFloat() - MEAN_G)
                inputBuffer.putFloat(r.toFloat() - MEAN_R)
            }
        }
        inputBuffer.rewind()
        outputScores[0][0] = 0f
        outputScores[0][1] = 0f
        interp.run(inputBuffer, outputScores)
        val nsfwProb = outputScores[0][1]
        return if (nsfwProb.isNaN()) 0f else nsfwProb.coerceIn(0f, 1f)
    }

    fun close() {
        try {
            interpreter?.close()
        } catch (_: Exception) {
        }
        interpreter = null
        try {
            modelStream?.close()
        } catch (_: Exception) {
        }
        modelStream = null
        try {
            assetFd?.close()
        } catch (_: Exception) {
        }
        assetFd = null
        loadAttempted = false
    }
}
