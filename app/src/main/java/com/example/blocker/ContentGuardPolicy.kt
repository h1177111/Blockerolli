package com.example.blocker

enum class GuardActionType {
    NONE,
    COVER_NODE,
    COVER_SETTINGS_TOGGLE,
    REDIRECT_BLOCK
}

data class GuardDecision(
    val action: GuardActionType,
    val reason: String = ""
)

enum class VisualNuditySensitivity(val level: Int) {
    LOW(0),
    MEDIUM(1),
    HIGH(2);

    companion object {
        fun fromName(raw: String?): VisualNuditySensitivity = when (raw?.uppercase()) {
            "LOW" -> LOW
            "HIGH" -> HIGH
            else -> MEDIUM
        }
    }
}

data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

data class VisualNudityResult(
    val detected: Boolean,
    val skinRatio: Float,
    val largestClusterRatio: Float,
    val bounds: NormalizedRect? = null
)

object ContentGuardPolicy {
    val xPackages: Set<String> = setOf(
        "com.twitter.android",
        "com.twitter.android.lite"
    )

    val redditPackages: Set<String> = setOf(
        "com.reddit.frontpage",
        "ml.docilealligator.infinityforreddit"
    )

    val browserPackages: Set<String> = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "org.mozilla.firefox",
        "com.sec.android.app.sbrowser",
        "com.brave.browser",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.duckduckgo.mobile.android"
    )

    val visualScanPackages: Set<String> =
        xPackages + redditPackages + browserPackages + setOf(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.instagram.android",
            "com.instagram.barcelona",
            "com.snapchat.android",
            "com.discord",
            "org.telegram.messenger",
            "org.thunderdog.challegram",
            "com.tumblr",
            "com.pinterest",
            "com.vkontakte.android",
            "com.facebook.katana",
            "com.facebook.lite",
            "xyz.blueskyweb.app"
        )

    private val xSettingsToggles: List<String> = listOf(
        "display media that may contain sensitive content",
        "mark media you post as having material that may be sensitive",
        "hide sensitive content"
    )

    private val xSensitiveWarnings: List<String> = listOf(
        "the following media includes potentially sensitive content",
        "this post may contain sensitive content",
        "content warning: adult content",
        "content warning: nudity",
        "potentially sensitive content",
        "age-restricted adult content",
        "sensitive content"
    )

    private val redditSettingsToggles: List<String> = listOf(
        "show mature content",
        "i'm over 18",
        "blur mature (18+)",
        "blur mature images"
    )

    private val redditNsfwMarkers: List<String> = listOf(
        "nsfw",
        "18+",
        "mature content",
        "this community has mature content",
        "you must be 18+"
    )

    private val adultKeywords: List<String> = listOf(
        "porn",
        "pornhub",
        "xvideos",
        "xnxx",
        "xhamster",
        "redtube",
        "onlyfans",
        "chaturbate",
        "camgirl",
        "hentai",
        "nsfw",
        "xxx"
    )

    private val nudityPhrases: List<String> = listOf(
        "explicit nudity",
        "full nudity",
        "graphic nudity",
        "uncensored nudity",
        "nudity warning",
        "contains nudity",
        "nude photo",
        "nude photos",
        "nude video",
        "nude pic",
        "nude pics",
        "send nudes",
        "leaked nudes",
        "naked girl",
        "naked woman",
        "naked man",
        "erotic video",
        "adult video",
        "sex video",
        "desnudo",
        "desnuda",
        "contenido explícito",
        "contenido explicito",
        "содержит наготу",
        "обнаженн",
        "إباحي",
        "محتوى للبالغين",
        "محتوى حساس",
        "فحش",
        "بے حیائی",
        "telanjang",
        "konten dewasa",
        "hubad"
    )

    private val safeHealthContexts: List<String> = listOf(
        "health",
        "medical",
        "doctor",
        "clinic",
        "hospital",
        "therapy",
        "counseling",
        "counselling",
        "crisis",
        "helpline",
        "988",
        "education",
        "biology",
        "symptom",
        "dermatology",
        "mammogram",
        "breastfeeding",
        "anatomy",
        "gynecology",
        "urology",
        "breast cancer",
        "skin rash",
        "first aid",
        "pediatric",
        "obstetrics",
        "prenatal",
        "postpartum"
    )

    fun isSafeHealthContext(text: String): Boolean {
        val lower = text.lowercase()
        return safeHealthContexts.any { lower.contains(it) }
    }

    fun isPasswordInputType(inputType: Int): Boolean {
        if (inputType <= 0) return false
        val inputClass = inputType and 0x0F
        val variation = inputType and 0xFF0
        return when (inputClass) {
            1 -> variation == 0x80 || variation == 0x90 || variation == 0xE0 // textPassword, textVisiblePassword, textWebPassword
            2 -> variation == 0x10 // numberPassword
            else -> false
        }
    }

    fun shouldVisualScan(
        packageName: String,
        extraProtectedPackages: Collection<String> = emptySet(),
        isUserRestrictedApp: Boolean = false
    ): Boolean {
        val pkg = packageName.trim().lowercase()
        if (pkg.isEmpty()) return false
        if (ProtectionPolicy.isProtectedPackage(pkg, extraProtectedPackages = extraProtectedPackages)) return false
        if (pkg in SettingsGuardPolicy.settingsAndInstallerPackages) return false
        if (pkg == "com.android.systemui") return false
        return pkg in visualScanPackages || isUserRestrictedApp
    }

    fun evaluateNode(
        packageName: String,
        rawText: String,
        isPassword: Boolean,
        inputType: Int,
        personalKeywords: Set<String>,
        extraProtectedPackages: Collection<String> = emptySet(),
        blockWebProxies: Boolean = true
    ): GuardDecision {
        if (isPassword || isPasswordInputType(inputType)) {
            return GuardDecision(GuardActionType.NONE)
        }
        return evaluateNodeText(packageName, rawText, personalKeywords, extraProtectedPackages, blockWebProxies)
    }

    fun evaluateNodeText(
        packageName: String,
        rawText: String,
        personalKeywords: Set<String>,
        extraProtectedPackages: Collection<String> = emptySet(),
        blockWebProxies: Boolean = true
    ): GuardDecision {
        val pkg = packageName.trim().lowercase()
        if (ProtectionPolicy.isProtectedPackage(pkg, extraProtectedPackages = extraProtectedPackages)) {
            return GuardDecision(GuardActionType.NONE)
        }
        val text = rawText.trim().lowercase()
        if (text.isEmpty()) return GuardDecision(GuardActionType.NONE)
        if (isSafeHealthContext(text)) return GuardDecision(GuardActionType.NONE)

        if (pkg in xPackages) {
            if (xSettingsToggles.any { text.contains(it) }) {
                return GuardDecision(GuardActionType.COVER_SETTINGS_TOGGLE, "X sensitive media setting")
            }
            if (xSensitiveWarnings.any { text.contains(it) }) {
                return GuardDecision(GuardActionType.COVER_NODE, "X sensitive content")
            }
        }

        if (pkg in redditPackages) {
            if (redditSettingsToggles.any { text.contains(it) }) {
                return GuardDecision(GuardActionType.COVER_SETTINGS_TOGGLE, "Reddit 18+ setting")
            }
            if (redditNsfwMarkers.any { text == it || text.contains(it) }) {
                return GuardDecision(GuardActionType.COVER_NODE, "Reddit mature content")
            }
        }

        for (custom in personalKeywords) {
            val kw = custom.trim().lowercase()
            if (kw.length >= 3 && text.contains(kw)) {
                return GuardDecision(GuardActionType.COVER_NODE, "Filtered keyword")
            }
        }

        if (nudityPhrases.any { text.contains(it) }) {
            return if (pkg in browserPackages) {
                GuardDecision(GuardActionType.REDIRECT_BLOCK, "Blocked explicit content")
            } else {
                GuardDecision(GuardActionType.COVER_NODE, "Detected nudity")
            }
        }

        if (adultKeywords.any { matchesWordOrHost(text, it) }) {
            return if (pkg in browserPackages) {
                GuardDecision(GuardActionType.REDIRECT_BLOCK, "Blocked adult content")
            } else {
                GuardDecision(GuardActionType.COVER_NODE, "Filtered content")
            }
        }

        if (blockWebProxies && pkg in browserPackages) {
            if (BypassGuardPolicy.knownProxyDomains.any { matchesWordOrHost(text, it) }) {
                return GuardDecision(GuardActionType.REDIRECT_BLOCK, "Blocked proxy site")
            }
        }

        return GuardDecision(GuardActionType.NONE)
    }

    private fun matchesWordOrHost(text: String, keyword: String): Boolean {
        var index = text.indexOf(keyword)
        while (index >= 0) {
            val beforeOk = index == 0 || !text[index - 1].isLetterOrDigit()
            val afterIdx = index + keyword.length
            val afterOk = afterIdx >= text.length || !text[afterIdx].isLetterOrDigit()
            if (beforeOk && afterOk) return true
            index = text.indexOf(keyword, index + 1)
        }
        return false
    }
}

object VisualNudityDetector {
    private const val GRID_COLS = 16
    private const val GRID_ROWS = 20

    fun isSkinPixel(argb: Int): Boolean {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        val y = 0.299f * r + 0.587f * g + 0.114f * b
        val cb = 128f - 0.168736f * r - 0.331264f * g + 0.5f * b
        val cr = 128f + 0.5f * r - 0.418688f * g - 0.081312f * b

        val minGb = if (g < b) g else b
        val diffRg = kotlin.math.abs(r - g)

        // Light-to-tan skin tones
        val lightMedium = r > 80 && g > 40 && b > 20 &&
            r > g && r > b &&
            (r - minGb) > 15 && diffRg > 10 &&
            cb in 77f..127f && cr in 133f..173f &&
            y in 45f..242f
        if (lightMedium) return true

        // Deeper brown / dark skin tones
        return r in 45..135 && g in 26..95 && b in 15..75 &&
            r > g && g > b &&
            (r - b) in 12..65 && (r - g) in 6..40 &&
            cb in 82f..126f && cr in 132f..168f &&
            y in 30f..110f
    }

    fun analyzePixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        sensitivity: VisualNuditySensitivity = VisualNuditySensitivity.MEDIUM
    ): VisualNudityResult {
        if (width < 8 || height < 8 || pixels.size < width * height) {
            return VisualNudityResult(false, 0f, 0f, null)
        }

        // Crop status/toolbar chrome (top 14%) and nav/tab bar chrome (bottom 12%)
        val startX = (width * 0.04f).toInt().coerceIn(0, width - 1)
        val endX = (width * 0.96f).toInt().coerceIn(startX + 1, width)
        val startY = (height * 0.14f).toInt().coerceIn(0, height - 1)
        val endY = (height * 0.88f).toInt().coerceIn(startY + 1, height)

        val cropW = endX - startX
        val cropH = endY - startY
        if (cropW < 4 || cropH < 4) {
            return VisualNudityResult(false, 0f, 0f, null)
        }

        val cellSkin = IntArray(GRID_COLS * GRID_ROWS)
        val cellTotal = IntArray(GRID_COLS * GRID_ROWS)
        val cellLumSum = DoubleArray(GRID_COLS * GRID_ROWS)
        val cellLumSqSum = DoubleArray(GRID_COLS * GRID_ROWS)

        var totalPixels = 0
        var totalSkin = 0

        for (y in startY until endY) {
            val gy = (((y - startY) * GRID_ROWS) / cropH).coerceIn(0, GRID_ROWS - 1)
            val rowOffset = y * width
            for (x in startX until endX) {
                val gx = (((x - startX) * GRID_COLS) / cropW).coerceIn(0, GRID_COLS - 1)
                val idx = gy * GRID_COLS + gx
                val px = pixels[rowOffset + x]
                cellTotal[idx]++
                totalPixels++
                if (isSkinPixel(px)) {
                    cellSkin[idx]++
                    totalSkin++
                    val r = (px ushr 16) and 0xFF
                    val g = (px ushr 8) and 0xFF
                    val b = px and 0xFF
                    val lum = 0.299 * r + 0.587 * g + 0.114 * b
                    cellLumSum[idx] += lum
                    cellLumSqSum[idx] += lum * lum
                }
            }
        }

        if (totalPixels == 0) return VisualNudityResult(false, 0f, 0f, null)
        val overallSkinRatio = totalSkin.toFloat() / totalPixels.toFloat()

        val activeCells = BooleanArray(GRID_COLS * GRID_ROWS)
        for (i in activeCells.indices) {
            val tot = cellTotal[i]
            if (tot > 0 && cellSkin[i].toFloat() / tot.toFloat() >= 0.42f) {
                activeCells[i] = true
            }
        }

        val visited = BooleanArray(GRID_COLS * GRID_ROWS)
        val queue = IntArray(GRID_COLS * GRID_ROWS)
        var bestCellCount = 0
        var bestMinX = GRID_COLS
        var bestMaxX = -1
        var bestMinY = GRID_ROWS
        var bestMaxY = -1
        var bestLumSum = 0.0
        var bestLumSqSum = 0.0
        var bestSkinPixels = 0

        for (i in activeCells.indices) {
            if (!activeCells[i] || visited[i]) continue
            var head = 0
            var tail = 0
            queue[tail++] = i
            visited[i] = true

            var count = 0
            var minX = GRID_COLS
            var maxX = -1
            var minY = GRID_ROWS
            var maxY = -1
            var lumSum = 0.0
            var lumSqSum = 0.0
            var skinPx = 0

            while (head < tail) {
                val cur = queue[head++]
                val cx = cur % GRID_COLS
                val cy = cur / GRID_COLS
                count++
                if (cx < minX) minX = cx
                if (cx > maxX) maxX = cx
                if (cy < minY) minY = cy
                if (cy > maxY) maxY = cy
                lumSum += cellLumSum[cur]
                lumSqSum += cellLumSqSum[cur]
                skinPx += cellSkin[cur]

                if (cx > 0) {
                    val n = cur - 1
                    if (activeCells[n] && !visited[n]) { visited[n] = true; queue[tail++] = n }
                }
                if (cx + 1 < GRID_COLS) {
                    val n = cur + 1
                    if (activeCells[n] && !visited[n]) { visited[n] = true; queue[tail++] = n }
                }
                if (cy > 0) {
                    val n = cur - GRID_COLS
                    if (activeCells[n] && !visited[n]) { visited[n] = true; queue[tail++] = n }
                }
                if (cy + 1 < GRID_ROWS) {
                    val n = cur + GRID_COLS
                    if (activeCells[n] && !visited[n]) { visited[n] = true; queue[tail++] = n }
                }
            }

            if (count > bestCellCount) {
                bestCellCount = count
                bestMinX = minX
                bestMaxX = maxX
                bestMinY = minY
                bestMaxY = maxY
                bestLumSum = lumSum
                bestLumSqSum = lumSqSum
                bestSkinPixels = skinPx
            }
        }

        val totalCells = (GRID_COLS * GRID_ROWS).toFloat()
        val clusterRatio = bestCellCount.toFloat() / totalCells
        if (bestCellCount == 0 || bestSkinPixels < 8) {
            return VisualNudityResult(false, overallSkinRatio, clusterRatio, null)
        }

        // Reject solid flat UI backgrounds (e.g. beige/peach themes with zero natural photographic shading)
        val meanLum = bestLumSum / bestSkinPixels.toDouble()
        val variance = ((bestLumSqSum / bestSkinPixels.toDouble()) - (meanLum * meanLum)).coerceAtLeast(0.0)
        val stdDev = kotlin.math.sqrt(variance)
        if (stdDev < 4.2) {
            return VisualNudityResult(false, overallSkinRatio, clusterRatio, null)
        }

        val (minCluster, minOverall) = when (sensitivity) {
            VisualNuditySensitivity.HIGH -> 0.16f to 0.18f
            VisualNuditySensitivity.MEDIUM -> 0.24f to 0.25f
            VisualNuditySensitivity.LOW -> 0.34f to 0.34f
        }

        val normLeft = ((startX + (bestMinX.toFloat() / GRID_COLS) * cropW) / width - 0.04f).coerceIn(0f, 1f)
        val normRight = ((startX + ((bestMaxX + 1).toFloat() / GRID_COLS) * cropW) / width + 0.04f).coerceIn(0f, 1f)
        val normTop = ((startY + (bestMinY.toFloat() / GRID_ROWS) * cropH) / height - 0.04f).coerceIn(0f, 1f)
        val normBottom = ((startY + ((bestMaxY + 1).toFloat() / GRID_ROWS) * cropH) / height + 0.04f).coerceIn(0f, 1f)

        val boxW = normRight - normLeft
        val boxH = normBottom - normTop
        val detected = clusterRatio >= minCluster &&
            overallSkinRatio >= minOverall &&
            boxW >= 0.22f &&
            boxH >= 0.18f

        return VisualNudityResult(
            detected = detected,
            skinRatio = overallSkinRatio,
            largestClusterRatio = clusterRatio,
            bounds = if (detected) NormalizedRect(normLeft, normTop, normRight, normBottom) else null
        )
    }
}
