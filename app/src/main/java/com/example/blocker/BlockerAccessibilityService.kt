package com.example.blocker

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.annotation.TargetApi
import android.content.ComponentCallbacks2
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.HardwareRenderer
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RenderNode
import android.graphics.Typeface
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class BlockerAccessibilityService : AccessibilityService() {
    companion object {
        private const val TAG = "BlockerAccessibility"
        private const val VISUAL_SHORT_SIDE = 224
        private const val VISUAL_LONG_SIDE = 448
        private const val VISUAL_SCAN_INTERVAL_MS = 2200L
        private const val VISUAL_DELAYED_RESCAN_MS = 2300L
        private const val VISUAL_DISMISS_COOLDOWN_MS = 6000L

        @Volatile
        private var activeInstance: BlockerAccessibilityService? = null

        @Volatile
        private var suppressRedirectsUntil: Long = 0L

        fun suppressRedirectsFor(durationMillis: Long) {
            val until = System.currentTimeMillis() + durationMillis.coerceAtLeast(0L)
            if (until > suppressRedirectsUntil) {
                suppressRedirectsUntil = until
            }
        }

        fun requestGoHome(): Boolean {
            val svc = activeInstance ?: return false
            return try {
                svc.performGlobalAction(GLOBAL_ACTION_HOME)
            } catch (_: Exception) {
                false
            }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val visualExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "blockerolli-visual-shield").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    }
    private val visualScanInFlight = AtomicBoolean(false)
    @Volatile
    private var serviceDestroyed: Boolean = false
    private var wm: WindowManager? = null
    private var powerManager: PowerManager? = null
    private var overlayView: View? = null
    private var overlayIsVisual: Boolean = false
    private var overlayPackage: String = ""
    private var lastOverlayRect: Rect? = null
    private var lastOverlayReason: String = ""
    private var lastSettingsBounceAt: Long = 0L
    @Volatile
    private var lastSeenPackage: String = ""
    @Volatile
    private var lastVisualScanAt: Long = 0L
    @Volatile
    private var visualDismissCooldownUntil: Long = 0L

    // Accessed strictly on visualExecutor (single thread) so zero per-scan allocations occur.
    private val visualPixelBuffer = IntArray(VISUAL_SHORT_SIDE * VISUAL_LONG_SIDE)
    private var visualCaptureWidth: Int = VISUAL_SHORT_SIDE
    private var visualCaptureHeight: Int = VISUAL_LONG_SIDE
    private val visualDstRect = Rect(0, 0, VISUAL_SHORT_SIDE, VISUAL_LONG_SIDE)
    private val visualScalePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var visualImageReader: ImageReader? = null
    private var visualReaderW: Int = 0
    private var visualReaderH: Int = 0
    private var visualHardwareRenderer: Any? = null
    private var visualRenderNode: Any? = null
    private var gpuDownscaleDisabled: Boolean = false
    private val nsfwClassifier = OnDeviceNsfwClassifier()
    @Volatile
    private var visualRendererAllocated: Boolean = false

    private val delayedVisualScanRunnable = Runnable {
        val pkg = lastSeenPackage
        if (!serviceDestroyed && pkg.isNotEmpty() && !AppRules.isProtectedApp(this, pkg)) {
            maybeScanVisualNudity(pkg, AppRules.systemProtectedPackages(this))
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceDestroyed = false
        activeInstance = this
        wm = getSystemService(WindowManager::class.java)
        powerManager = getSystemService(PowerManager::class.java)
        BlockerLog.d(TAG) { "Accessibility service connected" }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root = rootInActiveWindow
        try {
            handleAccessibilityEvent(event, root)
        } finally {
            if (root != null && Build.VERSION.SDK_INT < 33) {
                try {
                    @Suppress("DEPRECATION")
                    root.recycle()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun handleAccessibilityEvent(event: AccessibilityEvent?, root: AccessibilityNodeInfo?) {
        val pkg = (event?.packageName ?: root?.packageName)?.toString().orEmpty()
        lastSeenPackage = pkg
        if (pkg.isEmpty() || AppRules.isProtectedApp(this, pkg)) {
            removeOverlay()
            return
        }
        if (overlayView != null && overlayPackage.isNotEmpty() && overlayPackage != pkg) {
            removeOverlay()
        }

        if (root != null && pkg.lowercase() in SettingsGuardPolicy.settingsAndInstallerPackages) {
            val texts = collectWindowTexts(root)
            val slowState = SlowUnlockManager.getState(this)
            val isSlowReady = slowState.duration != SlowUnlockDuration.OFF &&
                slowState.status == SlowUnlockStatus.READY
            val isDeviceAdminActivating = !UninstallGuard.isActive(this) &&
                SetupPrefs.isDeviceAdminActivationPending(this)
            val action = SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = pkg,
                windowTexts = texts,
                guardEnabled = SetupPrefs.isSettingsGuardEnabled(this),
                isSlowUnlockReady = isSlowReady,
                isMaintenancePauseActive = SetupPrefs.isSettingsMaintenancePauseActive(this),
                isDeviceAdminActivationPending = isDeviceAdminActivating
            )
            if (action == SettingsGuardAction.BLOCK_SETTINGS_TAMPER) {
                removeOverlay()
                val now = System.currentTimeMillis()
                if (now - lastSettingsBounceAt > 1800L) {
                    lastSettingsBounceAt = now
                    BlockerLog.d(TAG) { "Settings tamper guard bounced pkg=$pkg" }
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    if (Settings.canDrawOverlays(this)) {
                        val intent = Intent(this, BlockActivity::class.java).apply {
                            putExtra(BlockActivity.EXTRA_HOST, getString(R.string.settings_guard_reason))
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                            )
                        }
                        try {
                            startActivity(intent)
                        } catch (_: Exception) {
                        }
                    }
                }
                return
            }
        }

        val enforcement = AppBlockerEngine.onAccessibilityPackage(
            context = this,
            rawPkg = pkg,
            onForceHome = {
                try {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                } catch (_: Exception) {
                }
            },
            onFallbackOverlay = { label, isStrictBlock ->
                showCoverOverlay(
                    bounds = Rect(),
                    reason = label,
                    fullScreen = true,
                    pkg = pkg,
                    isVisual = false
                )
                if (isStrictBlock) {
                    try {
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    } catch (_: Exception) {
                    }
                }
            }
        )
        if (enforcement == AppBlockerEngine.EnforcementOutcome.BLOCKED) {
            mainHandler.removeCallbacks(delayedVisualScanRunnable)
            return
        }
        if (enforcement == AppBlockerEngine.EnforcementOutcome.DELAYED) {
            mainHandler.removeCallbacks(delayedVisualScanRunnable)
            val delayedPkg = pkg
            mainHandler.postDelayed({
                if (!serviceDestroyed &&
                    !BlockActivity.isVisible &&
                    lastSeenPackage.equals(delayedPkg, ignoreCase = true) &&
                    AppRules.getMode(this, delayedPkg) != AppMode.ALLOW &&
                    !AppRules.hasTempAllow(this, delayedPkg)
                ) {
                    try {
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    } catch (_: Exception) {
                    }
                    showCoverOverlay(
                        bounds = Rect(),
                        reason = AppRules.labelForPackage(this, delayedPkg),
                        fullScreen = true,
                        pkg = delayedPkg,
                        isVisual = false
                    )
                }
            }, 450L)
            return
        }

        if (!SetupPrefs.isScreenShieldEnabled(this) || root == null) {
            removeOverlay()
            mainHandler.removeCallbacks(delayedVisualScanRunnable)
            if (visualRendererAllocated) scheduleReleaseVisualRenderer()
            return
        }

        val personalKeywords = SetupPrefs.getPersonalKeywords(this)
        val extraProtected = AppRules.systemProtectedPackages(this)
        val blockWebProxies = SetupPrefs.isBlockWebProxiesEnabled(this)
        val scanResult = scanWindowForMatch(root, pkg, personalKeywords, extraProtected, blockWebProxies)
        val match = scanResult.match
        if (match == null) {
            if (!overlayIsVisual || event?.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                removeOverlay()
            }
            if (!scanResult.hasPasswordField && !scanResult.isStrictMedicalVisualPage) {
                maybeScanVisualNudity(pkg, extraProtected)
                scheduleDelayedVisualRescan(pkg, extraProtected)
            } else {
                mainHandler.removeCallbacks(delayedVisualScanRunnable)
            }
            return
        }
        mainHandler.removeCallbacks(delayedVisualScanRunnable)

        val now = System.currentTimeMillis()
        BlockerLog.d(TAG) { "Screen Shield action=${match.decision.action} pkg=$pkg reason=${match.decision.reason}" }
        when (match.decision.action) {
            GuardActionType.COVER_SETTINGS_TOGGLE -> {
                if (now - lastSettingsBounceAt > 1500L) {
                    lastSettingsBounceAt = now
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }
                showCoverOverlay(match.bounds, match.decision.reason, fullScreen = true, pkg = pkg, isVisual = false)
            }
            GuardActionType.COVER_NODE -> {
                showCoverOverlay(match.bounds, match.decision.reason, fullScreen = false, pkg = pkg, isVisual = false)
            }
            GuardActionType.REDIRECT_BLOCK -> {
                removeOverlay()
                if (now >= suppressRedirectsUntil && !BlockActivity.isVisible && now - lastSettingsBounceAt > 2000L) {
                    lastSettingsBounceAt = now
                    val intent = Intent(this, BlockActivity::class.java).apply {
                        putExtra(BlockActivity.EXTRA_HOST, match.decision.reason)
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        )
                    }
                    try {
                        startActivity(intent)
                    } catch (_: Exception) {
                        showCoverOverlay(match.bounds, match.decision.reason, fullScreen = true, pkg = pkg, isVisual = false)
                    }
                }
            }
            GuardActionType.NONE -> removeOverlay()
        }
    }

    private fun scheduleDelayedVisualRescan(pkg: String, extraProtected: Set<String>) {
        if (serviceDestroyed || Build.VERSION.SDK_INT < 30) return
        if (!SetupPrefs.isVisualNudityShieldEnabled(this)) return
        val isRestricted = AppRules.getMode(this, pkg) != AppMode.ALLOW
        if (!ContentGuardPolicy.shouldVisualScan(pkg, extraProtected, isUserRestrictedApp = isRestricted)) return
        mainHandler.removeCallbacks(delayedVisualScanRunnable)
        mainHandler.postDelayed(delayedVisualScanRunnable, VISUAL_DELAYED_RESCAN_MS)
    }

    private fun maybeScanVisualNudity(pkg: String, extraProtected: Set<String>) {
        if (serviceDestroyed || Build.VERSION.SDK_INT < 30) return
        if (!SetupPrefs.isVisualNudityShieldEnabled(this)) {
            if (visualRendererAllocated) scheduleReleaseVisualRenderer()
            return
        }
        val pm = powerManager ?: getSystemService(PowerManager::class.java)?.also { powerManager = it }
        if (pm != null && !pm.isInteractive) return
        if (overlayView != null || BlockActivity.isVisible) return

        val now = System.currentTimeMillis()
        if (now < visualDismissCooldownUntil) return
        if (now - lastVisualScanAt < VISUAL_SCAN_INTERVAL_MS) return

        val isRestricted = AppRules.getMode(this, pkg, now) != AppMode.ALLOW
        if (!ContentGuardPolicy.shouldVisualScan(pkg, extraProtected, isUserRestrictedApp = isRestricted)) {
            return
        }
        if (!visualScanInFlight.compareAndSet(false, true)) return
        lastVisualScanAt = now
        captureAndAnalyzeVisualNudity(pkg)
    }

    @TargetApi(30)
    private fun captureAndAnalyzeVisualNudity(pkg: String) {
        try {
            val sensitivity = SetupPrefs.getVisualNuditySensitivity(this)
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                visualExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        var hwBitmap: Bitmap? = null
                        val hwBuffer = screenshot.hardwareBuffer
                        try {
                            if (serviceDestroyed) return
                            hwBitmap = Bitmap.wrapHardwareBuffer(hwBuffer, screenshot.colorSpace)
                            if (hwBitmap != null && downscaleIntoVisualBuffer(hwBitmap)) {
                                visualRendererAllocated = true
                                val analysis = nsfwClassifier.analyzeFrame(
                                    context = this@BlockerAccessibilityService,
                                    pixels = visualPixelBuffer,
                                    width = visualCaptureWidth,
                                    height = visualCaptureHeight,
                                    sensitivity = sensitivity
                                )
                                val normBounds = analysis?.bounds
                                if (analysis != null && analysis.detected && normBounds != null &&
                                    !serviceDestroyed &&
                                    lastSeenPackage == pkg &&
                                    !BlockActivity.isVisible
                                ) {
                                    val dm = resources.displayMetrics
                                    val rect = Rect(
                                        (normBounds.left * dm.widthPixels).toInt(),
                                        (normBounds.top * dm.heightPixels).toInt(),
                                        (normBounds.right * dm.widthPixels).toInt(),
                                        (normBounds.bottom * dm.heightPixels).toInt()
                                    )
                                    BlockerLog.d(TAG) { "Visual Nudity Shield (ML) matched pkg=$pkg" }
                                    showCoverOverlay(
                                        bounds = rect,
                                        reason = getString(R.string.shield_nudity_reason),
                                        fullScreen = false,
                                        pkg = pkg,
                                        isVisual = true
                                    )
                                }
                            }
                        } catch (_: Exception) {
                        } finally {
                            try {
                                hwBitmap?.recycle()
                            } catch (_: Exception) {
                            }
                            try {
                                hwBuffer.close()
                            } catch (_: Exception) {
                            }
                            visualScanInFlight.set(false)
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        visualScanInFlight.set(false)
                    }
                }
            )
        } catch (_: Exception) {
            visualScanInFlight.set(false)
        }
    }

    // Runs strictly on visualExecutor. Downscales the hardware bitmap into a reusable 224x448
    // (portrait) or 448x224 (landscape) pixel buffer (~401 KB) for aspect-preserving 224x224 ML tiles.
    @TargetApi(30)
    private fun downscaleIntoVisualBuffer(hwBitmap: Bitmap): Boolean {
        val landscape = hwBitmap.width > hwBitmap.height
        val targetW = if (landscape) VISUAL_LONG_SIDE else VISUAL_SHORT_SIDE
        val targetH = if (landscape) VISUAL_SHORT_SIDE else VISUAL_LONG_SIDE
        visualCaptureWidth = targetW
        visualCaptureHeight = targetH
        visualDstRect.set(0, 0, targetW, targetH)

        if (!gpuDownscaleDisabled && downscaleViaGpu(hwBitmap, targetW, targetH)) {
            if (bufferHasVisiblePixels(targetW * targetH)) {
                return true
            }
            // Some OEM GPUs return a blank ImageReader frame from HardwareRenderer; switch cleanly to RGB_565 copy.
            gpuDownscaleDisabled = true
            releaseGpuObjectsLocked()
        }

        var softBitmap: Bitmap? = null
        var scaledBitmap: Bitmap? = null
        return try {
            softBitmap = hwBitmap.copy(Bitmap.Config.RGB_565, false) ?: return false
            scaledBitmap = Bitmap.createScaledBitmap(softBitmap, targetW, targetH, true)
            scaledBitmap.getPixels(visualPixelBuffer, 0, targetW, 0, 0, targetW, targetH)
            bufferHasVisiblePixels(targetW * targetH)
        } catch (_: Exception) {
            false
        } finally {
            try {
                scaledBitmap?.recycle()
            } catch (_: Exception) {
            }
            try {
                softBitmap?.recycle()
            } catch (_: Exception) {
            }
        }
    }

    private fun bufferHasVisiblePixels(count: Int): Boolean {
        val step = (count / 64).coerceAtLeast(1)
        var i = 0
        while (i < count) {
            if ((visualPixelBuffer[i] and 0x00FFFFFF) != 0) return true
            i += step
        }
        return false
    }

    @TargetApi(30)
    private fun downscaleViaGpu(hwBitmap: Bitmap, targetW: Int, targetH: Int): Boolean {
        return try {
            if (visualReaderW != targetW || visualReaderH != targetH) {
                releaseGpuObjectsLocked()
            }
            val reader = visualImageReader ?: ImageReader.newInstance(
                targetW,
                targetH,
                PixelFormat.RGBA_8888,
                2
            ).also {
                visualImageReader = it
                visualReaderW = targetW
                visualReaderH = targetH
            }
            val node = (visualRenderNode as? RenderNode) ?: RenderNode("BlockerVisualDownscale").apply {
                setPosition(0, 0, targetW, targetH)
            }.also { visualRenderNode = it }
            val renderer = (visualHardwareRenderer as? HardwareRenderer) ?: HardwareRenderer().apply {
                setSurface(reader.surface)
                setContentRoot(node)
            }.also { visualHardwareRenderer = it }
            visualRendererAllocated = true

            val canvas = node.beginRecording(targetW, targetH)
            try {
                canvas.drawBitmap(hwBitmap, null, visualDstRect, visualScalePaint)
            } finally {
                node.endRecording()
            }
            renderer.createRenderRequest()
                .setWaitForPresent(true)
                .syncAndDraw()

            val image = reader.acquireLatestImage() ?: return false
            try {
                val plane = image.planes[0]
                val buf = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                var outIdx = 0
                for (y in 0 until targetH) {
                    val rowBase = y * rowStride
                    for (x in 0 until targetW) {
                        val offset = rowBase + x * pixelStride
                        val r = buf.get(offset).toInt() and 0xFF
                        val g = buf.get(offset + 1).toInt() and 0xFF
                        val b = buf.get(offset + 2).toInt() and 0xFF
                        val a = buf.get(offset + 3).toInt() and 0xFF
                        visualPixelBuffer[outIdx++] = (a shl 24) or (r shl 16) or (g shl 8) or b
                    }
                }
                true
            } finally {
                image.close()
            }
        } catch (_: Exception) {
            releaseGpuObjectsLocked()
            false
        }
    }

    private fun releaseGpuObjectsLocked() {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                (visualHardwareRenderer as? HardwareRenderer)?.destroy()
            } catch (_: Exception) {
            }
            try {
                (visualRenderNode as? RenderNode)?.discardDisplayList()
            } catch (_: Exception) {
            }
        }
        visualHardwareRenderer = null
        visualRenderNode = null
        try {
            visualImageReader?.close()
        } catch (_: Exception) {
        }
        visualImageReader = null
        visualReaderW = 0
        visualReaderH = 0
    }

    private fun scheduleReleaseVisualRenderer() {
        if (!visualRendererAllocated) return
        try {
            visualExecutor.execute { releaseVisualRendererLocked() }
        } catch (_: Exception) {
        }
    }

    private fun releaseVisualRendererLocked() {
        visualRendererAllocated = false
        releaseGpuObjectsLocked()
        nsfwClassifier.close()
    }

    private data class NodeMatch(
        val decision: GuardDecision,
        val bounds: Rect
    )

    private data class WindowScanResult(
        val match: NodeMatch?,
        val hasPasswordField: Boolean,
        val isStrictMedicalVisualPage: Boolean
    )

    private fun collectWindowTexts(root: AccessibilityNodeInfo): List<String> {
        val result = ArrayList<String>(48)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 180) {
            val node = queue.removeFirst()
            visited++
            node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add(it) }
            node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add(it) }
            val count = node.childCount
            for (i in 0 until count) {
                val child = node.getChild(i) ?: continue
                queue.addLast(child)
            }
            if (node !== root && Build.VERSION.SDK_INT < 33) {
                try {
                    @Suppress("DEPRECATION")
                    node.recycle()
                } catch (_: Exception) {
                }
            }
        }
        while (queue.isNotEmpty()) {
            val leftover = queue.removeFirst()
            if (leftover !== root && Build.VERSION.SDK_INT < 33) {
                try {
                    @Suppress("DEPRECATION")
                    leftover.recycle()
                } catch (_: Exception) {
                }
            }
        }
        return result
    }

    private fun scanWindowForMatch(
        root: AccessibilityNodeInfo,
        pkg: String,
        personalKeywords: Set<String>,
        extraProtectedPackages: Set<String>,
        blockWebProxies: Boolean
    ): WindowScanResult {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        var bestMatch: NodeMatch? = null
        var hasPasswordField = false
        var isStrictMedicalVisualPage = false

        while (queue.isNotEmpty() && visited < 250) {
            val node = queue.removeFirst()
            visited++

            val isPwd = node.isPassword || ContentGuardPolicy.isPasswordInputType(node.inputType)
            if (isPwd) {
                hasPasswordField = true
            } else {
                val text = buildString {
                    node.text?.let { append(it).append(' ') }
                    node.contentDescription?.let { append(it) }
                }.trim()
                if (text.isNotEmpty()) {
                    if (!isStrictMedicalVisualPage && ContentGuardPolicy.isStrictMedicalVisualContext(text)) {
                        isStrictMedicalVisualPage = true
                    }
                    if (bestMatch == null) {
                        val decision = ContentGuardPolicy.evaluateNode(
                            packageName = pkg,
                            rawText = text,
                            isPassword = false,
                            inputType = node.inputType,
                            personalKeywords = personalKeywords,
                            extraProtectedPackages = extraProtectedPackages,
                            blockWebProxies = blockWebProxies
                        )
                        if (decision.action != GuardActionType.NONE) {
                            val rect = findContainerBounds(node)
                            bestMatch = NodeMatch(decision, rect)
                        }
                    }
                }
            }

            if (bestMatch == null) {
                val count = node.childCount
                for (i in 0 until count) {
                    val child = node.getChild(i) ?: continue
                    queue.addLast(child)
                }
            }

            if (node !== root && Build.VERSION.SDK_INT < 33) {
                try {
                    @Suppress("DEPRECATION")
                    node.recycle()
                } catch (_: Exception) {
                }
            }
        }

        while (queue.isNotEmpty()) {
            val leftover = queue.removeFirst()
            if (leftover !== root && Build.VERSION.SDK_INT < 33) {
                try {
                    @Suppress("DEPRECATION")
                    leftover.recycle()
                } catch (_: Exception) {
                }
            }
        }

        return WindowScanResult(bestMatch, hasPasswordField, isStrictMedicalVisualPage)
    }

    private fun findContainerBounds(node: AccessibilityNodeInfo): Rect {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        val dm = resources.displayMetrics
        val minCoverHeight = UiStyle.dp(this, 140f)
        val maxCoverHeight = (dm.heightPixels * 0.78f).toInt()

        var current: AccessibilityNodeInfo? = node
        var climbed = 0
        while (current != null && climbed < 3 && rect.height() < minCoverHeight) {
            val parent = try {
                current.parent
            } catch (_: Exception) {
                null
            }
            if (current !== node && Build.VERSION.SDK_INT < 33) {
                try {
                    @Suppress("DEPRECATION")
                    current.recycle()
                } catch (_: Exception) {
                }
            }
            if (parent == null) break
            val pRect = Rect()
            parent.getBoundsInScreen(pRect)
            if (pRect.height() in minCoverHeight..maxCoverHeight && pRect.width() > 0) {
                rect.set(pRect)
                if (Build.VERSION.SDK_INT < 33) {
                    try {
                        @Suppress("DEPRECATION")
                        parent.recycle()
                    } catch (_: Exception) {
                    }
                }
                break
            }
            current = parent
            climbed++
        }
        if (current != null && current !== node && Build.VERSION.SDK_INT < 33) {
            try {
                @Suppress("DEPRECATION")
                current.recycle()
            } catch (_: Exception) {
            }
        }
        return rect
    }

    private fun showCoverOverlay(
        bounds: Rect,
        reason: String,
        fullScreen: Boolean,
        pkg: String,
        isVisual: Boolean
    ) {
        mainHandler.post {
            if (serviceDestroyed) return@post
            val windowManager = wm ?: getSystemService(WindowManager::class.java)?.also { wm = it } ?: return@post
            val validCard = !fullScreen && bounds.width() > 40 && bounds.height() > 40
            if (overlayView != null && lastOverlayReason == reason && lastOverlayRect == bounds) {
                return@post
            }
            removeOverlayImmediate()

            val p = UiStyle.palette(this)
            val dp12 = UiStyle.dp(this, 12f)
            val dp16 = UiStyle.dp(this, 16f)

            val badge = UiStyle.statusBadge(this, reason, p.tertiaryContainer, p.onTertiaryContainer)
            val title = TextView(this).apply {
                text = getString(R.string.shield_covered_title)
                textSize = 18f
                setTextColor(p.onSurface)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(0, dp12, 0, dp12 / 2)
            }
            val sub = TextView(this).apply {
                text = if (fullScreen) {
                    getString(R.string.shield_locked_sub)
                } else {
                    getString(R.string.shield_scroll_sub)
                }
                textSize = 13f
                setTextColor(p.onSurfaceVariant)
                setLineSpacing(0f, 1.3f)
                setPadding(0, 0, 0, dp12)
            }
            val openBtn = UiStyle.chipButton(this, getString(R.string.block_open_app), p.primary, p.onPrimary).apply {
                setOnClickListener {
                    removeOverlayImmediate()
                    startActivity(
                        Intent(this@BlockerAccessibilityService, BlockActivity::class.java)
                            .putExtra(BlockActivity.EXTRA_HOST, reason)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    )
                }
            }
            val dismissBtn = UiStyle.chipButton(
                this,
                getString(if (fullScreen) R.string.shield_go_back else R.string.shield_dismiss),
                p.surfaceContainerHigh,
                p.onSurfaceVariant,
                p.outline
            ).apply {
                setOnClickListener {
                    if (isVisual) {
                        visualDismissCooldownUntil = System.currentTimeMillis() + VISUAL_DISMISS_COOLDOWN_MS
                    }
                    removeOverlayImmediate()
                    if (fullScreen) performGlobalAction(GLOBAL_ACTION_BACK)
                }
            }
            val btnRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(openBtn)
                addView(
                    dismissBtn,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = dp12 }
                )
            }

            val card = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 18f, strokeColor = p.outline).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(badge, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
                addView(title)
                addView(sub)
                addView(btnRow)
            }

            @SuppressLint("RtlHardcoded")
            val topLeftGravity = Gravity.TOP or Gravity.LEFT
            val lp = WindowManager.LayoutParams().apply {
                type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                format = PixelFormat.TRANSLUCENT
                flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                if (validCard) {
                    gravity = topLeftGravity
                    x = bounds.left.coerceAtLeast(0)
                    y = bounds.top.coerceAtLeast(0)
                    width = bounds.width().coerceAtLeast(UiStyle.dp(this@BlockerAccessibilityService, 220f))
                    height = bounds.height().coerceAtLeast(UiStyle.dp(this@BlockerAccessibilityService, 170f))
                } else {
                    gravity = Gravity.CENTER
                    val dm = resources.displayMetrics
                    width = (dm.widthPixels - 2 * dp16).coerceAtLeast(UiStyle.dp(this@BlockerAccessibilityService, 260f))
                    height = WindowManager.LayoutParams.WRAP_CONTENT
                }
            }

            val container = LinearLayout(this).apply {
                setBackgroundColor(0x00000000)
                gravity = Gravity.CENTER
                addView(
                    card,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        if (validCard) LinearLayout.LayoutParams.MATCH_PARENT else LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }

            try {
                windowManager.addView(container, lp)
                overlayView = container
                overlayIsVisual = isVisual
                overlayPackage = pkg
                lastOverlayRect = Rect(bounds)
                lastOverlayReason = reason
            } catch (_: Exception) {
                overlayView = null
                overlayIsVisual = false
                overlayPackage = ""
            }
        }
    }

    private fun removeOverlay() {
        mainHandler.post { removeOverlayImmediate() }
    }

    private fun removeOverlayImmediate() {
        val current = overlayView ?: return
        overlayView = null
        overlayIsVisual = false
        overlayPackage = ""
        lastOverlayRect = null
        lastOverlayReason = ""
        try {
            wm?.removeView(current)
        } catch (_: Exception) {
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE) {
            scheduleReleaseVisualRenderer()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        scheduleReleaseVisualRenderer()
    }

    override fun onInterrupt() {
        removeOverlay()
    }

    override fun onDestroy() {
        serviceDestroyed = true
        if (activeInstance === this) {
            activeInstance = null
        }
        mainHandler.removeCallbacksAndMessages(null)
        try {
            visualExecutor.execute { releaseVisualRendererLocked() }
        } catch (_: Exception) {
        }
        visualExecutor.shutdown()
        removeOverlayImmediate()
        wm = null
        powerManager = null
        super.onDestroy()
    }
}
