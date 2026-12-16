package com.example.blocker

import java.net.InetAddress

enum class AppMode(val strictness: Int) {
    ALLOW(0),
    DELAY(1),
    BLOCK(2)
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
}
