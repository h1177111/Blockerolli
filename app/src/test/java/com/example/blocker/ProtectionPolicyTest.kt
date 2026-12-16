package com.example.blocker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectionPolicyTest {

    @Test
    fun looseningFollowsBlockGreaterThanDelayGreaterThanAllow() {
        // Loosening transitions require 50-char verification
        assertTrue(ProtectionPolicy.isLoosening(AppMode.BLOCK, AppMode.DELAY))
        assertTrue(ProtectionPolicy.isLoosening(AppMode.BLOCK, AppMode.ALLOW))
        assertTrue(ProtectionPolicy.isLoosening(AppMode.DELAY, AppMode.ALLOW))

        // Same-mode transitions are not loosening
        assertFalse(ProtectionPolicy.isLoosening(AppMode.BLOCK, AppMode.BLOCK))
        assertFalse(ProtectionPolicy.isLoosening(AppMode.DELAY, AppMode.DELAY))
        assertFalse(ProtectionPolicy.isLoosening(AppMode.ALLOW, AppMode.ALLOW))

        // Tightening transitions do not count as loosening
        assertFalse(ProtectionPolicy.isLoosening(AppMode.ALLOW, AppMode.DELAY))
        assertFalse(ProtectionPolicy.isLoosening(AppMode.ALLOW, AppMode.BLOCK))
        assertFalse(ProtectionPolicy.isLoosening(AppMode.DELAY, AppMode.BLOCK))

        assertTrue(ProtectionPolicy.isTightening(AppMode.ALLOW, AppMode.DELAY))
        assertTrue(ProtectionPolicy.isTightening(AppMode.ALLOW, AppMode.BLOCK))
        assertTrue(ProtectionPolicy.isTightening(AppMode.DELAY, AppMode.BLOCK))
    }

    @Test
    fun protectedPackagesUseExactMatchNotSubstrings() {
        // Real protected apps (calls, contacts, messaging, health, own app)
        assertTrue(ProtectionPolicy.isProtectedPackage("com.android.dialer"))
        assertTrue(ProtectionPolicy.isProtectedPackage("com.google.android.dialer"))
        assertTrue(ProtectionPolicy.isProtectedPackage("com.android.server.telecom"))
        assertTrue(ProtectionPolicy.isProtectedPackage("com.android.contacts"))
        assertTrue(ProtectionPolicy.isProtectedPackage("com.google.android.contacts"))
        assertTrue(ProtectionPolicy.isProtectedPackage("com.google.android.apps.messaging"))
        assertTrue(ProtectionPolicy.isProtectedPackage("com.google.android.apps.healthdata"))
        assertTrue(ProtectionPolicy.isProtectedPackage("com.sec.android.app.shealth"))
        assertTrue(ProtectionPolicy.isProtectedPackage("com.example.blocker"))

        // Substring traps must NOT be marked protected
        assertFalse(ProtectionPolicy.isProtectedPackage("com.example.dialergame"))
        assertFalse(ProtectionPolicy.isProtectedPackage("com.distraction.healthnews"))
        assertFalse(ProtectionPolicy.isProtectedPackage("com.social.contactsfinder"))
        assertFalse(ProtectionPolicy.isProtectedPackage("com.zhiliaoapp.musically"))
        assertFalse(ProtectionPolicy.isProtectedPackage("com.discord"))
    }

    @Test
    fun domainAndSuffixMatchingHandlesExactAndSubdomainsOnly() {
        assertTrue(ProtectionPolicy.matchesDomainOrSuffix("example.com", "example.com"))
        assertTrue(ProtectionPolicy.matchesDomainOrSuffix("www.example.com", "example.com"))
        assertTrue(ProtectionPolicy.matchesDomainOrSuffix("API.EXAMPLE.COM.", "example.com"))

        // Prefix/substring traps must NOT match
        assertFalse(ProtectionPolicy.matchesDomainOrSuffix("notexample.com", "example.com"))
        assertFalse(ProtectionPolicy.matchesDomainOrSuffix("example.com.evil.org", "example.com"))
        assertFalse(ProtectionPolicy.matchesDomainOrSuffix("badtiktok.com", "tiktok.com"))
    }

    @Test
    fun protectedDomainsMatchExactAndSubdomainsAndRejectSubstrings() {
        assertTrue(ProtectionPolicy.isProtectedDomain("nhs.uk"))
        assertTrue(ProtectionPolicy.isProtectedDomain("www.nhs.uk"))
        assertTrue(ProtectionPolicy.isProtectedDomain("www.cdc.gov"))
        assertTrue(ProtectionPolicy.isProtectedDomain("988lifeline.org"))
        assertTrue(ProtectionPolicy.isProtectedDomain("who.int"))

        // Substring traps containing "health", "crisis", "emergency" must NOT be exempted
        assertFalse(ProtectionPolicy.isProtectedDomain("healthy-recipes.com"))
        assertFalse(ProtectionPolicy.isProtectedDomain("emergency-memes.net"))
        assertFalse(ProtectionPolicy.isProtectedDomain("fakenhs.uk.example.com"))
    }

    @Test
    fun isDomainBlockedRespectsProtectedAndAllowlistedDomains() {
        val blocked = setOf("example.com", "tiktok.com")
        val allowed = setOf("allowed.example.com")

        assertTrue(ProtectionPolicy.isDomainBlocked("example.com", blocked, allowed))
        assertTrue(ProtectionPolicy.isDomainBlocked("m.tiktok.com", blocked, allowed))
        assertFalse(ProtectionPolicy.isDomainBlocked("allowed.example.com", blocked, allowed))
        assertFalse(ProtectionPolicy.isDomainBlocked("sub.allowed.example.com", blocked, allowed))
        assertFalse(ProtectionPolicy.isDomainBlocked("notexample.com", blocked, allowed))

        // Even if someone tried to list a protected domain, protection wins
        assertFalse(
            ProtectionPolicy.isDomainBlocked(
                "www.cdc.gov",
                blockedDomains = setOf("cdc.gov"),
                allowedDomains = emptySet()
            )
        )
    }

    @Test
    fun detectsCloudflareFamilyDnsIpsAndPrivateDnsHost() {
        assertTrue(ProtectionPolicy.isCloudflareFamilyDns(listOf("1.1.1.3"), null))
        assertTrue(ProtectionPolicy.isCloudflareFamilyDns(listOf("8.8.8.8", "1.0.0.3"), null))
        assertTrue(ProtectionPolicy.isCloudflareFamilyDns(listOf("2606:4700:4700::1113"), null))
        assertTrue(
            ProtectionPolicy.isCloudflareFamilyDns(
                listOf("2606:4700:4700:0000:0000:0000:0000:1003%wlan0"),
                null
            )
        )
        assertTrue(
            ProtectionPolicy.isCloudflareFamilyDns(
                listOf("192.168.1.1"),
                "family.cloudflare-dns.com"
            )
        )
        assertEquals(
            "1.1.1.3",
            ProtectionPolicy.matchingCloudflareFamilyDns(listOf("1.1.1.3"), null)
        )

        // Regular / non-family DNS should NOT match
        assertFalse(ProtectionPolicy.isCloudflareFamilyDns(listOf("1.1.1.1", "1.0.0.1"), null))
        assertFalse(ProtectionPolicy.isCloudflareFamilyDns(listOf("1.1.1.2"), "security.cloudflare-dns.com"))
        assertFalse(ProtectionPolicy.isCloudflareFamilyDns(listOf("8.8.8.8"), "dns.google"))
        assertNull(ProtectionPolicy.matchingCloudflareFamilyDns(listOf("8.8.8.8"), null))
    }

    @Test
    fun quranDefaultsToArabicWithEnglishOrSelectedTranslation() {
        val arabic = "فَإِنَّ مَعَ ٱلۡعُسۡرِ يُسۡرًا"
        val translations = mapOf(
            "en" to "But lo! with hardship goeth ease;",
            "es" to "Con toda dificultad viene una facilidad.",
            "ur" to "پس یقیناً مشکل کے ساتھ آسانی ہے۔"
        )

        // Default: Arabic primary + English translation below
        val defaultEn = ProtectionPolicy.resolveQuranDisplay(
            arabicText = arabic,
            translations = translations,
            source = "94:5",
            selectedLanguages = setOf("en"),
            quranArabicDefault = true
        )
        assertEquals(arabic, defaultEn.text)
        assertEquals("ar", defaultEn.language)
        assertEquals("But lo! with hardship goeth ease;", defaultEn.translation)
        assertEquals("en", defaultEn.translationLanguage)

        // Non-English selection still shows Arabic primary + chosen translation below
        val spanishWithArabic = ProtectionPolicy.resolveQuranDisplay(
            arabicText = arabic,
            translations = translations,
            source = "94:5",
            selectedLanguages = setOf("es"),
            quranArabicDefault = true
        )
        assertEquals(arabic, spanishWithArabic.text)
        assertEquals("ar", spanishWithArabic.language)
        assertEquals("Con toda dificultad viene una facilidad.", spanishWithArabic.translation)
        assertEquals("es", spanishWithArabic.translationLanguage)

        // When Arabic-first toggle is off, show selected language directly
        val urduDirect = ProtectionPolicy.resolveQuranDisplay(
            arabicText = arabic,
            translations = translations,
            source = "94:5",
            selectedLanguages = setOf("ur"),
            quranArabicDefault = false
        )
        assertEquals("پس یقیناً مشکل کے ساتھ آسانی ہے۔", urduDirect.text)
        assertEquals("ur", urduDirect.language)
        assertEquals("", urduDirect.translation)
    }

    @Test
    fun safeSearchTargetsMatchSearchHostsOnlyAndSkipYouTube() {
        assertEquals("forcesafesearch.google.com", ProtectionPolicy.safeSearchTarget("www.google.com"))
        assertEquals("forcesafesearch.google.com", ProtectionPolicy.safeSearchTarget("google.co.uk"))
        assertEquals("strict.bing.com", ProtectionPolicy.safeSearchTarget("www.bing.com"))
        assertEquals("safe.duckduckgo.com", ProtectionPolicy.safeSearchTarget("duckduckgo.com"))

        // Non-search Google services and YouTube must remain untouched
        assertNull(ProtectionPolicy.safeSearchTarget("mail.google.com"))
        assertNull(ProtectionPolicy.safeSearchTarget("accounts.google.com"))
        assertNull(ProtectionPolicy.safeSearchTarget("play.google.com"))
        assertNull(ProtectionPolicy.safeSearchTarget("www.youtube.com"))
        assertNull(ProtectionPolicy.safeSearchTarget("youtube.com"))
    }

    @Test
    fun dnsSafeSearchReplySynthesisEncodesTypeAndIpv4() {
        fun buildDnsQuery(host: String, qtype: Int): ByteArray {
            val out = mutableListOf<Byte>(
                0x12, 0x34, // ID
                0x01, 0x00, // Standard query
                0x00, 0x01, // QDCOUNT = 1
                0x00, 0x00, // ANCOUNT = 0
                0x00, 0x00,
                0x00, 0x00
            )
            for (label in host.split('.')) {
                out.add(label.length.toByte())
                for (ch in label) out.add(ch.code.toByte())
            }
            out.add(0) // root terminator
            out.add((qtype shr 8).toByte())
            out.add((qtype and 0xFF).toByte())
            out.add(0); out.add(1) // CLASS IN
            return out.toByteArray()
        }

        val queryA = buildDnsQuery("www.google.com", 1)
        assertEquals(1, ProtectionPolicy.extractDnsQuestionType(queryA))

        val vip = byteArrayOf(216.toByte(), 239.toByte(), 38, 120)
        val replyA = ProtectionPolicy.buildDnsIpv4Reply(queryA, vip)!!
        assertEquals(1, ((replyA[6].toInt() and 0xFF) shl 8) or (replyA[7].toInt() and 0xFF))
        assertEquals(vip.toList(), replyA.takeLast(4))

        val queryAaaa = buildDnsQuery("www.google.com", 28)
        assertEquals(28, ProtectionPolicy.extractDnsQuestionType(queryAaaa))
        val emptyReply = ProtectionPolicy.buildDnsEmptyNoErrorReply(queryAaaa)
        assertEquals(0, ((emptyReply[6].toInt() and 0xFF) shl 8) or (emptyReply[7].toInt() and 0xFF))
        assertEquals(0x80.toByte(), emptyReply[3])
    }

    @Test
    fun contentGuardCoversXAndRedditWithoutTouchingProtectedAppsOrHealth() {
        // X settings toggle and warning banners
        val xToggle = ContentGuardPolicy.evaluateNodeText(
            "com.twitter.android",
            "Display media that may contain sensitive content",
            emptySet()
        )
        assertEquals(GuardActionType.COVER_SETTINGS_TOGGLE, xToggle.action)

        val xWarning = ContentGuardPolicy.evaluateNodeText(
            "com.twitter.android",
            "The following media includes potentially sensitive content.",
            emptySet()
        )
        assertEquals(GuardActionType.COVER_NODE, xWarning.action)

        // Reddit 18+ toggle and NSFW post marker
        val redditToggle = ContentGuardPolicy.evaluateNodeText(
            "com.reddit.frontpage",
            "Show mature content (I'm over 18)",
            emptySet()
        )
        assertEquals(GuardActionType.COVER_SETTINGS_TOGGLE, redditToggle.action)

        val redditNsfw = ContentGuardPolicy.evaluateNodeText(
            "com.reddit.frontpage",
            "NSFW · 2h ago",
            emptySet()
        )
        assertEquals(GuardActionType.COVER_NODE, redditNsfw.action)

        // Browsers redirect explicit keyword URLs/titles to Blocker
        val browserHit = ContentGuardPolicy.evaluateNodeText(
            "com.android.chrome",
            "https://example.com/porn",
            emptySet()
        )
        assertEquals(GuardActionType.REDIRECT_BLOCK, browserHit.action)

        // Personal custom keyword triggers card cover
        val personalHit = ContentGuardPolicy.evaluateNodeText(
            "com.twitter.android",
            "Check out badtriggerword here",
            setOf("badtriggerword")
        )
        assertEquals(GuardActionType.COVER_NODE, personalHit.action)

        // Health context stays safe
        val healthText = ContentGuardPolicy.evaluateNodeText(
            "com.android.chrome",
            "Sexual health clinic & medical helpline 988",
            setOf("nsfw")
        )
        assertEquals(GuardActionType.NONE, healthText.action)

        // Protected dialer/contacts/health packages are never touched
        val dialerHit = ContentGuardPolicy.evaluateNodeText(
            "com.google.android.dialer",
            "nsfw call log",
            setOf("nsfw")
        )
        assertEquals(GuardActionType.NONE, dialerHit.action)
    }
}
