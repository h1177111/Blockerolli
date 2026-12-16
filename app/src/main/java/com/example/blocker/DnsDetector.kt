package com.example.blocker

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build

data class DnsStatus(
    val isFamilyDnsActive: Boolean,
    val isPrivateDns: Boolean,
    val matchedValue: String?
)

object DnsDetector {
    fun detectUnderlyingFamilyDns(context: Context): DnsStatus {
        val cm = context.getSystemService(ConnectivityManager::class.java)
            ?: return DnsStatus(isFamilyDnsActive = false, isPrivateDns = false, matchedValue = null)

        return try {
            @Suppress("DEPRECATION")
            val networks = cm.allNetworks
            for (network in networks) {
                val caps = cm.getNetworkCapabilities(network) ?: continue
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
                if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue

                val lp = cm.getLinkProperties(network) ?: continue
                val privateHost = if (Build.VERSION.SDK_INT >= 28 && lp.isPrivateDnsActive) {
                    lp.privateDnsServerName
                } else {
                    null
                }
                val dnsIps = lp.dnsServers.mapNotNull { it.hostAddress }
                val matched = ProtectionPolicy.matchingCloudflareFamilyDns(dnsIps, privateHost)
                if (matched != null) {
                    return DnsStatus(
                        isFamilyDnsActive = true,
                        isPrivateDns = matched == ProtectionPolicy.CLOUDFLARE_FAMILY_PRIVATE_DNS_HOST,
                        matchedValue = matched
                    )
                }
            }
            DnsStatus(isFamilyDnsActive = false, isPrivateDns = false, matchedValue = null)
        } catch (_: SecurityException) {
            DnsStatus(isFamilyDnsActive = false, isPrivateDns = false, matchedValue = null)
        } catch (_: Exception) {
            DnsStatus(isFamilyDnsActive = false, isPrivateDns = false, matchedValue = null)
        }
    }
}
