package com.example.blocker

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.InetAddress

enum class AppMode(val strictness: Int) {
    ALLOW(0),
    DELAY(1),
    BLOCK(2)
}

data class ManagedApp(
    val packageName: String,
    val label: String,
    val mode: AppMode,
    val installed: Boolean
)

enum class AppFamily {
    YOUTUBE,
    INSTAGRAM,
    REDDIT,
    TIKTOK,
    TWITTER,
    DISCORD,
    SNAPCHAT
}

object AppFamilyPolicy {
    private val youtubePackages: Set<String> = setOf(
        "com.google.android.youtube",
        "app.morphe.android.youtube",
        "app.revanced.android.youtube",
        "app.rvx.android.youtube",
        "app.revanced.android.apps.youtube.music",
        "app.morphe.android.apps.youtube.music",
        "com.vanced.android.youtube",
        "com.google.android.apps.youtube.kids",
        "com.google.android.apps.youtube.music"
    )

    private val instagramPackages: Set<String> = setOf(
        "com.instagram.android",
        "com.instagram.lite",
        "app.morphe.android.instagram",
        "app.revanced.android.instagram",
        "com.instander.android",
        "com.instaero.android",
        "com.myinsta.android",
        "com.instapro.android",
        "com.honista.android"
    )

    private val redditPackages: Set<String> = setOf(
        "com.reddit.frontpage",
        "app.morphe.android.reddit",
        "app.revanced.android.reddit",
        "app.rvx.android.reddit",
        "ml.docilealligator.infinityforreddit",
        "com.rubenmayayo.reddit",
        "reddit.news",
        "com.andrewshu.android.reddit",
        "com.laurencedawson.reddit_sync",
        "com.laurencedawson.reddit_sync.pro"
    )

    private val tiktokPackages: Set<String> = setOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically.go",
        "app.morphe.android.tiktok",
        "app.revanced.android.tiktok"
    )

    private val twitterPackages: Set<String> = setOf(
        "com.twitter.android",
        "com.twitter.android.lite",
        "app.morphe.android.twitter",
        "app.revanced.android.twitter",
        "app.morphe.android.x",
        "app.piko.android.twitter"
    )

    private val discordPackages: Set<String> = setOf(
        "com.discord",
        "com.aliucord",
        "app.morphe.android.discord",
        "app.revanced.android.discord"
    )

    private val snapchatPackages: Set<String> = setOf(
        "com.snapchat.android",
        "app.morphe.android.snapchat",
        "app.revanced.android.snapchat"
    )

    private val familyDomains: Map<AppFamily, Set<String>> = mapOf(
        AppFamily.YOUTUBE to setOf("youtube.com", "youtu.be", "googlevideo.com", "ytimg.com", "youtubei.googleapis.com"),
        AppFamily.INSTAGRAM to setOf("instagram.com", "cdninstagram.com", "ig.me"),
        AppFamily.REDDIT to setOf("reddit.com", "redd.it", "redditmedia.com", "redditstatic.com"),
        AppFamily.TIKTOK to setOf("tiktok.com", "tiktokv.com", "tiktokcdn.com", "musical.ly"),
        AppFamily.TWITTER to setOf("x.com", "twitter.com", "twimg.com", "t.co"),
        AppFamily.DISCORD to setOf("discord.com", "discordapp.com", "discord.gg", "discordapp.net"),
        AppFamily.SNAPCHAT to setOf("snapchat.com", "sc-cdn.net", "snap-dev.net")
    )

    fun familyOf(packageName: String): AppFamily? {
        val pkg = packageName.trim().lowercase()
        if (pkg.isEmpty() || ProtectionPolicy.isProtectedPackage(pkg)) return null
        if (pkg in youtubePackages) return AppFamily.YOUTUBE
        if (pkg in instagramPackages) return AppFamily.INSTAGRAM
        if (pkg in redditPackages) return AppFamily.REDDIT
        if (pkg in tiktokPackages) return AppFamily.TIKTOK
        if (pkg in twitterPackages) return AppFamily.TWITTER
        if (pkg in discordPackages) return AppFamily.DISCORD
        if (pkg in snapchatPackages) return AppFamily.SNAPCHAT

        // Support custom-renamed Morphe / ReVanced / RVX / clone packages using exact dotted segments
        val segments = pkg.split('.')
        val last = segments.lastOrNull().orEmpty()
        val secondLast = if (segments.size >= 2) segments[segments.size - 2] else ""
        return when {
            last == "youtube" || (secondLast == "youtube" && (last == "music" || last == "android")) -> AppFamily.YOUTUBE
            last == "instagram" || last == "instander" || last == "myinsta" || last == "instaero" || last == "honista" ||
                (secondLast == "instagram" && (last == "android" || last == "lite")) -> AppFamily.INSTAGRAM
            last == "reddit" || (secondLast == "reddit" && last == "frontpage") -> AppFamily.REDDIT
            last == "musically" || last == "trill" || last == "tiktok" -> AppFamily.TIKTOK
            last == "twitter" || (secondLast == "twitter" && (last == "android" || last == "lite")) -> AppFamily.TWITTER
            last == "discord" || last == "aliucord" -> AppFamily.DISCORD
            last == "snapchat" || (secondLast == "snapchat" && last == "android") -> AppFamily.SNAPCHAT
            else -> null
        }
    }

    fun domainsFor(family: AppFamily): Set<String> = familyDomains[family] ?: emptySet()

    fun domainsForPackage(packageName: String): Set<String> {
        val family = familyOf(packageName) ?: return emptySet()
        return domainsFor(family)
    }
}

enum class AppListFilter {
    ALL,
    RESTRICTED,
    BLOCKED,
    DELAYED,
    VPNS
}

object AppListFilterPolicy {
    fun filterApps(
        apps: List<ManagedApp>,
        query: String,
        filter: AppListFilter
    ): List<ManagedApp> {
        val q = query.trim().lowercase()
        return apps.filter { app ->
            val matchesFilter = when (filter) {
                AppListFilter.ALL -> true
                AppListFilter.RESTRICTED -> app.mode == AppMode.BLOCK || app.mode == AppMode.DELAY
                AppListFilter.BLOCKED -> app.mode == AppMode.BLOCK
                AppListFilter.DELAYED -> app.mode == AppMode.DELAY
                AppListFilter.VPNS -> BypassGuardPolicy.isKnownVpnPackage(app.packageName)
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true
            app.label.lowercase().contains(q) || app.packageName.lowercase().contains(q)
        }
    }
}

enum class SlowUnlockDuration(val hours: Int) {
    OFF(0),
    HOURS_24(24),
    HOURS_48(48);

    companion object {
        fun fromHours(hours: Int): SlowUnlockDuration = when (hours) {
            24 -> HOURS_24
            48 -> HOURS_48
            else -> OFF
        }
    }
}

enum class SlowUnlockStatus {
    DISABLED,
    LOCKED,
    WAITING,
    READY,
    EXPIRED
}

data class SlowUnlockState(
    val duration: SlowUnlockDuration,
    val status: SlowUnlockStatus,
    val remainingWaitMillis: Long,
    val remainingWindowMillis: Long
)

enum class SlowUnlockScope {
    CORE_PROTECTION,
    APP_RULES,
    WEB_FILTERS,
    SCREEN_SHIELD,
    BEDTIME,
    TAMPER_GUARDS
}

object SlowUnlockPolicy {
    const val UNLOCK_WINDOW_MILLIS: Long = 2L * 3600_000L

    // Sensible defaults: lock core protection, web filters, and tamper guards behind 24h/48h,
    // while letting users opt-in or opt-out of any scope in Settings.
    val defaultScopes: Set<SlowUnlockScope> = setOf(
        SlowUnlockScope.CORE_PROTECTION,
        SlowUnlockScope.WEB_FILTERS,
        SlowUnlockScope.TAMPER_GUARDS
    )

    fun isScopeGated(
        duration: SlowUnlockDuration,
        enabledScopes: Set<SlowUnlockScope>,
        scope: SlowUnlockScope?
    ): Boolean {
        if (duration == SlowUnlockDuration.OFF) return false
        if (scope == null) return true
        return scope in enabledScopes
    }

    fun isScopeWeakening(wasEnabled: Boolean, willBeEnabled: Boolean): Boolean =
        wasEnabled && !willBeEnabled

    fun cooldownMillis(duration: SlowUnlockDuration): Long =
        duration.hours.toLong() * 3600_000L

    fun isWeakeningDuration(current: SlowUnlockDuration, next: SlowUnlockDuration): Boolean =
        next.hours < current.hours

    fun evaluate(
        duration: SlowUnlockDuration,
        requestedAtMillis: Long,
        nowMillis: Long
    ): SlowUnlockState {
        if (duration == SlowUnlockDuration.OFF) {
            return SlowUnlockState(duration, SlowUnlockStatus.DISABLED, 0L, 0L)
        }
        if (requestedAtMillis <= 0L) {
            return SlowUnlockState(duration, SlowUnlockStatus.LOCKED, 0L, 0L)
        }
        val cooldown = cooldownMillis(duration)
        val readyAt = requestedAtMillis + cooldown
        if (nowMillis < readyAt) {
            val remaining = (readyAt - nowMillis).coerceIn(1L, cooldown)
            return SlowUnlockState(duration, SlowUnlockStatus.WAITING, remaining, 0L)
        }
        val expiresAt = readyAt + UNLOCK_WINDOW_MILLIS
        if (nowMillis < expiresAt) {
            return SlowUnlockState(duration, SlowUnlockStatus.READY, 0L, expiresAt - nowMillis)
        }
        return SlowUnlockState(duration, SlowUnlockStatus.EXPIRED, 0L, 0L)
    }

    fun formatDurationExact(millis: Long): String {
        val totalSeconds = ((millis.coerceAtLeast(0L) + 999L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L -> "${hours}h ${minutes}m ${seconds}s"
            minutes > 0L -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }
}

object TempBlockPolicy {
    const val MIN_MINUTES: Int = 1
    const val MAX_MINUTES: Int = 1440
    val quickPresetMinutes: List<Int> = listOf(15, 30, 60, 120)

    fun clampMinutes(minutes: Int): Int = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES)

    fun parseMinutesInput(raw: String): Int? {
        val parsed = raw.trim().toIntOrNull() ?: return null
        if (parsed < MIN_MINUTES) return null
        return clampMinutes(parsed)
    }

    fun computeExpiryMillis(nowMillis: Long, minutes: Int): Long =
        nowMillis + clampMinutes(minutes).toLong() * 60_000L

    fun remainingMillis(expiryMillis: Long, nowMillis: Long): Long =
        (expiryMillis - nowMillis).coerceAtLeast(0L)

    fun isActive(expiryMillis: Long, nowMillis: Long): Boolean =
        expiryMillis > nowMillis

    fun formatShortRemaining(remainingMillis: Long): String {
        if (remainingMillis <= 0L) return "0m"
        if (remainingMillis < 60_000L) {
            val secs = (remainingMillis + 999L) / 1000L
            return "${secs}s"
        }
        val totalMins = (remainingMillis + 59_999L) / 60_000L
        val hours = totalMins / 60L
        val mins = totalMins % 60L
        return when {
            hours > 0L && mins > 0L -> "${hours}h ${mins}m"
            hours > 0L -> "${hours}h"
            else -> "${mins}m"
        }
    }
}

class HostBlockIndex(private val hosts: HashSet<String>) {
    val size: Int get() = hosts.size

    fun containsHostOrParent(rawHost: String): Boolean {
        if (hosts.isEmpty()) return false
        val h = ProtectionPolicy.normalizeHost(rawHost)
        if (h.isEmpty() || ProtectionPolicy.isProtectedDomain(h)) return false
        if (h in hosts) return true
        var dot = h.indexOf('.')
        while (dot >= 0 && dot + 1 < h.length) {
            val parent = h.substring(dot + 1)
            if ('.' in parent && parent in hosts) return true
            dot = h.indexOf('.', dot + 1)
        }
        return false
    }

    companion object {
        val EMPTY = HostBlockIndex(HashSet(0))
        private val WHITESPACE_REGEX = Regex("\\s+")

        fun fromStream(input: InputStream, initialCapacity: Int = 85_000): HostBlockIndex {
            val set = HashSet<String>(initialCapacity)
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
                    val token = trimmed.substringBefore('#').trim()
                    if (token.isEmpty()) continue
                    val candidate = if (token.any { it.isWhitespace() }) {
                        val parts = token.split(WHITESPACE_REGEX)
                        if (parts.size >= 2 && (parts[0] == "0.0.0.0" || parts[0] == "127.0.0.1" || parts[0] == "::" || parts[0] == "::1")) {
                            parts[1]
                        } else {
                            continue
                        }
                    } else {
                        token
                    }
                    val normalized = ProtectionPolicy.normalizeHost(candidate)
                    if (normalized.isEmpty() || '.' !in normalized) continue
                    if (normalized == "localhost.localdomain" || ProtectionPolicy.isProtectedDomain(normalized)) continue
                    set.add(normalized)
                }
            }
            return HostBlockIndex(set)
        }
    }
}

object BypassGuardPolicy {
    // Exact third-party VPN, proxy, and anonymizer browser package names.
    val knownVpnPackages: Set<String> = setOf(
        "com.cloudflare.onedotonedotonedotone",
        "org.torproject.torbrowser",
        "org.torproject.android",
        "com.protonvpn.android",
        "ch.protonvpn.android",
        "com.nordvpn.android",
        "com.expressvpn.vpn",
        "com.surfshark.vpnclient.android",
        "com.mullvad.mullvadvpn",
        "net.mullvad.mullvadvpn",
        "de.blinkt.openvpn",
        "net.openvpn.openvpn",
        "com.wireguard.android",
        "org.strongswan.android",
        "com.psiphon3",
        "com.psiphon3.subscription",
        "com.windscribe.vpn",
        "com.privateinternetaccess.android",
        "com.tunnelbear.android",
        "com.adguard.android.vpn",
        "com.evozi.injector",
        "com.v2ray.ang",
        "com.github.shadowsocks"
    )

    // Known web proxy portals matched cleanly by exact domain or subdomain suffix.
    val knownProxyDomains: Set<String> = setOf(
        "croxyproxy.com",
        "croxyproxy.rocks",
        "croxy.network",
        "croxy.org",
        "blockaway.net",
        "blockaway.org",
        "proxysite.com",
        "proxysite.cloud",
        "hide.me",
        "hidester.com",
        "hidemyass.com",
        "kproxy.com",
        "filterbypass.me",
        "whoer.net",
        "proxify.com",
        "4everproxy.com",
        "vpnbook.com",
        "megaproxy.com",
        "zend2.com",
        "webproxy.to",
        "proxyium.com",
        "plainproxies.com",
        "proxyorb.com",
        "anonymouse.org",
        "genmirror.com",
        "turbohide.com",
        "youtubeunblocked.live",
        "rammerhead.org"
    )

    fun isKnownVpnPackage(packageName: String): Boolean {
        val pkg = packageName.trim().lowercase()
        if (pkg.isEmpty() || ProtectionPolicy.isProtectedPackage(pkg)) return false
        return pkg in knownVpnPackages
    }

    fun effectiveAppMode(
        baseMode: AppMode,
        isProtected: Boolean,
        isKnownVpn: Boolean,
        guardVpnApps: Boolean,
        isBedtimeActive: Boolean,
        isTempBlocked: Boolean = false,
        isFocusTempBlockActive: Boolean = false
    ): AppMode {
        if (isProtected) return AppMode.ALLOW
        if (isTempBlocked) return AppMode.BLOCK
        var resolved = baseMode
        if (guardVpnApps && isKnownVpn && resolved.strictness < AppMode.DELAY.strictness) {
            resolved = AppMode.DELAY
        }
        if ((isBedtimeActive || isFocusTempBlockActive) && resolved == AppMode.DELAY) {
            resolved = AppMode.BLOCK
        }
        return resolved
    }
}

object BedtimePolicy {
    fun isWithinBedtime(
        enabled: Boolean,
        startMinuteOfDay: Int,
        endMinuteOfDay: Int,
        currentMinuteOfDay: Int
    ): Boolean {
        if (!enabled) return false
        val start = normalizeMinute(startMinuteOfDay)
        val end = normalizeMinute(endMinuteOfDay)
        val cur = normalizeMinute(currentMinuteOfDay)
        if (start == end) return false
        return if (start < end) {
            cur in start until end
        } else {
            cur >= start || cur < end
        }
    }

    fun durationMinutes(startMinuteOfDay: Int, endMinuteOfDay: Int): Int {
        val start = normalizeMinute(startMinuteOfDay)
        val end = normalizeMinute(endMinuteOfDay)
        return (end - start + 1440) % 1440
    }

    fun isWeakeningChange(
        wasEnabled: Boolean,
        willBeEnabled: Boolean,
        oldStartMinute: Int,
        oldEndMinute: Int,
        newStartMinute: Int,
        newEndMinute: Int
    ): Boolean {
        if (!wasEnabled) return false
        if (!willBeEnabled) return true
        return durationMinutes(newStartMinute, newEndMinute) < durationMinutes(oldStartMinute, oldEndMinute)
    }

    fun formatMinutesOfDay(minuteOfDay: Int): String {
        val m = normalizeMinute(minuteOfDay)
        val hours = m / 60
        val mins = m % 60
        return "${hours.toString().padStart(2, '0')}:${mins.toString().padStart(2, '0')}"
    }

    private fun normalizeMinute(raw: Int): Int {
        val mod = raw % 1440
        return if (mod < 0) mod + 1440 else mod
    }
}

enum class SettingsGuardAction {
    ALLOW,
    BLOCK_SETTINGS_TAMPER
}

object SettingsGuardPolicy {
    val settingsAndInstallerPackages: Set<String> = setOf(
        "com.android.settings",
        "com.miui.securitycenter",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.oplus.appdetail",
        "com.coloros.appdetail"
    )

    private val blockerIdentifiers: List<String> = listOf(
        "blockerolli",
        "io.github.h1177111.blockerolli"
    )

    private val hardTamperTriggers: List<String> = listOf(
        "force stop",
        "deactivate this device admin",
        "deactivate",
        "remove active admin",
        "clear storage",
        "clear data",
        "use blockerolli screen shield",
        "turn off blockerolli",
        "disconnect",
        "forget vpn",
        "delete vpn",
        // Arabic
        "فرض الإيقاف",
        "إيقاف إجباري",
        "إلغاء التفعيل",
        "تعطيل",
        "مسح البيانات",
        "مسح مساحة التخزين",
        "قطع الاتصال",
        // Spanish
        "forzar detención",
        "desactivar",
        "borrar datos",
        "desconectar",
        // Russian
        "остановить",
        "отключить",
        "очистить данные",
        // Indonesian & Malay
        "paksa berhenti",
        "nonaktifkan",
        "hapus data",
        "padam data",
        // Urdu
        "جبراً روکیں",
        "غیر فعال کریں",
        "ڈیٹا صاف کریں"
    )

    private val uninstallTriggers: List<String> = listOf(
        "uninstall",
        "إلغاء التثبيت",
        "desinstalar",
        "удалить",
        "copot pemasangan",
        "nyahpasang",
        "ان انسٹال"
    )

    private val activationAllowPhrases: List<String> = listOf(
        "activate this device admin",
        "activate device admin",
        "activate admin",
        "add device admin",
        // Arabic
        "تفعيل تطبيق مشرف",
        "تفعيل مشرف الجهاز",
        // Spanish
        "activar esta aplicación de administración",
        "activar administrador",
        // Russian
        "включить администратора",
        // Indonesian & Malay
        "aktifkan aplikasi admin",
        "aktifkan admin",
        // Urdu
        "ڈیوائس ایڈمن ایپ کو فعال",
        "ایڈمن کو فعال"
    )

    private val selfLabelNoise: List<String> = listOf(
        "uninstall guard",
        "حارس إزالة التثبيت",
        "ان انسٹال گارڈ"
    )

    private fun matchesWholeWordOrPhrase(text: String, phrase: String): Boolean {
        var index = text.indexOf(phrase)
        while (index >= 0) {
            val beforeOk = index == 0 || !text[index - 1].isLetterOrDigit()
            val afterIdx = index + phrase.length
            val afterOk = afterIdx >= text.length || !text[afterIdx].isLetterOrDigit()
            if (beforeOk && afterOk) return true
            index = text.indexOf(phrase, index + 1)
        }
        return false
    }

    fun evaluateSettingsWindow(
        packageName: String,
        windowTexts: Collection<String>,
        guardEnabled: Boolean,
        isSlowUnlockReady: Boolean,
        isMaintenancePauseActive: Boolean,
        isDeviceAdminActivationPending: Boolean = false
    ): SettingsGuardAction {
        if (!guardEnabled || isSlowUnlockReady || isMaintenancePauseActive) {
            return SettingsGuardAction.ALLOW
        }
        val pkg = packageName.trim().lowercase()
        if (pkg !in settingsAndInstallerPackages) return SettingsGuardAction.ALLOW

        val rawJoined = windowTexts.joinToString(" \n ").lowercase()
        if (rawJoined.isEmpty()) return SettingsGuardAction.ALLOW
        if (blockerIdentifiers.none { rawJoined.contains(it) }) {
            return SettingsGuardAction.ALLOW
        }

        // Strip our own feature label before checking tamper triggers so self-labels never bounce.
        var joined = rawJoined
        for (noise in selfLabelNoise) {
            joined = joined.replace(noise, " ")
        }

        // Hard tampering actions (Force Stop, Deactivate Admin, Clear Data, Disconnect VPN, etc.)
        // are always blocked — even during a pending Device Admin activation window.
        if (hardTamperTriggers.any { joined.contains(it) }) {
            return SettingsGuardAction.BLOCK_SETTINGS_TAMPER
        }

        // Allow Android's own "Activate this device admin app" screen (including OEM prompts that
        // also show a secondary "Uninstall app" link alongside "Activate") while activating.
        val isActivationScreen = isDeviceAdminActivationPending ||
            activationAllowPhrases.any { joined.contains(it) }
        if (isActivationScreen) {
            return SettingsGuardAction.ALLOW
        }

        return if (uninstallTriggers.any { matchesWholeWordOrPhrase(joined, it) }) {
            SettingsGuardAction.BLOCK_SETTINGS_TAMPER
        } else {
            SettingsGuardAction.ALLOW
        }
    }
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

    fun requires50CharChallengeForModeChange(from: AppMode, to: AppMode): Boolean =
        from == AppMode.BLOCK && isLoosening(from, to)

    fun isTightening(from: AppMode, to: AppMode): Boolean = to.strictness > from.strictness

    fun isToggleLoosening(currentlyEnabled: Boolean, nextEnabled: Boolean): Boolean =
        currentlyEnabled && !nextEnabled

    fun isProtectedPackage(
        packageName: String,
        ownPackageName: String = "io.github.h1177111.blockerolli",
        extraProtectedPackages: Collection<String> = emptySet()
    ): Boolean {
        val pkg = packageName.trim().lowercase()
        if (pkg.isEmpty()) return false
        val own = ownPackageName.trim().lowercase()
        if (pkg == own || pkg in protectedPackages) return true
        return extraProtectedPackages.any { it.trim().lowercase() == pkg }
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
        allowedDomains: Set<String>,
        extraIndex: HostBlockIndex? = null
    ): Boolean {
        val h = normalizeHost(host)
        if (h.isEmpty()) return false
        if (isProtectedDomain(h)) return false
        if (allowedDomains.any { matchesDomainOrSuffix(h, it) }) return false
        if (blockedDomains.any { matchesDomainOrSuffix(h, it) }) return true
        return extraIndex?.containsHostOrParent(h) == true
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

    fun buildDnsServFailReply(query: ByteArray): ByteArray {
        val r = query.copyOf()
        if (r.size >= 8) {
            r[2] = 0x81.toByte()
            r[3] = 0x82.toByte() // SERVFAIL (RCODE = 2)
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

    data class Ipv6UdpDnsPacket(
        val udpOffset: Int,
        val query: ByteArray
    )

    fun parseIpv6UdpDnsPacket(packet: ByteArray): Ipv6UdpDnsPacket? {
        if (packet.size < 48 || ((packet[0].toInt() ushr 4) and 0x0F) != 6) return null
        var nextHeader = packet[6].toInt() and 0xFF
        var offset = 40
        var hops = 0
        while (nextHeader != 17 && hops < 4) {
            when (nextHeader) {
                0, 43, 60 -> {
                    if (offset + 8 > packet.size) return null
                    nextHeader = packet[offset].toInt() and 0xFF
                    val extLen = ((packet[offset + 1].toInt() and 0xFF) + 1) * 8
                    offset += extLen
                    hops++
                }
                else -> return null
            }
        }
        if (nextHeader != 17 || offset + 12 > packet.size) return null
        val dstPort = ((packet[offset + 2].toInt() and 0xFF) shl 8) or (packet[offset + 3].toInt() and 0xFF)
        if (dstPort != 53) return null
        val query = packet.copyOfRange(offset + 8, packet.size)
        return Ipv6UdpDnsPacket(udpOffset = offset, query = query)
    }

    fun buildIpv6UdpReply(reqPacket: ByteArray, udpOffset: Int, dnsPayload: ByteArray): ByteArray? {
        if (reqPacket.size < udpOffset + 8 || udpOffset < 40) return null
        val udpLen = 8 + dnsPayload.size
        val reply = ByteArray(40 + udpLen)
        reply[0] = 0x60.toByte()
        reply[4] = (udpLen shr 8).toByte()
        reply[5] = udpLen.toByte()
        reply[6] = 17 // UDP
        reply[7] = 64 // Hop limit
        reqPacket.copyInto(reply, 8, 24, 40)  // swap dst -> src IPv6
        reqPacket.copyInto(reply, 24, 8, 24)  // swap src -> dst IPv6
        reqPacket.copyInto(reply, 40, udpOffset + 2, udpOffset + 4) // swap dst -> src port
        reqPacket.copyInto(reply, 42, udpOffset, udpOffset + 2)     // swap src -> dst port
        reply[44] = (udpLen shr 8).toByte()
        reply[45] = udpLen.toByte()
        dnsPayload.copyInto(reply, 48)
        val csum = computeIpv6UdpChecksum(reply, udpOffset = 40)
        reply[46] = (csum shr 8).toByte()
        reply[47] = csum.toByte()
        return reply
    }

    fun computeIpv6UdpChecksum(packet: ByteArray, udpOffset: Int = 40): Int {
        if (packet.size < udpOffset + 8 || udpOffset < 40) return 0
        val udpLen = packet.size - udpOffset
        var sum = 0
        for (i in 8 until 40 step 2) {
            sum += ((packet[i].toInt() and 0xFF) shl 8) or (packet[i + 1].toInt() and 0xFF)
        }
        sum += (udpLen ushr 16) and 0xFFFF
        sum += udpLen and 0xFFFF
        sum += 17
        var i = udpOffset
        while (i + 1 < packet.size) {
            val word = if (i == udpOffset + 6) {
                0
            } else {
                ((packet[i].toInt() and 0xFF) shl 8) or (packet[i + 1].toInt() and 0xFF)
            }
            sum += word
            i += 2
        }
        if (i < packet.size) {
            sum += (packet[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        val inverted = sum.inv() and 0xFFFF
        return if (inverted == 0) 0xFFFF else inverted
    }
}
