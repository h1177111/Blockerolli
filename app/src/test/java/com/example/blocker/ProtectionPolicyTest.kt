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
}
