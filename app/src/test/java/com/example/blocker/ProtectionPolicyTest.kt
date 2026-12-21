package com.example.blocker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

        // 50-char challenge applies when leaving BLOCK, not when switching DELAY -> ALLOW
        assertTrue(ProtectionPolicy.requires50CharChallengeForModeChange(AppMode.BLOCK, AppMode.DELAY))
        assertTrue(ProtectionPolicy.requires50CharChallengeForModeChange(AppMode.BLOCK, AppMode.ALLOW))
        assertFalse(ProtectionPolicy.requires50CharChallengeForModeChange(AppMode.DELAY, AppMode.ALLOW))
        assertFalse(ProtectionPolicy.requires50CharChallengeForModeChange(AppMode.ALLOW, AppMode.DELAY))
        assertFalse(ProtectionPolicy.requires50CharChallengeForModeChange(AppMode.BLOCK, AppMode.BLOCK))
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
        assertTrue(ProtectionPolicy.isProtectedPackage("io.github.h1177111.blockerolli"))
        assertTrue(ProtectionPolicy.isProtectedPackage("com.example.blocker", ownPackageName = "com.example.blocker"))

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

        // X warning badge and post warnings stay COVER_NODE, while actual settings toggles stay COVER_SETTINGS_TOGGLE
        assertEquals(
            GuardActionType.COVER_NODE,
            ContentGuardPolicy.evaluateNodeText("com.twitter.android", "Sensitive content", emptySet()).action
        )
        assertEquals(
            GuardActionType.COVER_NODE,
            ContentGuardPolicy.evaluateNodeText("com.twitter.android", "This post may contain sensitive content", emptySet()).action
        )
        assertEquals(
            GuardActionType.COVER_SETTINGS_TOGGLE,
            ContentGuardPolicy.evaluateNodeText("com.twitter.android", "Mark media you post as having material that may be sensitive", emptySet()).action
        )
        assertEquals(
            GuardActionType.COVER_SETTINGS_TOGGLE,
            ContentGuardPolicy.evaluateNodeText("com.twitter.android", "Hide sensitive content", emptySet()).action
        )
    }

    @Test
    fun toggleLooseningAndDynamicDefaultDialerSmsExemptions() {
        assertTrue(ProtectionPolicy.isToggleLoosening(currentlyEnabled = true, nextEnabled = false))
        assertFalse(ProtectionPolicy.isToggleLoosening(currentlyEnabled = false, nextEnabled = true))
        assertFalse(ProtectionPolicy.isToggleLoosening(currentlyEnabled = true, nextEnabled = true))
        assertFalse(ProtectionPolicy.isToggleLoosening(currentlyEnabled = false, nextEnabled = false))

        val dynamicDefaults = setOf("org.fossify.phone", "dev.octoshrimpy.quik")
        assertTrue(ProtectionPolicy.isProtectedPackage("org.fossify.phone", extraProtectedPackages = dynamicDefaults))
        assertTrue(ProtectionPolicy.isProtectedPackage("DEV.OCTOSHRIMPY.QUIK", extraProtectedPackages = dynamicDefaults))
        assertFalse(ProtectionPolicy.isProtectedPackage("com.discord", extraProtectedPackages = dynamicDefaults))

        val smsDecision = ContentGuardPolicy.evaluateNodeText(
            packageName = "dev.octoshrimpy.quik",
            rawText = "nsfw alert message",
            personalKeywords = setOf("nsfw"),
            extraProtectedPackages = dynamicDefaults
        )
        assertEquals(GuardActionType.NONE, smsDecision.action)
    }

    @Test
    fun ipv6UdpDnsParsingAndReplyChecksumAreValid() {
        val dnsQuery = byteArrayOf(
            0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x07, 'e'.code.toByte(), 'x'.code.toByte(), 'a'.code.toByte(), 'm'.code.toByte(),
            'p'.code.toByte(), 'l'.code.toByte(), 'e'.code.toByte(),
            0x03, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(), 0x00,
            0x00, 0x1C, 0x00, 0x01
        )
        val udpLen = 8 + dnsQuery.size
        val req = ByteArray(40 + udpLen)
        req[0] = 0x60.toByte() // IPv6
        req[4] = (udpLen shr 8).toByte()
        req[5] = udpLen.toByte()
        req[6] = 17 // UDP
        req[7] = 64
        // src = fd00:b10c::2
        req[8] = 0xFD.toByte(); req[9] = 0x00; req[10] = 0xB1.toByte(); req[11] = 0x0C; req[23] = 0x02
        // dst = fd00:b10c::1
        req[24] = 0xFD.toByte(); req[25] = 0x00; req[26] = 0xB1.toByte(); req[27] = 0x0C; req[39] = 0x01
        // src port 54321 -> dst port 53
        req[40] = 0xD4.toByte(); req[41] = 0x31
        req[42] = 0x00; req[43] = 53
        req[44] = (udpLen shr 8).toByte(); req[45] = udpLen.toByte()
        dnsQuery.copyInto(req, 48)

        val parsed = ProtectionPolicy.parseIpv6UdpDnsPacket(req)!!
        assertEquals(40, parsed.udpOffset)
        assertEquals(dnsQuery.toList(), parsed.query.toList())

        val dnsAnswer = dnsQuery.copyOf().also { it[2] = 0x81.toByte(); it[3] = 0x83.toByte() }
        val reply = ProtectionPolicy.buildIpv6UdpReply(req, parsed.udpOffset, dnsAnswer)!!

        // Addresses & ports swapped cleanly
        assertEquals(req.slice(24..39), reply.slice(8..23))
        assertEquals(req.slice(8..23), reply.slice(24..39))
        assertEquals(0, reply[40].toInt() and 0xFF)
        assertEquals(53, reply[41].toInt() and 0xFF)
        assertEquals(0xD4, reply[42].toInt() and 0xFF)
        assertEquals(0x31, reply[43].toInt() and 0xFF)

        // RFC 8200 checksum non-zero and folds with stored checksum to 0xFFFF
        val storedChecksum = ((reply[46].toInt() and 0xFF) shl 8) or (reply[47].toInt() and 0xFF)
        assertTrue(storedChecksum != 0)
        assertEquals(storedChecksum, ProtectionPolicy.computeIpv6UdpChecksum(reply, 40))

        // Non-UDP or non-DNS IPv6 packets are ignored
        val nonDns = req.copyOf().also { it[43] = 80 }
        assertNull(ProtectionPolicy.parseIpv6UdpDnsPacket(nonDns))
    }

    @Test
    fun accessibilityGuardSkipsPasswordAndPinFieldsBeforeEvaluatingText() {
        // Password inputType constants from android.text.InputType:
        // TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_PASSWORD = 1 | 0x80 = 0x81
        // TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_VISIBLE_PASSWORD = 1 | 0x90 = 0x91
        // TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_WEB_PASSWORD = 1 | 0xE0 = 0xE1
        // TYPE_CLASS_NUMBER | TYPE_NUMBER_VARIATION_PASSWORD = 2 | 0x10 = 0x12
        assertTrue(ContentGuardPolicy.isPasswordInputType(0x81))
        assertTrue(ContentGuardPolicy.isPasswordInputType(0x91))
        assertTrue(ContentGuardPolicy.isPasswordInputType(0xE1))
        assertTrue(ContentGuardPolicy.isPasswordInputType(0x12))

        // Regular text / URI fields are NOT password fields
        assertFalse(ContentGuardPolicy.isPasswordInputType(0))
        assertFalse(ContentGuardPolicy.isPasswordInputType(0x01))
        assertFalse(ContentGuardPolicy.isPasswordInputType(0x11)) // TYPE_TEXT_VARIATION_URI

        // Even if text in a password field matches a personal keyword or adult word, evaluateNode returns NONE
        assertEquals(
            GuardActionType.NONE,
            ContentGuardPolicy.evaluateNode(
                packageName = "com.android.chrome",
                rawText = "nsfw-secret-passphrase",
                isPassword = true,
                inputType = 0x01,
                personalKeywords = setOf("nsfw")
            ).action
        )
        assertEquals(
            GuardActionType.NONE,
            ContentGuardPolicy.evaluateNode(
                packageName = "com.android.chrome",
                rawText = "nsfw-secret-passphrase",
                isPassword = false,
                inputType = 0xE1,
                personalKeywords = setOf("nsfw")
            ).action
        )

        // Regular browser field still triggers REDIRECT_BLOCK
        assertEquals(
            GuardActionType.REDIRECT_BLOCK,
            ContentGuardPolicy.evaluateNode(
                packageName = "com.android.chrome",
                rawText = "https://example.com/porn",
                isPassword = false,
                inputType = 0x11,
                personalKeywords = emptySet()
            ).action
        )
    }

    @Test
    fun bundledPassagesAreFreeAndGplCompatible() {
        val candidates = listOf(
            java.io.File("src/main/assets/passages.json"),
            java.io.File("app/src/main/assets/passages.json")
        )
        val passagesFile = candidates.firstOrNull { it.isFile }
            ?: error("Could not locate passages.json from working directory")
        val content = passagesFile.readText()
        val licenseMatches = Regex("\"license\"\\s*:\\s*\"([^\"]+)\"").findAll(content).toList()
        val sourceMatches = Regex("\"source\"\\s*:\\s*\"([^\"]+)\"").findAll(content).toList()
        assertTrue(licenseMatches.size >= 50)
        assertEquals(sourceMatches.size, licenseMatches.size)
        for (match in licenseMatches) {
            val lic = match.groupValues[1]
            assertFalse("Disallowed non-commercial/ND license: $lic", lic.contains("NC") || lic.contains("ND"))
            assertTrue(
                "License must be Public Domain, CC BY, CC BY-SA, or GPL-3.0: $lic",
                lic.contains("Public Domain") || lic.contains("CC BY 3.0") || lic.contains("CC BY-SA 4.0") || lic.contains("GPL-3.0")
            )
        }
    }

    @Test
    fun bundledAdultHostsIndexLoadsQuicklyAndRespectsExemptions() {
        val candidates = listOf(
            java.io.File("src/main/assets/adult_hosts.txt.gz"),
            java.io.File("app/src/main/assets/adult_hosts.txt.gz")
        )
        val hostsFile = candidates.firstOrNull { it.isFile }
            ?: error("Could not locate adult_hosts.txt.gz from working directory")

        val index = java.util.zip.GZIPInputStream(hostsFile.inputStream()).use { gz ->
            HostBlockIndex.fromStream(gz)
        }
        assertTrue("Expected >= 70,000 indexed domains, found ${index.size}", index.size >= 70_000)

        // Exact + subdomain match from bundled index
        assertTrue(index.containsHostOrParent("0310love.com"))
        assertTrue(index.containsHostOrParent("cdn.0310love.com"))
        assertTrue(
            ProtectionPolicy.isDomainBlocked(
                host = "cdn.0310love.com",
                blockedDomains = emptySet(),
                allowedDomains = emptySet(),
                extraIndex = index
            )
        )

        // Allowlist overrides adult index cleanly
        assertFalse(
            ProtectionPolicy.isDomainBlocked(
                host = "cdn.0310love.com",
                blockedDomains = emptySet(),
                allowedDomains = setOf("0310love.com"),
                extraIndex = index
            )
        )

        // Safe / harmless / protected domains remain unblocked by the index
        assertFalse(index.containsHostOrParent("example.com"))
        assertFalse(index.containsHostOrParent("www.nhs.uk"))
        assertFalse(index.containsHostOrParent("988lifeline.org"))
        assertFalse(index.containsHostOrParent("not0310love.com"))
    }

    @Test
    fun slowUnlock24hAnd48hTransitionsWorkAndPreventSilentWeakening() {
        assertTrue(SlowUnlockPolicy.isWeakeningDuration(SlowUnlockDuration.HOURS_48, SlowUnlockDuration.HOURS_24))
        assertTrue(SlowUnlockPolicy.isWeakeningDuration(SlowUnlockDuration.HOURS_24, SlowUnlockDuration.OFF))
        assertFalse(SlowUnlockPolicy.isWeakeningDuration(SlowUnlockDuration.OFF, SlowUnlockDuration.HOURS_24))
        assertFalse(SlowUnlockPolicy.isWeakeningDuration(SlowUnlockDuration.HOURS_24, SlowUnlockDuration.HOURS_48))
        assertFalse(SlowUnlockPolicy.isWeakeningDuration(SlowUnlockDuration.HOURS_24, SlowUnlockDuration.HOURS_24))

        val disabled = SlowUnlockPolicy.evaluate(SlowUnlockDuration.OFF, requestedAtMillis = 0L, nowMillis = 1_000_000L)
        assertEquals(SlowUnlockStatus.DISABLED, disabled.status)

        val t0 = 1_700_000_000_000L
        assertEquals(
            SlowUnlockStatus.LOCKED,
            SlowUnlockPolicy.evaluate(SlowUnlockDuration.HOURS_24, 0L, t0).status
        )

        val wait12h = SlowUnlockPolicy.evaluate(
            SlowUnlockDuration.HOURS_24,
            requestedAtMillis = t0,
            nowMillis = t0 + 12L * 3600_000L
        )
        assertEquals(SlowUnlockStatus.WAITING, wait12h.status)
        assertEquals(12L * 3600_000L, wait12h.remainingWaitMillis)
        assertEquals("12h 0m 0s", SlowUnlockPolicy.formatDurationExact(wait12h.remainingWaitMillis))

        val wait36hOf48 = SlowUnlockPolicy.evaluate(
            SlowUnlockDuration.HOURS_48,
            requestedAtMillis = t0,
            nowMillis = t0 + 12L * 3600_000L
        )
        assertEquals(SlowUnlockStatus.WAITING, wait36hOf48.status)
        assertEquals("36h 0m 0s", SlowUnlockPolicy.formatDurationExact(wait36hOf48.remainingWaitMillis))

        val ready = SlowUnlockPolicy.evaluate(
            SlowUnlockDuration.HOURS_24,
            requestedAtMillis = t0,
            nowMillis = t0 + 24L * 3600_000L + 30L * 60_000L
        )
        assertEquals(SlowUnlockStatus.READY, ready.status)
        assertEquals(90L * 60_000L, ready.remainingWindowMillis)

        val expired = SlowUnlockPolicy.evaluate(
            SlowUnlockDuration.HOURS_24,
            requestedAtMillis = t0,
            nowMillis = t0 + 26L * 3600_000L
        )
        assertEquals(SlowUnlockStatus.EXPIRED, expired.status)
    }

    @Test
    fun bypassGuardEnforcesVpnDelayBedtimeUpgradeAndProtectsCoreApps() {
        assertTrue(BypassGuardPolicy.isKnownVpnPackage("com.protonvpn.android"))
        assertTrue(BypassGuardPolicy.isKnownVpnPackage("org.torproject.torbrowser"))
        assertFalse(BypassGuardPolicy.isKnownVpnPackage("com.android.dialer"))
        assertFalse(BypassGuardPolicy.isKnownVpnPackage("com.example.vpntimerapp"))

        // Known VPN gets minimum DELAY when guardVpnApps = true
        assertEquals(
            AppMode.DELAY,
            BypassGuardPolicy.effectiveAppMode(
                baseMode = AppMode.ALLOW,
                isProtected = false,
                isKnownVpn = true,
                guardVpnApps = true,
                isBedtimeActive = false
            )
        )
        // Explicit BLOCK stays BLOCK; ALLOW returns when guard is off
        assertEquals(
            AppMode.BLOCK,
            BypassGuardPolicy.effectiveAppMode(
                baseMode = AppMode.BLOCK,
                isProtected = false,
                isKnownVpn = true,
                guardVpnApps = true,
                isBedtimeActive = false
            )
        )
        assertEquals(
            AppMode.ALLOW,
            BypassGuardPolicy.effectiveAppMode(
                baseMode = AppMode.ALLOW,
                isProtected = false,
                isKnownVpn = true,
                guardVpnApps = false,
                isBedtimeActive = false
            )
        )

        // Bedtime upgrades DELAY to strict BLOCK, but never touches ALLOW or protected apps
        assertEquals(
            AppMode.BLOCK,
            BypassGuardPolicy.effectiveAppMode(
                baseMode = AppMode.DELAY,
                isProtected = false,
                isKnownVpn = false,
                guardVpnApps = false,
                isBedtimeActive = true
            )
        )
        assertEquals(
            AppMode.ALLOW,
            BypassGuardPolicy.effectiveAppMode(
                baseMode = AppMode.ALLOW,
                isProtected = false,
                isKnownVpn = false,
                guardVpnApps = false,
                isBedtimeActive = true
            )
        )
        assertEquals(
            AppMode.ALLOW,
            BypassGuardPolicy.effectiveAppMode(
                baseMode = AppMode.BLOCK,
                isProtected = true,
                isKnownVpn = true,
                guardVpnApps = true,
                isBedtimeActive = true
            )
        )
    }

    @Test
    fun bedtimeWindowHandlesOvernightSameDayAndWeakeningDetection() {
        // Overnight 22:00 -> 07:00
        assertTrue(BedtimePolicy.isWithinBedtime(true, 22 * 60, 7 * 60, 22 * 60))
        assertTrue(BedtimePolicy.isWithinBedtime(true, 22 * 60, 7 * 60, 23 * 60 + 30))
        assertTrue(BedtimePolicy.isWithinBedtime(true, 22 * 60, 7 * 60, 6 * 60 + 59))
        assertFalse(BedtimePolicy.isWithinBedtime(true, 22 * 60, 7 * 60, 7 * 60))
        assertFalse(BedtimePolicy.isWithinBedtime(true, 22 * 60, 7 * 60, 21 * 60 + 59))
        assertFalse(BedtimePolicy.isWithinBedtime(false, 22 * 60, 7 * 60, 23 * 60))

        // Same-day 01:00 -> 06:00
        assertTrue(BedtimePolicy.isWithinBedtime(true, 60, 360, 120))
        assertFalse(BedtimePolicy.isWithinBedtime(true, 60, 360, 360))

        assertEquals(540, BedtimePolicy.durationMinutes(22 * 60, 7 * 60))
        assertEquals("22:00", BedtimePolicy.formatMinutesOfDay(22 * 60))
        assertEquals("07:05", BedtimePolicy.formatMinutesOfDay(7 * 60 + 5))

        // Shortening or turning off bedtime counts as weakening
        assertTrue(BedtimePolicy.isWeakeningChange(true, false, 22 * 60, 7 * 60, 22 * 60, 7 * 60))
        assertTrue(BedtimePolicy.isWeakeningChange(true, true, 22 * 60, 7 * 60, 23 * 60, 7 * 60))
        // Extending or turning on does not count as weakening
        assertFalse(BedtimePolicy.isWeakeningChange(false, true, 22 * 60, 7 * 60, 22 * 60, 7 * 60))
        assertFalse(BedtimePolicy.isWeakeningChange(true, true, 22 * 60, 7 * 60, 21 * 60, 8 * 60))
    }

    @Test
    fun settingsGuardBlocksTamperingWhileHonoringSlowUnlockReadyAndMaintenancePause() {
        // Blocks Blockerolli App Info Force Stop / Uninstall / Deactivate
        assertEquals(
            SettingsGuardAction.BLOCK_SETTINGS_TAMPER,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf("App info", "Blockerolli", "Uninstall", "Force stop"),
                guardEnabled = true,
                isSlowUnlockReady = false,
                isMaintenancePauseActive = false
            )
        )
        // Blocks VPN disconnect for Blockerolli
        assertEquals(
            SettingsGuardAction.BLOCK_SETTINGS_TAMPER,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf("VPN", "Blockerolli", "Disconnect", "Cancel"),
                guardEnabled = true,
                isSlowUnlockReady = false,
                isMaintenancePauseActive = false
            )
        )
        // Does NOT block App Battery Usage screen or unrelated apps
        assertEquals(
            SettingsGuardAction.ALLOW,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf("App battery usage", "Blockerolli", "Unrestricted", "Optimized"),
                guardEnabled = true,
                isSlowUnlockReady = false,
                isMaintenancePauseActive = false
            )
        )
        assertEquals(
            SettingsGuardAction.ALLOW,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf("App info", "Calculator", "Force stop", "Uninstall"),
                guardEnabled = true,
                isSlowUnlockReady = false,
                isMaintenancePauseActive = false
            )
        )
        // Slow Unlock READY or 5m Maintenance Pause cleanly opens Settings without lock-out
        assertEquals(
            SettingsGuardAction.ALLOW,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf("App info", "Blockerolli", "Uninstall", "Force stop"),
                guardEnabled = true,
                isSlowUnlockReady = true,
                isMaintenancePauseActive = false
            )
        )
        assertEquals(
            SettingsGuardAction.ALLOW,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf("App info", "Blockerolli", "Uninstall", "Force stop"),
                guardEnabled = true,
                isSlowUnlockReady = false,
                isMaintenancePauseActive = true
            )
        )
    }

    @Test
    fun contentGuardRedirectsKnownWebProxiesWhenEnabled() {
        val blocked = ContentGuardPolicy.evaluateNode(
            packageName = "com.android.chrome",
            rawText = "https://www.croxyproxy.com/",
            isPassword = false,
            inputType = 0x11,
            personalKeywords = emptySet(),
            blockWebProxies = true
        )
        assertEquals(GuardActionType.REDIRECT_BLOCK, blocked.action)

        val allowedWhenDisabled = ContentGuardPolicy.evaluateNode(
            packageName = "com.android.chrome",
            rawText = "https://www.croxyproxy.com/",
            isPassword = false,
            inputType = 0x11,
            personalKeywords = emptySet(),
            blockWebProxies = false
        )
        assertEquals(GuardActionType.NONE, allowedWhenDisabled.action)
    }

    @Test
    fun appListFilterSupportsSearchByNamePackageAndRuleFilters() {
        val sample = listOf(
            ManagedApp("com.zhiliaoapp.musically", "TikTok", AppMode.BLOCK, installed = true),
            ManagedApp("com.twitter.android", "X (Twitter)", AppMode.DELAY, installed = true),
            ManagedApp("com.protonvpn.android", "Proton VPN", AppMode.DELAY, installed = true),
            ManagedApp("org.wikipedia", "Wikipedia", AppMode.ALLOW, installed = true)
        )

        assertEquals(4, AppListFilterPolicy.filterApps(sample, "", AppListFilter.ALL).size)
        assertEquals(
            listOf("com.zhiliaoapp.musically", "com.twitter.android", "com.protonvpn.android"),
            AppListFilterPolicy.filterApps(sample, "", AppListFilter.RESTRICTED).map { it.packageName }
        )
        assertEquals(
            listOf("com.zhiliaoapp.musically"),
            AppListFilterPolicy.filterApps(sample, "", AppListFilter.BLOCKED).map { it.packageName }
        )
        assertEquals(
            listOf("com.twitter.android", "com.protonvpn.android"),
            AppListFilterPolicy.filterApps(sample, "", AppListFilter.DELAYED).map { it.packageName }
        )
        assertEquals(
            listOf("com.protonvpn.android"),
            AppListFilterPolicy.filterApps(sample, "", AppListFilter.VPNS).map { it.packageName }
        )

        // Search by label or package name
        assertEquals(
            listOf("com.zhiliaoapp.musically"),
            AppListFilterPolicy.filterApps(sample, "tik", AppListFilter.ALL).map { it.packageName }
        )
        assertEquals(
            listOf("com.twitter.android"),
            AppListFilterPolicy.filterApps(sample, "twitter", AppListFilter.RESTRICTED).map { it.packageName }
        )
        assertTrue(AppListFilterPolicy.filterApps(sample, "wikipedia", AppListFilter.BLOCKED).isEmpty())
    }

    @Test
    fun dnsServFailAndLocalizedSettingsTamperGuardWorkCorrectly() {
        val dnsQuery = byteArrayOf(
            0x42, 0x24, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x07, 'e'.code.toByte(), 'x'.code.toByte(), 'a'.code.toByte(), 'm'.code.toByte(),
            'p'.code.toByte(), 'l'.code.toByte(), 'e'.code.toByte(),
            0x03, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(), 0x00,
            0x00, 0x01, 0x00, 0x01
        )
        val servFail = ProtectionPolicy.buildDnsServFailReply(dnsQuery)
        assertEquals(0x42.toByte(), servFail[0])
        assertEquals(0x24.toByte(), servFail[1])
        assertEquals(0x81.toByte(), servFail[2])
        assertEquals(0x82.toByte(), servFail[3])
        assertEquals(0, ((servFail[6].toInt() and 0xFF) shl 8) or (servFail[7].toInt() and 0xFF))

        // Localized Arabic / Spanish Settings tampering screens still trigger BLOCK_SETTINGS_TAMPER
        assertEquals(
            SettingsGuardAction.BLOCK_SETTINGS_TAMPER,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf("معلومات التطبيق", "Blockerolli", "فرض الإيقاف", "إلغاء التثبيت"),
                guardEnabled = true,
                isSlowUnlockReady = false,
                isMaintenancePauseActive = false
            )
        )
        assertEquals(
            SettingsGuardAction.BLOCK_SETTINGS_TAMPER,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf("Info. de aplicación", "Blockerolli", "Forzar detención", "Desinstalar"),
                guardEnabled = true,
                isSlowUnlockReady = false,
                isMaintenancePauseActive = false
            )
        )
        // Safe screen for Blockerolli still stays allowed
        assertEquals(
            SettingsGuardAction.ALLOW,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf("البطارية", "Blockerolli", "غير مقيد"),
                guardEnabled = true,
                isSlowUnlockReady = false,
                isMaintenancePauseActive = false
            )
        )
    }

    @Test
    fun deviceAdminActivationPromptIsAllowedWhileTamperingRemainsBlocked() {
        // Android / OnePlus Device Admin activation prompt (even if it mentions Uninstall Guard or Uninstall app)
        assertEquals(
            SettingsGuardAction.ALLOW,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf(
                    "Activate device admin app?",
                    "Blockerolli Protection",
                    "Keeps Blockerolli active on your device and prevents accidental one-tap removal.",
                    "Activate this device admin app",
                    "Cancel",
                    "Uninstall app"
                ),
                guardEnabled = true,
                isSlowUnlockReady = false,
                isMaintenancePauseActive = false
            )
        )
        // Pending activation flag allows localized OEM prompts without English phrase
        assertEquals(
            SettingsGuardAction.ALLOW,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf("Blockerolli", "Activate", "Cancel", "Uninstall"),
                guardEnabled = true,
                isSlowUnlockReady = false,
                isMaintenancePauseActive = false,
                isDeviceAdminActivationPending = true
            )
        )
        // Hard tampering (Deactivate, Force stop, Clear data) STILL blocks even during pending activation
        assertEquals(
            SettingsGuardAction.BLOCK_SETTINGS_TAMPER,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf("Blockerolli", "Deactivate this device admin app", "Cancel"),
                guardEnabled = true,
                isSlowUnlockReady = false,
                isMaintenancePauseActive = false,
                isDeviceAdminActivationPending = true
            )
        )
        assertEquals(
            SettingsGuardAction.BLOCK_SETTINGS_TAMPER,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf("App info", "Blockerolli", "Force stop", "Uninstall"),
                guardEnabled = true,
                isSlowUnlockReady = false,
                isMaintenancePauseActive = false,
                isDeviceAdminActivationPending = true
            )
        )
        // Standalone "uninstallation" text without whole-word "uninstall" action doesn't self-trigger
        assertEquals(
            SettingsGuardAction.ALLOW,
            SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = "com.android.settings",
                windowTexts = listOf("Blockerolli", "Uninstall Guard", "Prevents accidental uninstallation"),
                guardEnabled = true,
                isSlowUnlockReady = false,
                isMaintenancePauseActive = false
            )
        )
    }

    @Test
    fun tempBlockPolicyAndEffectiveModesWorkCleanly() {
        assertNull(TempBlockPolicy.parseMinutesInput(""))
        assertNull(TempBlockPolicy.parseMinutesInput("0"))
        assertNull(TempBlockPolicy.parseMinutesInput("-10"))
        assertEquals(45, TempBlockPolicy.parseMinutesInput(" 45 "))
        assertEquals(TempBlockPolicy.MAX_MINUTES, TempBlockPolicy.parseMinutesInput("5000"))

        val now = 1_700_000_000_000L
        val expiry = TempBlockPolicy.computeExpiryMillis(now, 30)
        assertTrue(TempBlockPolicy.isActive(expiry, now + 10_000L))
        assertFalse(TempBlockPolicy.isActive(expiry, expiry))
        assertEquals("30m", TempBlockPolicy.formatShortRemaining(30 * 60_000L))
        assertEquals("1h 30m", TempBlockPolicy.formatShortRemaining(90 * 60_000L))
        assertEquals("45s", TempBlockPolicy.formatShortRemaining(45_000L))

        // Per-app temp block overrides ALLOW -> BLOCK, but never touches protected apps
        assertEquals(
            AppMode.BLOCK,
            BypassGuardPolicy.effectiveAppMode(
                baseMode = AppMode.ALLOW,
                isProtected = false,
                isKnownVpn = false,
                guardVpnApps = false,
                isBedtimeActive = false,
                isTempBlocked = true
            )
        )
        assertEquals(
            AppMode.ALLOW,
            BypassGuardPolicy.effectiveAppMode(
                baseMode = AppMode.ALLOW,
                isProtected = true,
                isKnownVpn = false,
                guardVpnApps = false,
                isBedtimeActive = false,
                isTempBlocked = true
            )
        )

        // Global focus temp block upgrades DELAY -> BLOCK, leaves ALLOW untouched
        assertEquals(
            AppMode.BLOCK,
            BypassGuardPolicy.effectiveAppMode(
                baseMode = AppMode.DELAY,
                isProtected = false,
                isKnownVpn = false,
                guardVpnApps = false,
                isBedtimeActive = false,
                isFocusTempBlockActive = true
            )
        )
        assertEquals(
            AppMode.ALLOW,
            BypassGuardPolicy.effectiveAppMode(
                baseMode = AppMode.ALLOW,
                isProtected = false,
                isKnownVpn = false,
                guardVpnApps = false,
                isBedtimeActive = false,
                isFocusTempBlockActive = true
            )
        )
    }

    @Test
    fun slowUnlockScopeSelectionGatesOnlyChosenFeatures() {
        val defaults = SlowUnlockPolicy.defaultScopes
        assertTrue(SlowUnlockScope.CORE_PROTECTION in defaults)
        assertTrue(SlowUnlockScope.TAMPER_GUARDS in defaults)
        assertTrue(SlowUnlockScope.WEB_FILTERS in defaults)
        assertFalse(SlowUnlockScope.BEDTIME in defaults)

        // When Slow Unlock is OFF, nothing is gated
        assertFalse(SlowUnlockPolicy.isScopeGated(SlowUnlockDuration.OFF, defaults, SlowUnlockScope.CORE_PROTECTION))
        assertFalse(SlowUnlockPolicy.isScopeGated(SlowUnlockDuration.OFF, defaults, null))

        // When 24h is active, only enabled scopes (and null self-lock changes) are gated
        assertTrue(SlowUnlockPolicy.isScopeGated(SlowUnlockDuration.HOURS_24, defaults, SlowUnlockScope.CORE_PROTECTION))
        assertFalse(SlowUnlockPolicy.isScopeGated(SlowUnlockDuration.HOURS_24, defaults, SlowUnlockScope.BEDTIME))
        assertFalse(SlowUnlockPolicy.isScopeGated(SlowUnlockDuration.HOURS_24, defaults, SlowUnlockScope.APP_RULES))
        assertTrue(SlowUnlockPolicy.isScopeGated(SlowUnlockDuration.HOURS_24, defaults, null))

        assertTrue(SlowUnlockPolicy.isScopeWeakening(wasEnabled = true, willBeEnabled = false))
        assertFalse(SlowUnlockPolicy.isScopeWeakening(wasEnabled = false, willBeEnabled = true))
    }

    @Test
    fun contentGuardDetectsNudityPhrasesWhileSkippingHealthAndProtectedApps() {
        val socialNudity = ContentGuardPolicy.evaluateNode(
            packageName = "com.twitter.android",
            rawText = "Content warning: explicit nudity in this post",
            isPassword = false,
            inputType = 0,
            personalKeywords = emptySet()
        )
        assertEquals(GuardActionType.COVER_NODE, socialNudity.action)

        val browserNudity = ContentGuardPolicy.evaluateNode(
            packageName = "com.android.chrome",
            rawText = "Watch leaked nudes online",
            isPassword = false,
            inputType = 0,
            personalKeywords = emptySet()
        )
        assertEquals(GuardActionType.REDIRECT_BLOCK, browserNudity.action)

        // Medical / anatomy pages stay allowed
        val medicalPage = ContentGuardPolicy.evaluateNode(
            packageName = "com.android.chrome",
            rawText = "Dermatology clinic breastfeeding and mammogram anatomy guide",
            isPassword = false,
            inputType = 0,
            personalKeywords = emptySet()
        )
        assertEquals(GuardActionType.NONE, medicalPage.action)

        // Visual scan scoping skips protected, system, and settings packages
        assertTrue(ContentGuardPolicy.shouldVisualScan("com.android.chrome"))
        assertTrue(ContentGuardPolicy.shouldVisualScan("com.instagram.android"))
        assertTrue(ContentGuardPolicy.shouldVisualScan("com.example.custom", isUserRestrictedApp = true))
        assertFalse(ContentGuardPolicy.shouldVisualScan("com.example.custom", isUserRestrictedApp = false))
        assertFalse(ContentGuardPolicy.shouldVisualScan("com.android.settings", isUserRestrictedApp = true))
        assertFalse(ContentGuardPolicy.shouldVisualScan("com.android.systemui", isUserRestrictedApp = true))
        assertFalse(ContentGuardPolicy.shouldVisualScan("com.google.android.dialer", isUserRestrictedApp = true))
    }

    @Test
    fun visualNudityDetectorDetectsShadedSkinClustersAndRejectsFlatUiAndDarkScreens() {
        val w = 64
        val h = 96

        fun argb(r: Int, g: Int, b: Int): Int =
            (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

        // 1. Dark/blue neutral screen -> NOT detected
        val darkScreen = IntArray(w * h) { argb(24, 32, 48) }
        assertFalse(VisualNudityDetector.analyzePixels(darkScreen, w, h, VisualNuditySensitivity.HIGH).detected)

        // 2. Solid flat peach UI theme (zero shading variance) -> NOT detected
        val flatPeach = IntArray(w * h) { argb(225, 178, 146) }
        assertFalse(VisualNudityDetector.analyzePixels(flatPeach, w, h, VisualNuditySensitivity.HIGH).detected)

        // 3. Tiny profile avatar with shaded skin (only ~3% of frame) -> NOT detected
        val tinyAvatar = IntArray(w * h) { argb(240, 240, 240) }
        for (y in 20 until 32) {
            for (x in 10 until 22) {
                val shade = ((x - 10) * 3) + ((y - 20) * 2)
                tinyAvatar[y * w + x] = argb(215 - shade, 165 - shade, 132 - shade)
            }
        }
        assertFalse(VisualNudityDetector.analyzePixels(tinyAvatar, w, h, VisualNuditySensitivity.MEDIUM).detected)

        // 4. Large shaded skin-tone photo occupying middle ~40% of viewport -> DETECTED with bounds
        val shadedPhoto = IntArray(w * h) { argb(20, 22, 26) }
        for (y in 22 until 74) {
            for (x in 12 until 52) {
                val dx = (x - 32).toDouble() / 20.0
                val dy = (y - 48).toDouble() / 26.0
                val factor = (1.0 - 0.35 * (dx * dx + dy * dy)).coerceIn(0.65, 1.0)
                val r = (224 * factor).toInt()
                val g = (172 * factor).toInt()
                val b = (138 * factor).toInt()
                shadedPhoto[y * w + x] = argb(r, g, b)
            }
        }
        val detected = VisualNudityDetector.analyzePixels(shadedPhoto, w, h, VisualNuditySensitivity.MEDIUM)
        assertTrue(detected.detected)
        val bounds = detected.bounds
        assertNotNull(bounds)
        assertTrue(bounds!!.left < bounds.right)
        assertTrue(bounds.top < bounds.bottom)
    }

    @Test
    fun contentGuardAllowsBenignPornMetaphorsAndRecoveryWhileBlockingExplicitPorn() {
        // Benign metaphorical compounds ("food porn", "earth porn", URL-encoded searches, subreddits) stay allowed
        val benignCases = listOf(
            "com.android.chrome" to "Best food porn recipes for dinner",
            "com.android.chrome" to "https://www.google.com/search?q=food+porn+recipes",
            "com.android.chrome" to "https://www.google.com/search?q=earth%20porn%20wallpapers",
            "com.android.chrome" to "https://www.google.com/search?q=power%20washing%20porn",
            "com.reddit.frontpage" to "r/FoodPorn · Homemade tonkotsu ramen",
            "com.twitter.android" to "Pure architecture porn and coffee porn today",
            // Recovery, anti-porn, and blocker queries stay allowed
            "com.android.chrome" to "How to quit porn addiction step by step",
            "com.android.chrome" to "https://www.google.com/search?q=best+porn+blocker+android",
            "com.reddit.frontpage" to "30 days porn-free recovery milestone"
        )
        for ((pkg, text) in benignCases) {
            assertEquals(
                "Expected NONE for benign text: $text",
                GuardActionType.NONE,
                ContentGuardPolicy.evaluateNodeText(pkg, text, emptySet()).action
            )
        }

        // Explicit porn URLs, searches, boundary traps, and explicit brands remain blocked
        val explicitBrowserCases = listOf(
            "https://example.com/porn",
            "watch porn online free",
            "free porn videos",
            "nonstop porn stream",
            "casino porn videos",
            "food porn on pornhub.com",
            "https://example.com/porn?q=food+porn"
        )
        for (text in explicitBrowserCases) {
            assertEquals(
                "Expected REDIRECT_BLOCK for explicit browser text: $text",
                GuardActionType.REDIRECT_BLOCK,
                ContentGuardPolicy.evaluateNodeText("com.android.chrome", text, emptySet()).action
            )
        }

        assertEquals(
            GuardActionType.COVER_NODE,
            ContentGuardPolicy.evaluateNodeText("com.twitter.android", "free porn link in bio", emptySet()).action
        )
    }

    @Test
    fun visualNudityDetectorIgnoresFacesPortraitsAndFoodWhileDetectingExposedBody() {
        val w = 128
        val h = 256
        val scratch = VisualNudityDetector.ScratchBuffer(w * h)

        fun argb(r: Int, g: Int, b: Int): Int =
            (0xFF shl 24) or ((r.coerceIn(0, 255)) shl 16) or ((g.coerceIn(0, 255)) shl 8) or (b.coerceIn(0, 255))

        fun fillEllipse(
            buf: IntArray,
            cx: Double,
            cy: Double,
            rx: Double,
            ry: Double,
            colorFn: (Double, Double) -> Int
        ) {
            val y0 = (cy - ry).toInt().coerceAtLeast(0)
            val y1 = (cy + ry).toInt().coerceAtMost(h - 1)
            val x0 = (cx - rx).toInt().coerceAtLeast(0)
            val x1 = (cx + rx).toInt().coerceAtMost(w - 1)
            for (y in y0..y1) {
                val dy = (y - cy) / ry
                for (x in x0..x1) {
                    val dx = (x - cx) / rx
                    if (dx * dx + dy * dy <= 1.0) {
                        buf[y * w + x] = colorFn(dx, dy)
                    }
                }
            }
        }

        fun makeCloseUpFace(baseR: Int, baseG: Int, baseB: Int): IntArray {
            val img = IntArray(w * h) { argb(30, 34, 42) }
            // Head hair behind forehead
            fillEllipse(img, 64.0, 108.0, 46.0, 62.0) { _, _ -> argb(26, 20, 18) }
            // Face oval with natural lighting gradient
            fillEllipse(img, 64.0, 128.0, 42.0, 60.0) { dx, dy ->
                val f = (1.0 - 0.28 * (dx * dx + dy * dy)).coerceIn(0.68, 1.0)
                argb((baseR * f).toInt(), (baseG * f).toInt(), (baseB * f).toInt())
            }
            // Eyebrows
            fillEllipse(img, 46.0, 106.0, 11.0, 3.0) { _, _ -> argb(34, 24, 20) }
            fillEllipse(img, 82.0, 106.0, 11.0, 3.0) { _, _ -> argb(34, 24, 20) }
            // Left & right eyes (white sclera + dark iris)
            fillEllipse(img, 46.0, 118.0, 9.5, 5.5) { _, _ -> argb(235, 232, 228) }
            fillEllipse(img, 46.0, 118.0, 4.5, 4.5) { _, _ -> argb(28, 22, 18) }
            fillEllipse(img, 82.0, 118.0, 9.5, 5.5) { _, _ -> argb(235, 232, 228) }
            fillEllipse(img, 82.0, 118.0, 4.5, 4.5) { _, _ -> argb(28, 22, 18) }
            // Mouth
            fillEllipse(img, 64.0, 158.0, 15.0, 4.5) { _, _ -> argb(115, 52, 54) }
            return img
        }

        // 1. Close-up human face WITH FaceDetector exclusion box -> NOT detected even on HIGH
        val lightFace = makeCloseUpFace(220, 170, 138)
        val faceBox = listOf(NormalizedRect(0.14f, 0.22f, 0.86f, 0.78f))
        assertFalse(
            VisualNudityDetector.analyzePixels(
                lightFace, w, h, VisualNuditySensitivity.HIGH, excludedFaceBoxes = faceBox, scratch = scratch
            ).detected
        )

        // 2. Close-up human face WITHOUT FaceDetector box (intrinsic eye/mouth fallback) -> NOT detected
        assertFalse(
            VisualNudityDetector.analyzePixels(
                lightFace, w, h, VisualNuditySensitivity.HIGH, excludedFaceBoxes = emptyList(), scratch = scratch
            ).detected
        )
        val darkFace = makeCloseUpFace(116, 78, 56)
        assertFalse(
            VisualNudityDetector.analyzePixels(
                darkFace, w, h, VisualNuditySensitivity.HIGH, excludedFaceBoxes = emptyList(), scratch = scratch
            ).detected
        )

        // 3. Talking-head portrait with clothes and hands -> NOT detected
        val talkingHead = IntArray(w * h) { argb(38, 46, 62) }
        fillEllipse(talkingHead, 64.0, 96.0, 24.0, 32.0) { dx, dy ->
            val f = (1.0 - 0.25 * (dx * dx + dy * dy)).coerceIn(0.7, 1.0)
            argb((215 * f).toInt(), (166 * f).toInt(), (134 * f).toInt())
        }
        // Shirt/jacket across torso
        for (y in 132 until 220) {
            for (x in 22 until 106) {
                talkingHead[y * w + x] = argb(42, 68, 108)
            }
        }
        // Two gesturing hands
        fillEllipse(talkingHead, 36.0, 178.0, 10.0, 12.0) { _, _ -> argb(206, 158, 126) }
        fillEllipse(talkingHead, 92.0, 182.0, 10.0, 12.0) { _, _ -> argb(206, 158, 126) }
        val headBox = listOf(NormalizedRect(0.28f, 0.22f, 0.72f, 0.56f))
        assertFalse(
            VisualNudityDetector.analyzePixels(
                talkingHead, w, h, VisualNuditySensitivity.HIGH, excludedFaceBoxes = headBox, scratch = scratch
            ).detected
        )

        // 4. Golden-orange textured pizza / food photo -> NOT detected
        val pizzaFood = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if ((x + y) % 5 == 0) argb(196, 48, 36) // tomato/pepperoni
            else if ((x * 3 + y * 7) % 11 == 0) argb(62, 118, 44) // herbs
            else argb(232 - ((x * 13 + y * 7) % 24), 184 - ((x * 7 + y * 11) % 22), 78) // melted cheese/crust
        }
        assertFalse(
            VisualNudityDetector.analyzePixels(
                pizzaFood, w, h, VisualNuditySensitivity.HIGH, scratch = scratch
            ).detected
        )

        // 5. Rough warm wood grain texture -> NOT detected
        val woodGrain = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            val stripe = if (((x + (y / 4)) % 3) == 0) -42 else 22
            argb(174 + stripe, 124 + stripe, 90 + stripe)
        }
        assertFalse(
            VisualNudityDetector.analyzePixels(
                woodGrain, w, h, VisualNuditySensitivity.HIGH, scratch = scratch
            ).detected
        )

        // 6. Large smooth shaded bare torso (light skin) -> DETECTED
        val bareTorsoLight = IntArray(w * h) { argb(24, 26, 32) }
        for (y in 56 until 204) {
            for (x in 22 until 106) {
                val dx = (x - 64).toDouble() / 42.0
                val dy = (y - 130).toDouble() / 74.0
                val f = (1.0 - 0.30 * (dx * dx + dy * dy)).coerceIn(0.68, 1.0)
                bareTorsoLight[y * w + x] = argb((222 * f).toInt(), (170 * f).toInt(), (136 * f).toInt())
            }
        }
        val lightRes = VisualNudityDetector.analyzePixels(
            bareTorsoLight, w, h, VisualNuditySensitivity.MEDIUM, scratch = scratch
        )
        assertTrue(lightRes.detected)
        assertNotNull(lightRes.bounds)

        // 7. Large smooth shaded bare torso (dark skin) -> DETECTED
        val bareTorsoDark = IntArray(w * h) { argb(18, 22, 28) }
        for (y in 56 until 204) {
            for (x in 22 until 106) {
                val dx = (x - 64).toDouble() / 42.0
                val dy = (y - 130).toDouble() / 74.0
                val f = (1.0 - 0.28 * (dx * dx + dy * dy)).coerceIn(0.70, 1.0)
                bareTorsoDark[y * w + x] = argb((118 * f).toInt(), (78 * f).toInt(), (54 * f).toInt())
            }
        }
        assertTrue(
            VisualNudityDetector.analyzePixels(
                bareTorsoDark, w, h, VisualNuditySensitivity.MEDIUM, scratch = scratch
            ).detected
        )

        // 8. Masked face box at top + large smooth bare torso below -> still DETECTED below face
        val faceAndBody = IntArray(w * h) { argb(24, 26, 32) }
        fillEllipse(faceAndBody, 64.0, 56.0, 16.0, 20.0) { _, _ -> argb(215, 166, 134) }
        for (y in 88 until 216) {
            for (x in 22 until 106) {
                val dx = (x - 64).toDouble() / 42.0
                val dy = (y - 152).toDouble() / 64.0
                val f = (1.0 - 0.30 * (dx * dx + dy * dy)).coerceIn(0.68, 1.0)
                faceAndBody[y * w + x] = argb((220 * f).toInt(), (168 * f).toInt(), (134 * f).toInt())
            }
        }
        val topFaceBox = listOf(NormalizedRect(0.32f, 0.12f, 0.68f, 0.34f))
        val bodyBelowFace = VisualNudityDetector.analyzePixels(
            faceAndBody, w, h, VisualNuditySensitivity.MEDIUM, excludedFaceBoxes = topFaceBox, scratch = scratch
        )
        assertTrue(bodyBelowFace.detected)
        assertNotNull(bodyBelowFace.bounds)
    }

    @Test
    fun appFamilyPolicyLinksStockAndMorpheRevancedSiblingsAndDomains() {
        // YouTube family (stock + Morphe + ReVanced + RVX)
        assertEquals(AppFamily.YOUTUBE, AppFamilyPolicy.familyOf("com.google.android.youtube"))
        assertEquals(AppFamily.YOUTUBE, AppFamilyPolicy.familyOf("app.morphe.android.youtube"))
        assertEquals(AppFamily.YOUTUBE, AppFamilyPolicy.familyOf("app.revanced.android.youtube"))
        assertEquals(AppFamily.YOUTUBE, AppFamilyPolicy.familyOf("app.rvx.android.youtube"))
        assertTrue("youtube.com" in AppFamilyPolicy.domainsForPackage("app.morphe.android.youtube"))
        assertTrue("googlevideo.com" in AppFamilyPolicy.domainsForPackage("com.google.android.youtube"))

        // Instagram family (stock + Morphe + ReVanced + Instander + MyInsta)
        assertEquals(AppFamily.INSTAGRAM, AppFamilyPolicy.familyOf("com.instagram.android"))
        assertEquals(AppFamily.INSTAGRAM, AppFamilyPolicy.familyOf("app.morphe.android.instagram"))
        assertEquals(AppFamily.INSTAGRAM, AppFamilyPolicy.familyOf("com.instander.android"))
        assertEquals(AppFamily.INSTAGRAM, AppFamilyPolicy.familyOf("com.myinsta.android"))
        assertTrue("instagram.com" in AppFamilyPolicy.domainsForPackage("app.morphe.android.instagram"))
        assertTrue("cdninstagram.com" in AppFamilyPolicy.domainsForPackage("com.instagram.android"))

        // Reddit family (stock + Morphe + ReVanced + Infinity)
        assertEquals(AppFamily.REDDIT, AppFamilyPolicy.familyOf("com.reddit.frontpage"))
        assertEquals(AppFamily.REDDIT, AppFamilyPolicy.familyOf("app.morphe.android.reddit"))
        assertEquals(AppFamily.REDDIT, AppFamilyPolicy.familyOf("app.revanced.android.reddit"))
        assertEquals(AppFamily.REDDIT, AppFamilyPolicy.familyOf("ml.docilealligator.infinityforreddit"))
        assertTrue("reddit.com" in AppFamilyPolicy.domainsForPackage("app.morphe.android.reddit"))
        assertTrue("redd.it" in AppFamilyPolicy.domainsForPackage("com.reddit.frontpage"))

        // TikTok, X (including Piko/Morphe), Discord, Snapchat
        assertEquals(AppFamily.TIKTOK, AppFamilyPolicy.familyOf("com.zhiliaoapp.musically"))
        assertEquals(AppFamily.TIKTOK, AppFamilyPolicy.familyOf("app.morphe.android.tiktok"))
        assertEquals(AppFamily.TWITTER, AppFamilyPolicy.familyOf("com.twitter.android"))
        assertEquals(AppFamily.TWITTER, AppFamilyPolicy.familyOf("app.morphe.android.twitter"))
        assertEquals(AppFamily.TWITTER, AppFamilyPolicy.familyOf("app.piko.android.twitter"))
        assertEquals(AppFamily.DISCORD, AppFamilyPolicy.familyOf("com.discord"))
        assertEquals(AppFamily.SNAPCHAT, AppFamilyPolicy.familyOf("com.snapchat.android"))

        // Protected packages and unrelated packages must NEVER match a social family
        assertNull(AppFamilyPolicy.familyOf("com.google.android.dialer"))
        assertNull(AppFamilyPolicy.familyOf("com.android.settings"))
        assertNull(AppFamilyPolicy.familyOf("io.github.h1177111.blockerolli"))
        assertNull(AppFamilyPolicy.familyOf("org.wikipedia"))
        assertTrue(AppFamilyPolicy.domainsForPackage("com.google.android.dialer").isEmpty())
    }

    @Test
    fun visualScanScopingCoversMorpheAppsAndStrictMedicalContextIgnoresGenericFooters() {
        // Morphe / ReVanced clients and alternative browsers are scanned
        assertTrue(ContentGuardPolicy.shouldVisualScan("app.morphe.android.reddit"))
        assertTrue(ContentGuardPolicy.shouldVisualScan("app.morphe.android.instagram"))
        assertTrue(ContentGuardPolicy.shouldVisualScan("app.morphe.android.youtube"))
        assertTrue(ContentGuardPolicy.shouldVisualScan("app.revanced.android.youtube"))
        assertTrue(ContentGuardPolicy.shouldVisualScan("org.cromite.cromite"))
        assertTrue(ContentGuardPolicy.shouldVisualScan("com.vivaldi.browser"))
        // Protected / system apps stay skipped
        assertFalse(ContentGuardPolicy.shouldVisualScan("com.google.android.dialer"))
        assertFalse(ContentGuardPolicy.shouldVisualScan("com.android.settings"))

        // Generic footer words ("health", "education") must NOT disable the visual neural classifier
        assertFalse(ContentGuardPolicy.isStrictMedicalVisualContext("Terms · Privacy · Health · Education"))
        assertFalse(ContentGuardPolicy.isStrictMedicalVisualContext("Mental health and education links"))

        // Genuine clinical/crisis pages still stay exempt
        assertTrue(ContentGuardPolicy.isStrictMedicalVisualContext("Breastfeeding and mammogram dermatology guide"))
        assertTrue(ContentGuardPolicy.isStrictMedicalVisualContext("988 lifeline suicide prevention helpline"))
    }

    @Test
    fun openNsfwProbabilityThresholdsRespectSensitivityAndBounds() {
        val tile = NormalizedRect(0.05f, 0.08f, 0.95f, 0.56f)

        // HIGH threshold = 0.58
        assertFalse(VisualNudityDetector.evaluateNsfwScore(0.57f, VisualNuditySensitivity.HIGH, tile).detected)
        val highHit = VisualNudityDetector.evaluateNsfwScore(0.60f, VisualNuditySensitivity.HIGH, tile)
        assertTrue(highHit.detected)
        assertEquals(tile, highHit.bounds)

        // MEDIUM threshold = 0.72
        assertFalse(VisualNudityDetector.evaluateNsfwScore(0.68f, VisualNuditySensitivity.MEDIUM, tile).detected)
        assertTrue(VisualNudityDetector.evaluateNsfwScore(0.75f, VisualNuditySensitivity.MEDIUM, tile).detected)

        // LOW threshold = 0.84
        assertFalse(VisualNudityDetector.evaluateNsfwScore(0.80f, VisualNuditySensitivity.LOW, tile).detected)
        assertTrue(VisualNudityDetector.evaluateNsfwScore(0.86f, VisualNuditySensitivity.LOW, tile).detected)

        // NaN or negative probabilities never trigger
        assertFalse(VisualNudityDetector.evaluateNsfwScore(Float.NaN, VisualNuditySensitivity.HIGH, tile).detected)
        assertFalse(VisualNudityDetector.evaluateNsfwScore(-0.5f, VisualNuditySensitivity.HIGH, tile).detected)
    }
}

