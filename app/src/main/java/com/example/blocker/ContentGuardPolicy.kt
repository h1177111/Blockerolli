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
        "symptom"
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
