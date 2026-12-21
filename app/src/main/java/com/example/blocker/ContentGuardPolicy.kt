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
        "com.twitter.android.lite",
        "app.morphe.android.twitter",
        "app.revanced.android.twitter",
        "app.morphe.android.x",
        "app.piko.android.twitter"
    )

    val redditPackages: Set<String> = setOf(
        "com.reddit.frontpage",
        "app.morphe.android.reddit",
        "app.revanced.android.reddit",
        "app.rvx.android.reddit",
        "ml.docilealligator.infinityforreddit",
        "com.rubenmayayo.reddit",
        "reddit.news"
    )

    val browserPackages: Set<String> = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "org.mozilla.fenix",
        "us.spotco.fennec_dos",
        "com.sec.android.app.sbrowser",
        "com.brave.browser",
        "com.brave.browser_beta",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.opera.gx",
        "com.opera.mini.native",
        "com.duckduckgo.mobile.android",
        "org.cromite.cromite",
        "org.bromite.bromite",
        "com.vivaldi.browser",
        "com.kiwibrowser.browser",
        "mark.via.gp",
        "com.mycompany.app.soulbrowser",
        "com.yandex.browser"
    )

    val visualScanPackages: Set<String> =
        xPackages + redditPackages + browserPackages + setOf(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.instagram.android",
            "com.instagram.lite",
            "com.instagram.barcelona",
            "app.morphe.android.instagram",
            "app.revanced.android.instagram",
            "com.instander.android",
            "com.myinsta.android",
            "com.snapchat.android",
            "com.discord",
            "org.telegram.messenger",
            "org.thunderdog.challegram",
            "com.tumblr",
            "com.pinterest",
            "com.vkontakte.android",
            "com.facebook.katana",
            "com.facebook.lite",
            "xyz.blueskyweb.app",
            "com.google.android.youtube",
            "app.morphe.android.youtube",
            "app.revanced.android.youtube"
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

    // Unambiguous adult brands/terms (always trigger outside health/protected contexts).
    private val unambiguousAdultKeywords: List<String> = listOf(
        "pornhub",
        "xvideos",
        "xnxx",
        "xhamster",
        "redtube",
        "youporn",
        "spankbang",
        "eporner",
        "brazzers",
        "onlyfans",
        "chaturbate",
        "camgirl",
        "hentai",
        "nsfw",
        "xxx",
        "pornstar",
        "porntube"
    )

    // Safe non-sexual metaphorical prefixes commonly paired with "porn" (e.g. "food porn", "earth porn").
    // Deliberately excludes verbs/adjectives like "watch", "free", "hot", "real", "amateur", etc.
    private val safePornCompounds: List<String> = listOf(
        "food", "earth", "room", "city", "architecture", "design", "map", "cable",
        "powerwashing", "power washing", "data", "book", "word", "car", "bike", "motorcycle",
        "tech", "pc", "setup", "desk", "space", "sky", "water", "nature", "history",
        "coffee", "tea", "dessert", "cake", "pizza", "pasta", "burger", "sushi", "bread",
        "baking", "cheese", "chocolate", "steak", "bbq", "ramen", "noodle", "snack",
        "taco", "donut", "pastry", "brunch", "dinner", "breakfast", "lunch", "culinary",
        "gourmet", "recipe", "cabin", "house", "garden", "plant", "interior", "kitchen",
        "craft", "woodworking", "tool", "knife", "pen", "stationery", "font", "typography",
        "code", "hardware", "battlestation", "weather", "cloud", "mountain", "ocean",
        "forest", "winter", "autumn", "sunset", "sunrise", "macro", "astro", "mineral",
        "geology", "fossil", "wildlife", "train", "plane", "aviation", "ship", "bridge",
        "infrastructure", "transit", "engineering", "science", "math", "chart", "graph",
        "poverty", "inspiration", "trauma", "grief", "disaster", "ruin", "rage", "outrage",
        "doom", "gear", "synth", "guitar", "horology", "timepiece", "sneaker", "watchmaking",
        "travel", "landscape", "scenery", "furniture", "decor", "ceramic", "pottery",
        "origami", "lego", "pixel", "shader", "audio", "vinyl", "camera", "lens"
    )

    private val safePornCompoundRegex: Regex by lazy {
        val alternation = safePornCompounds.joinToString("|") { Regex.escape(it) }
        Regex("""(?<![a-z0-9])(?:$alternation)(?:[\s\-+_]|%20)+porn(?![a-z0-9])""")
    }

    // Recovery, educational, and blocker-tool phrases mentioning "porn" in a non-explicit way.
    private val recoveryAntiPornPhrases: List<String> = listOf(
        "quit porn",
        "quitting porn",
        "stop porn",
        "stop watching porn",
        "stopping porn",
        "overcome porn",
        "overcoming porn",
        "porn addiction",
        "pornography addiction",
        "porn recovery",
        "no porn",
        "noporn",
        "anti-porn",
        "antiporn",
        "porn blocker",
        "block porn",
        "blocks porn",
        "blocking porn",
        "porn filter",
        "porn free",
        "porn-free",
        "pornfree",
        "nofap",
        "fight the new drug",
        "your brain on porn",
        "effects of porn",
        "harms of porn",
        "dangers of porn",
        "addicted to porn",
        "free from porn",
        "give up porn",
        "giving up porn",
        "beat porn",
        "beating porn",
        "break free from porn",
        "avoid porn",
        "avoiding porn",
        "without porn",
        "zero porn",
        "hate porn",
        "against porn",
        "why porn is bad",
        "porn is harmful",
        "porn ruins"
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

    private val strictMedicalVisualContexts: List<String> = listOf(
        "mammogram",
        "breastfeeding",
        "breast cancer",
        "dermatology",
        "gynecology",
        "urology",
        "skin rash",
        "first aid",
        "obstetrics",
        "prenatal",
        "postpartum",
        "988 lifeline",
        "crisis helpline",
        "suicide prevention"
    )

    fun isSafeHealthContext(text: String): Boolean {
        val lower = text.lowercase()
        return safeHealthContexts.any { lower.contains(it) }
    }

    // Narrower check for visual scanning so generic footer words like "health" or "education"
    // on unrelated websites never silently disable the Visual Nudity Shield.
    fun isStrictMedicalVisualContext(text: String): Boolean {
        val lower = text.lowercase()
        return strictMedicalVisualContexts.any { lower.contains(it) }
    }

    fun isRecoveryOrAntiPornContext(text: String): Boolean {
        val normalized = text.lowercase()
            .replace("%20", " ")
            .replace('+', ' ')
            .replace('_', ' ')
        return recoveryAntiPornPhrases.any { matchesWordOrHost(normalized, it) }
    }

    internal fun containsExplicitPornTerm(lowerText: String): Boolean {
        if (!matchesWordOrHost(lowerText, "porn")) return false
        if (isRecoveryOrAntiPornContext(lowerText)) return false
        val normalized = lowerText.replace("%20", " ")
        val scrubbed = safePornCompoundRegex.replace(normalized, " ")
        return matchesWordOrHost(scrubbed, "porn")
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
        if (pkg in visualScanPackages || isUserRestrictedApp) return true
        return AppFamilyPolicy.familyOf(pkg) != null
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

        val hasAdultHit = unambiguousAdultKeywords.any { matchesWordOrHost(text, it) } ||
            containsExplicitPornTerm(text)
        if (hasAdultHit) {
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
    private const val GRID_SIZE = GRID_COLS * GRID_ROWS

    fun nsfwScoreThreshold(sensitivity: VisualNuditySensitivity): Float = when (sensitivity) {
        VisualNuditySensitivity.HIGH -> 0.58f
        VisualNuditySensitivity.MEDIUM -> 0.72f
        VisualNuditySensitivity.LOW -> 0.84f
    }

    fun evaluateNsfwScore(
        nsfwProbability: Float,
        sensitivity: VisualNuditySensitivity = VisualNuditySensitivity.MEDIUM,
        bounds: NormalizedRect? = null
    ): VisualNudityResult {
        val score = if (nsfwProbability.isNaN()) 0f else nsfwProbability.coerceIn(0f, 1f)
        val detected = score >= nsfwScoreThreshold(sensitivity)
        return VisualNudityResult(
            detected = detected,
            skinRatio = score,
            largestClusterRatio = score,
            bounds = if (detected) (bounds ?: NormalizedRect(0.05f, 0.14f, 0.95f, 0.86f)) else null
        )
    }

    // Reusable work buffers so background visual scans allocate zero heap arrays per frame.
    class ScratchBuffer(maxPixels: Int) {
        val lum = FloatArray(maxPixels)
        val skinMask = ByteArray(maxPixels)
        val cellSkin = IntArray(GRID_SIZE)
        val cellTotal = IntArray(GRID_SIZE)
        val cellSmooth = IntArray(GRID_SIZE)
        val cellLumSum = DoubleArray(GRID_SIZE)
        val cellLumSqSum = DoubleArray(GRID_SIZE)
        val activeCells = BooleanArray(GRID_SIZE)
        val visited = BooleanArray(GRID_SIZE)
        val queue = IntArray(GRID_SIZE)

        fun resetGrid() {
            cellSkin.fill(0)
            cellTotal.fill(0)
            cellSmooth.fill(0)
            cellLumSum.fill(0.0)
            cellLumSqSum.fill(0.0)
            activeCells.fill(false)
            visited.fill(false)
        }
    }

    fun isSkinPixel(argb: Int): Boolean {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        if (!(r > g && r > b)) return false

        val minGb = if (g < b) g else b
        val diffRg = r - g
        val delta = r - minGb
        if (delta <= 0) return false

        // HSV hue & saturation check: human skin spans warm red-peach (hue <= 34 deg or >= 348 deg);
        // golden/yellow food (pizza, fries, pasta, cheese) sits > 35 deg and is filtered out cleanly.
        val sat = delta.toFloat() / r.toFloat()
        if (sat < 0.13f || sat > 0.68f) return false
        var hue = 60f * ((g - b).toFloat() / delta.toFloat())
        if (hue < 0f) hue += 360f
        if (hue > 34f && hue < 348f) return false

        val y = 0.299f * r + 0.587f * g + 0.114f * b
        val cb = 128f - 0.168736f * r - 0.331264f * g + 0.5f * b
        val cr = 128f + 0.5f * r - 0.418688f * g - 0.081312f * b

        // Light-to-tan skin tones
        val lightMedium = r > 85 && g > 42 && b > 22 &&
            delta > 15 && diffRg >= 10 &&
            cb in 78f..126f && cr in 135f..172f &&
            y in 48f..240f
        if (lightMedium) return true

        // Deeper brown / dark skin tones
        return r in 46..135 && g in 26..95 && b in 16..74 &&
            g > b &&
            (r - b) in 12..65 && diffRg in 6..40 &&
            cb in 84f..124f && cr in 133f..165f &&
            y in 30f..110f
    }

    fun analyzePixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        sensitivity: VisualNuditySensitivity = VisualNuditySensitivity.MEDIUM,
        excludedFaceBoxes: List<NormalizedRect> = emptyList(),
        scratch: ScratchBuffer? = null
    ): VisualNudityResult {
        val totalSize = width * height
        if (width < 8 || height < 8 || pixels.size < totalSize) {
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

        val buf = if (scratch != null && scratch.lum.size >= totalSize) {
            scratch.also { it.resetGrid() }
        } else {
            ScratchBuffer(totalSize)
        }

        val faceCount = excludedFaceBoxes.size
        val faceX0 = if (faceCount > 0) IntArray(faceCount) { (excludedFaceBoxes[it].left * width).toInt() } else null
        val faceY0 = if (faceCount > 0) IntArray(faceCount) { (excludedFaceBoxes[it].top * height).toInt() } else null
        val faceX1 = if (faceCount > 0) IntArray(faceCount) { (excludedFaceBoxes[it].right * width).toInt() } else null
        val faceY1 = if (faceCount > 0) IntArray(faceCount) { (excludedFaceBoxes[it].bottom * height).toInt() } else null

        val lumArr = buf.lum
        val skinMask = buf.skinMask

        // Pass 1: compute luminance & classify skin pixels (0 = non-skin, 1 = non-face skin, 2 = face/neck skin)
        for (y in startY until endY) {
            val rowOffset = y * width
            for (x in startX until endX) {
                val pIdx = rowOffset + x
                val px = pixels[pIdx]
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                lumArr[pIdx] = 0.299f * r + 0.587f * g + 0.114f * b
                if (isSkinPixel(px)) {
                    var inFace = false
                    if (faceCount > 0 && faceX0 != null && faceY0 != null && faceX1 != null && faceY1 != null) {
                        for (f in 0 until faceCount) {
                            if (x in faceX0[f]..faceX1[f] && y in faceY0[f]..faceY1[f]) {
                                inFace = true
                                break
                            }
                        }
                    }
                    skinMask[pIdx] = if (inFace) 2 else 1
                } else {
                    skinMask[pIdx] = 0
                }
            }
        }

        val cellSkin = buf.cellSkin
        val cellTotal = buf.cellTotal
        val cellSmooth = buf.cellSmooth
        val cellLumSum = buf.cellLumSum
        val cellLumSqSum = buf.cellLumSqSum

        var totalPixels = 0
        var nonFaceSkin = 0
        var faceSkin = 0

        // Pass 2: aggregate cell statistics + local smoothness (rejects textured food, wood grain, brick, text)
        for (y in startY until endY) {
            val gy = (((y - startY) * GRID_ROWS) / cropH).coerceIn(0, GRID_ROWS - 1)
            val rowOffset = y * width
            for (x in startX until endX) {
                val gx = (((x - startX) * GRID_COLS) / cropW).coerceIn(0, GRID_COLS - 1)
                val idx = gy * GRID_COLS + gx
                cellTotal[idx]++
                totalPixels++
                val pIdx = rowOffset + x
                val maskVal = skinMask[pIdx].toInt()
                if (maskVal == 2) {
                    faceSkin++
                } else if (maskVal == 1) {
                    cellSkin[idx]++
                    nonFaceSkin++
                    val lum = lumArr[pIdx]
                    cellLumSum[idx] += lum.toDouble()
                    cellLumSqSum[idx] += lum.toDouble() * lum.toDouble()
                    var grad = 0f
                    if (x + 1 < endX) grad += kotlin.math.abs(lum - lumArr[pIdx + 1])
                    if (y + 1 < endY) grad += kotlin.math.abs(lum - lumArr[pIdx + width])
                    if (grad <= 28f) {
                        cellSmooth[idx]++
                    }
                }
            }
        }

        if (totalPixels == 0) return VisualNudityResult(false, 0f, 0f, null)
        val overallSkinRatio = nonFaceSkin.toFloat() / totalPixels.toFloat()

        val activeCells = buf.activeCells
        for (i in 0 until GRID_SIZE) {
            val tot = cellTotal[i]
            if (tot > 0 && cellSkin[i].toFloat() / tot.toFloat() >= 0.45f) {
                activeCells[i] = true
            }
        }

        val visited = buf.visited
        val queue = buf.queue
        var bestCellCount = 0
        var bestMinX = GRID_COLS
        var bestMaxX = -1
        var bestMinY = GRID_ROWS
        var bestMaxY = -1
        var bestLumSum = 0.0
        var bestLumSqSum = 0.0
        var bestSkinPixels = 0
        var bestSmoothPixels = 0

        for (i in 0 until GRID_SIZE) {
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
            var smoothPx = 0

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
                smoothPx += cellSmooth[cur]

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
                bestSmoothPixels = smoothPx
            }
        }

        val clusterRatio = bestCellCount.toFloat() / GRID_SIZE.toFloat()
        if (bestCellCount == 0 || bestSkinPixels < 16) {
            return VisualNudityResult(false, overallSkinRatio, clusterRatio, null)
        }

        // 1. Reject flat solid UI backgrounds (e.g. beige/peach themes with zero natural photographic shading)
        val meanLum = bestLumSum / bestSkinPixels.toDouble()
        val variance = ((bestLumSqSum / bestSkinPixels.toDouble()) - (meanLum * meanLum)).coerceAtLeast(0.0)
        val stdDev = kotlin.math.sqrt(variance)
        if (stdDev < 4.5) {
            return VisualNudityResult(false, overallSkinRatio, clusterRatio, null)
        }

        // 2. Reject rough/busy textures (food toppings, bread crust, wood grain, brick, text overlays)
        val smoothRatio = bestSmoothPixels.toFloat() / bestSkinPixels.toFloat()
        if (smoothRatio < 0.72f) {
            return VisualNudityResult(false, overallSkinRatio, clusterRatio, null)
        }

        // 3. Intrinsic close-up face / portrait veto (fallback when Android FaceDetector misses tilted/glasses faces)
        val bx0 = (startX + ((bestMinX.toFloat() / GRID_COLS) * cropW).toInt()).coerceIn(startX, endX - 1)
        val bx1 = (startX + (((bestMaxX + 1).toFloat() / GRID_COLS) * cropW).toInt()).coerceIn(bx0 + 1, endX)
        val by0 = (startY + ((bestMinY.toFloat() / GRID_ROWS) * cropH).toInt()).coerceIn(startY, endY - 1)
        val by1 = (startY + (((bestMaxY + 1).toFloat() / GRID_ROWS) * cropH).toInt()).coerceIn(by0 + 1, endY)
        val bw = (bx1 - bx0).coerceAtLeast(1)
        val bh = (by1 - by0).coerceAtLeast(1)

        val darkFeatureThresh = (meanLum * 0.72).toFloat()
        val brightFeatureThresh = (meanLum * 1.22).toFloat()

        val inX0 = (bx0 + (bw * 0.16f).toInt()).coerceIn(bx0, bx1 - 1)
        val inX1 = (bx1 - (bw * 0.16f).toInt()).coerceIn(inX0 + 1, bx1)
        val inY0 = (by0 + (bh * 0.16f).toInt()).coerceIn(by0, by1 - 1)
        val inY1 = (by1 - (bh * 0.16f).toInt()).coerceIn(inY0 + 1, by1)
        var innerTotal = 0
        var innerFeatureNonSkin = 0
        for (y in inY0 until inY1) {
            val row = y * width
            for (x in inX0 until inX1) {
                innerTotal++
                val pIdx = row + x
                if (skinMask[pIdx].toInt() == 0) {
                    val l = lumArr[pIdx]
                    if (l < darkFeatureThresh || l > brightFeatureThresh) {
                        innerFeatureNonSkin++
                    }
                }
            }
        }
        val interiorFeatureRatio = innerFeatureNonSkin.toFloat() / innerTotal.coerceAtLeast(1).toFloat()

        // Symmetric left/right eye-band check (upper-mid 22%..56% of skin cluster)
        val eyeY0 = (by0 + (bh * 0.22f).toInt()).coerceIn(by0, by1 - 1)
        val eyeY1 = (by0 + (bh * 0.56f).toInt()).coerceIn(eyeY0 + 1, by1)
        val leftX0 = (bx0 + (bw * 0.15f).toInt()).coerceIn(bx0, bx1 - 1)
        val leftX1 = (bx0 + (bw * 0.48f).toInt()).coerceIn(leftX0 + 1, bx1)
        val rightX0 = (bx0 + (bw * 0.52f).toInt()).coerceIn(bx0, bx1 - 1)
        val rightX1 = (bx0 + (bw * 0.85f).toInt()).coerceIn(rightX0 + 1, bx1)
        var leftFeat = 0
        var leftTot = 0
        var rightFeat = 0
        var rightTot = 0
        for (y in eyeY0 until eyeY1) {
            val row = y * width
            for (x in leftX0 until leftX1) {
                leftTot++
                val pIdx = row + x
                if (skinMask[pIdx].toInt() == 0 && (lumArr[pIdx] < darkFeatureThresh || lumArr[pIdx] > brightFeatureThresh)) {
                    leftFeat++
                }
            }
            for (x in rightX0 until rightX1) {
                rightTot++
                val pIdx = row + x
                if (skinMask[pIdx].toInt() == 0 && (lumArr[pIdx] < darkFeatureThresh || lumArr[pIdx] > brightFeatureThresh)) {
                    rightFeat++
                }
            }
        }
        val leftEyeRatio = leftFeat.toFloat() / leftTot.coerceAtLeast(1).toFloat()
        val rightEyeRatio = rightFeat.toFloat() / rightTot.coerceAtLeast(1).toFloat()
        val hasEyePair = leftEyeRatio >= 0.045f && rightEyeRatio >= 0.045f

        // Mouth-band check (lower-mid 60%..84% of skin cluster, center 28%..72%)
        val mouthY0 = (by0 + (bh * 0.60f).toInt()).coerceIn(by0, by1 - 1)
        val mouthY1 = (by0 + (bh * 0.84f).toInt()).coerceIn(mouthY0 + 1, by1)
        val mouthX0 = (bx0 + (bw * 0.28f).toInt()).coerceIn(bx0, bx1 - 1)
        val mouthX1 = (bx0 + (bw * 0.72f).toInt()).coerceIn(mouthX0 + 1, bx1)
        val mouthThresh = (meanLum * 0.78).toFloat()
        var mouthFeat = 0
        var mouthTot = 0
        for (y in mouthY0 until mouthY1) {
            val row = y * width
            for (x in mouthX0 until mouthX1) {
                mouthTot++
                val pIdx = row + x
                if (skinMask[pIdx].toInt() == 0 && (lumArr[pIdx] < mouthThresh || lumArr[pIdx] > brightFeatureThresh)) {
                    mouthFeat++
                }
            }
        }
        val mouthRatio = mouthFeat.toFloat() / mouthTot.coerceAtLeast(1).toFloat()

        // Veto close-up faces / portraits / text-covered cards
        if (hasEyePair && (mouthRatio >= 0.03f || interiorFeatureRatio >= 0.055f)) {
            return VisualNudityResult(false, overallSkinRatio, clusterRatio, null)
        }
        if (interiorFeatureRatio >= 0.11f) {
            return VisualNudityResult(false, overallSkinRatio, clusterRatio, null)
        }

        // 4. Face dominance calibration: when FaceDetector found faces accounting for >= 40% of all skin,
        // require a substantially larger non-face body expanse so portraits & selfies with bare arms stay allowed.
        val totalAllSkin = faceSkin + nonFaceSkin
        val faceDominance = if (totalAllSkin > 0) faceSkin.toFloat() / totalAllSkin.toFloat() else 0f

        var (minCluster, minOverall) = when (sensitivity) {
            VisualNuditySensitivity.HIGH -> 0.20f to 0.22f
            VisualNuditySensitivity.MEDIUM -> 0.28f to 0.28f
            VisualNuditySensitivity.LOW -> 0.38f to 0.36f
        }
        if (faceDominance >= 0.40f) {
            minCluster += 0.08f
            minOverall += 0.06f
        }

        val normLeft = ((startX + (bestMinX.toFloat() / GRID_COLS) * cropW) / width - 0.04f).coerceIn(0f, 1f)
        val normRight = ((startX + ((bestMaxX + 1).toFloat() / GRID_COLS) * cropW) / width + 0.04f).coerceIn(0f, 1f)
        val normTop = ((startY + (bestMinY.toFloat() / GRID_ROWS) * cropH) / height - 0.04f).coerceIn(0f, 1f)
        val normBottom = ((startY + ((bestMaxY + 1).toFloat() / GRID_ROWS) * cropH) / height + 0.04f).coerceIn(0f, 1f)

        val boxW = normRight - normLeft
        val boxH = normBottom - normTop
        val detected = clusterRatio >= minCluster &&
            overallSkinRatio >= minOverall &&
            boxW >= 0.26f &&
            boxH >= 0.22f

        return VisualNudityResult(
            detected = detected,
            skinRatio = overallSkinRatio,
            largestClusterRatio = clusterRatio,
            bounds = if (detected) NormalizedRect(normLeft, normTop, normRight, normBottom) else null
        )
    }
}
