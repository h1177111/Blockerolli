package com.example.blocker

import java.net.InetAddress

enum class AppMode(val strictness: Int) {
    ALLOW(0),
    DELAY(1),
    BLOCK(2)
}

data class Passage(
    val text: String,
    val source: String,
    val language: String = "en",
    val topic: String = "bible",
    val translation: String = "",
    val translationLanguage: String = "en"
) {
    fun format(): String = if (translation.isNotEmpty()) {
        "$text\n\n$translation\n\n$source"
    } else {
        "$text\n\n$source"
    }
}

object ProtectionPolicy {
    // Exact protected package names: dialer, telecom, emergency, contacts, messaging, and health.
    val protectedPackages: Set<String> = setOf(
        // Calls / Dialer / Telecom / Emergency
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.samsung.android.incallui",
        "com.android.incallui",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.emergency",
        "com.google.android.apps.safetyhub",
        "com.oneplus.dialer",
        "com.oplus.dialer",
        "com.asus.dialer",
        "com.sonyericsson.android.socialphonebook",
        // Contacts
        "com.android.contacts",
        "com.google.android.contacts",
        "com.samsung.android.app.contacts",
        "com.oneplus.contacts",
        "com.oplus.contacts",
        "com.miui.contacts",
        // SMS / MMS
        "com.android.mms",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.oneplus.mms",
        // Health & Medical
        "com.google.android.apps.healthdata",
        "com.google.android.apps.fitness",
        "com.sec.android.app.shealth",
        "com.fitbit.FitbitMobile",
        "com.garmin.android.apps.connectmobile",
        "com.withings.wiscale2",
        "com.whoop.android",
        "com.ouraring.oura",
        "com.mi.health",
        "com.heytap.health"
    )

    // Exact domains (matched cleanly by exact host or subdomain suffix) for health and crisis support.
    val protectedDomains: Set<String> = setOf(
        "nhs.uk",
        "who.int",
        "cdc.gov",
        "nih.gov",
        "health.gov",
        "healthcare.gov",
        "medlineplus.gov",
        "mayoclinic.org",
        "webmd.com",
        "clevelandclinic.org",
        "hopkinsmedicine.org",
        "988lifeline.org",
        "crisistextline.org",
        "samaritans.org",
        "befrienders.org",
        "suicidepreventionlifeline.org",
        "findahelpline.com",
        "thetrevorproject.org",
        "plannedparenthood.org",
        "redcross.org",
        "poison.org",
        "samhsa.gov",
        "nami.org",
        "mentalhealth.gov",
        "mentalhealthamerica.net"
    )

    private val cloudflareFamilyIps: Set<String> by lazy {
        listOf(
            "1.1.1.3",
            "1.0.0.3",
            "2606:4700:4700::1113",
            "2606:4700:4700::1003"
        ).mapNotNull { normalizeIp(it) }.toSet()
    }

    const val CLOUDFLARE_FAMILY_PRIVATE_DNS_HOST = "family.cloudflare-dns.com"

    fun isLoosening(from: AppMode, to: AppMode): Boolean = to.strictness < from.strictness

    fun isTightening(from: AppMode, to: AppMode): Boolean = to.strictness > from.strictness

    fun isProtectedPackage(packageName: String, ownPackageName: String = "com.example.blocker"): Boolean {
        val pkg = packageName.trim().lowercase()
        if (pkg.isEmpty()) return false
        val own = ownPackageName.trim().lowercase()
        return pkg == own || pkg in protectedPackages
    }

    fun normalizeHost(raw: String): String {
        val cleaned = raw.trim().lowercase().trimEnd('.')
        if (cleaned.isEmpty() || cleaned.any { it.isWhitespace() }) return ""
        return cleaned
    }

    fun matchesDomainOrSuffix(host: String, domain: String): Boolean {
        val h = normalizeHost(host)
        val d = normalizeHost(domain)
        if (h.isEmpty() || d.isEmpty()) return false
        return h == d || h.endsWith(".$d")
    }

    fun isProtectedDomain(host: String): Boolean {
        val h = normalizeHost(host)
        if (h.isEmpty()) return false
        return protectedDomains.any { matchesDomainOrSuffix(h, it) }
    }

    fun isDomainBlocked(
        host: String,
        blockedDomains: Set<String>,
        allowedDomains: Set<String>
    ): Boolean {
        val h = normalizeHost(host)
        if (h.isEmpty()) return false
        if (isProtectedDomain(h)) return false
        if (allowedDomains.any { matchesDomainOrSuffix(h, it) }) return false
        return blockedDomains.any { matchesDomainOrSuffix(h, it) }
    }

    fun normalizeIp(raw: String): String? {
        val stripped = raw.trim().substringBefore('%')
        if (stripped.isEmpty()) return null
        return try {
            InetAddress.getByName(stripped).hostAddress?.lowercase()
        } catch (_: Exception) {
            null
        }
    }

    fun matchingCloudflareFamilyDns(
        dnsIps: Collection<String>,
        privateDnsHost: String?
    ): String? {
        val host = normalizeHost(privateDnsHost.orEmpty())
        if (host == CLOUDFLARE_FAMILY_PRIVATE_DNS_HOST) {
            return CLOUDFLARE_FAMILY_PRIVATE_DNS_HOST
        }
        for (rawIp in dnsIps) {
            val normalized = normalizeIp(rawIp) ?: continue
            if (normalized in cloudflareFamilyIps) {
                return rawIp.trim().substringBefore('%')
            }
        }
        return null
    }

    fun isCloudflareFamilyDns(
        dnsIps: Collection<String>,
        privateDnsHost: String?
    ): Boolean = matchingCloudflareFamilyDns(dnsIps, privateDnsHost) != null

    fun resolveQuranDisplay(
        arabicText: String,
        translations: Map<String, String>,
        source: String,
        selectedLanguages: Set<String>,
        quranArabicDefault: Boolean
    ): Passage {
        val cleanArabic = arabicText.trim()
        val chosenTranslationLang = when {
            "en" in selectedLanguages && translations.containsKey("en") -> "en"
            else -> selectedLanguages.firstOrNull { it != "ar" && translations.containsKey(it) }
                ?: if (translations.containsKey("en")) "en" else translations.keys.firstOrNull().orEmpty()
        }
        val translationText = translations[chosenTranslationLang].orEmpty().trim()

        if (quranArabicDefault && cleanArabic.isNotEmpty()) {
            return Passage(
                text = cleanArabic,
                source = source,
                language = "ar",
                topic = "quran",
                translation = translationText,
                translationLanguage = chosenTranslationLang.ifEmpty { "en" }
            )
        }

        val directLang = selectedLanguages.firstOrNull { it == "ar" || translations.containsKey(it) } ?: "en"
        if (directLang == "ar" && cleanArabic.isNotEmpty()) {
            return Passage(
                text = cleanArabic,
                source = source,
                language = "ar",
                topic = "quran"
            )
        }
        val directText = translations[directLang]?.trim().takeUnless { it.isNullOrEmpty() }
            ?: translationText.ifEmpty { cleanArabic }
        val resolvedLang = if (translations.containsKey(directLang)) directLang else chosenTranslationLang.ifEmpty { "ar" }
        return Passage(
            text = directText,
            source = source,
            language = resolvedLang,
            topic = "quran"
        )
    }

    private val googleSafeSearchHosts: Set<String> = setOf(
        "google.com", "www.google.com",
        "google.co.uk", "www.google.co.uk",
        "google.ca", "www.google.ca",
        "google.com.au", "www.google.com.au",
        "google.de", "www.google.de",
        "google.fr", "www.google.fr",
        "google.es", "www.google.es",
        "google.ru", "www.google.ru",
        "google.co.id", "www.google.co.id",
        "google.com.my", "www.google.com.my",
        "google.com.ph", "www.google.com.ph",
        "google.com.pk", "www.google.com.pk",
        "google.com.sa", "www.google.com.sa",
        "google.ae", "www.google.ae"
    )

    private val bingSafeSearchHosts: Set<String> = setOf("bing.com", "www.bing.com")
    private val duckDuckGoSafeSearchHosts: Set<String> = setOf(
        "duckduckgo.com", "www.duckduckgo.com", "safe.duckduckgo.com"
    )

    fun safeSearchTarget(host: String): String? {
        val h = normalizeHost(host)
        if (h.isEmpty()) return null
        return when {
            h in googleSafeSearchHosts -> "forcesafesearch.google.com"
            h in bingSafeSearchHosts -> "strict.bing.com"
            h in duckDuckGoSafeSearchHosts -> "safe.duckduckgo.com"
            else -> null
        }
    }

    fun extractDnsQuestionType(dns: ByteArray): Int {
        if (dns.size < 17) return -1
        var i = 12
        while (i < dns.size) {
            val len = dns[i].toInt() and 0xFF
            if (len == 0) {
                i++
                break
            }
            if ((len and 0xC0) == 0xC0) {
                i += 2
                break
            }
            i += 1 + len
        }
        if (i + 4 > dns.size) return -1
        return ((dns[i].toInt() and 0xFF) shl 8) or (dns[i + 1].toInt() and 0xFF)
    }

    fun buildDnsEmptyNoErrorReply(query: ByteArray): ByteArray {
        val r = query.copyOf()
        if (r.size >= 8) {
            r[2] = 0x81.toByte()
            r[3] = 0x80.toByte() // NOERROR
            r[6] = 0
            r[7] = 0 // 0 answers
        }
        return r
    }

    fun buildDnsIpv4Reply(query: ByteArray, ipv4: ByteArray): ByteArray? {
        if (query.size < 17 || ipv4.size != 4) return null
        var i = 12
        while (i < query.size) {
            val len = query[i].toInt() and 0xFF
            if (len == 0) {
                i++
                break
            }
            if ((len and 0xC0) == 0xC0) {
                i += 2
                break
            }
            i += 1 + len
        }
        if (i + 4 > query.size) return null
        val questionEnd = i + 4
        val questionSection = query.copyOfRange(0, questionEnd)
        val reply = ByteArray(questionEnd + 16)
        questionSection.copyInto(reply, 0)
        reply[2] = 0x81.toByte()
        reply[3] = 0x80.toByte()
        reply[4] = 0
        reply[5] = 1 // QDCOUNT = 1
        reply[6] = 0
        reply[7] = 1 // ANCOUNT = 1
        reply[8] = 0
        reply[9] = 0
        reply[10] = 0
        reply[11] = 0
        // Answer RR pointing to QNAME at offset 12 (0xC00C)
        var out = questionEnd
        reply[out++] = 0xC0.toByte()
        reply[out++] = 0x0C.toByte()
        reply[out++] = 0
        reply[out++] = 1 // TYPE A
        reply[out++] = 0
        reply[out++] = 1 // CLASS IN
        reply[out++] = 0
        reply[out++] = 0
        reply[out++] = 1
        reply[out++] = 0x2C.toByte() // TTL = 300s
        reply[out++] = 0
        reply[out++] = 4 // RDLENGTH = 4
        ipv4.copyInto(reply, out)
        return reply
    }
}
