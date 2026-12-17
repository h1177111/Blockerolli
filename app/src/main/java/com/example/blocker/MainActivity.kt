package com.example.blocker

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private lateinit var p: M3Palette
    private lateinit var statusBadge: TextView
    private lateinit var passage: TextView
    private lateinit var passageTranslation: TextView
    private lateinit var passageSource: TextView
    private lateinit var protectionButton: Button
    private lateinit var batteryWarning: LinearLayout
    private lateinit var overlayWarning: LinearLayout
    private lateinit var usageWarning: LinearLayout
    private lateinit var appGuardWarning: LinearLayout
    private lateinit var allowlistContainer: LinearLayout
    private lateinit var allowInput: EditText
    private lateinit var appRulesContainer: LinearLayout
    private var lastRenderedActive: Boolean? = null

    private val ticker = Handler(Looper.getMainLooper())
    private val tickRunnable = object : Runnable {
        override fun run() {
            renderAllowlist()
            renderProtectionState()
            ticker.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!SetupPrefs.isSetupComplete(this)) {
            startActivity(Intent(this, SetupActivity::class.java))
            finish()
            return
        }

        p = UiStyle.palette(this)
        UiStyle.applyWindowChrome(this, p)

        val dp8 = UiStyle.dp(this, 8f)
        val dp12 = UiStyle.dp(this, 12f)
        val dp16 = UiStyle.dp(this, 16f)
        val dp20 = UiStyle.dp(this, 20f)

        // Header
        val titleView = TextView(this).apply {
            text = "Blocker"
            textSize = 28f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        statusBadge = UiStyle.statusBadge(this, "Protection off", p.surfaceContainerHigh, p.onSurfaceVariant)
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(titleView)
            addView(statusBadge)
        }

        // Passage Card
        passage = TextView(this).apply {
            textSize = 21f
            setTextColor(p.onSurface)
            typeface = Typeface.SERIF
            setLineSpacing(0f, 1.35f)
            setPadding(0, 0, 0, dp12)
        }
        passageTranslation = TextView(this).apply {
            textSize = 14f
            setTextColor(UiStyle.blend(p.onSurfaceVariant, p.surface, 0.35f))
            setLineSpacing(0f, 1.3f)
            setPadding(0, 0, 0, dp12)
            visibility = View.GONE
        }
        passageSource = TextView(this).apply {
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val passageCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 28f, paddingDp = 22f, strokeColor = p.outline).apply {
            addView(passage)
            addView(passageTranslation)
            addView(passageSource)
        }

        // Primary Protection Toggle
        protectionButton = UiStyle.button(this, "Turn protection on", p.primary, p.onPrimary).apply {
            setOnClickListener {
                if (BlockVpnService.isRunning) confirmStop() else start()
            }
        }

        // Warnings
        val batteryText = TextView(this).apply {
            text = "Battery optimisation is on. Android may pause background protection."
            textSize = 14f
            setTextColor(p.onTertiaryContainer)
            setPadding(0, 0, 0, dp12)
        }
        val batteryButton = UiStyle.button(
            this,
            "Allow unrestricted battery",
            p.surface,
            p.onSurface,
            radiusDp = 20f,
            heightDp = 44f
        ).apply {
            setOnClickListener { openBatterySettings() }
        }
        batteryWarning = UiStyle.card(this, p.tertiaryContainer, radiusDp = 24f, paddingDp = 18f).apply {
            visibility = View.GONE
            addView(batteryText)
            addView(batteryButton)
        }

        val overlayText = TextView(this).apply {
            text = "Allow 'Display over other apps' so blocked sites redirect straight to Blocker."
            textSize = 14f
            setTextColor(p.onTertiaryContainer)
            setPadding(0, 0, 0, dp12)
        }
        val overlayButton = UiStyle.button(
            this,
            "Allow instant redirect",
            p.surface,
            p.onSurface,
            radiusDp = 20f,
            heightDp = 44f
        ).apply {
            setOnClickListener { openOverlaySettings() }
        }
        overlayWarning = UiStyle.card(this, p.tertiaryContainer, radiusDp = 24f, paddingDp = 18f).apply {
            visibility = View.GONE
            addView(overlayText)
            addView(overlayButton)
        }

        val usageText = TextView(this).apply {
            text = "Usage access is required to enforce Delay or Block when opening apps."
            textSize = 14f
            setTextColor(p.onTertiaryContainer)
            setPadding(0, 0, 0, dp12)
        }
        val usageButton = UiStyle.button(
            this,
            "Allow usage access",
            p.surface,
            p.onSurface,
            radiusDp = 20f,
            heightDp = 44f
        ).apply {
            setOnClickListener { openUsageSettings() }
        }
        usageWarning = UiStyle.card(this, p.tertiaryContainer, radiusDp = 24f, paddingDp = 18f).apply {
            visibility = View.GONE
            addView(usageText)
            addView(usageButton)
        }

        val appGuardText = TextView(this).apply {
            text = "App Block/Delay is paused because the VPN and App Guard service are both off."
            textSize = 14f
            setTextColor(p.onTertiaryContainer)
            setPadding(0, 0, 0, dp12)
        }
        val appGuardButton = UiStyle.button(
            this,
            "Start App Guard",
            p.surface,
            p.onSurface,
            radiusDp = 20f,
            heightDp = 44f
        ).apply {
            setOnClickListener {
                AppBlockerEngine.syncServices(this@MainActivity)
                ticker.postDelayed({
                    updateWarnings()
                    renderProtectionState()
                }, 250L)
            }
        }
        appGuardWarning = UiStyle.card(this, p.tertiaryContainer, radiusDp = 24f, paddingDp = 18f).apply {
            visibility = View.GONE
            addView(appGuardText)
            addView(appGuardButton)
        }

        // Allowlist Card
        val allowTitle = TextView(this).apply {
            text = "Allowlist"
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val allowSubtitle = TextView(this).apply {
            text = "New domains wait 5 minutes before unlocking"
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        allowInput = UiStyle.textField(this, "example.com", p).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
        }
        val allowAdd = UiStyle.button(
            this,
            "Request allow",
            p.secondaryContainer,
            p.onSecondaryContainer,
            radiusDp = 20f,
            heightDp = 46f
        ).apply {
            setOnClickListener { requestAllowDomain() }
        }
        allowlistContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp12, 0, 0)
        }
        val allowCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(allowTitle)
            addView(allowSubtitle)
            addView(allowInput)
            addView(allowAdd, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp12
            })
            addView(allowlistContainer)
        }

        // Per-App Rules Card
        val appsTitle = TextView(this).apply {
            text = "App rules"
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val appsSubtitle = TextView(this).apply {
            text = "Calls, contacts, and health apps always stay allowed"
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        appRulesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val appsCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(appsTitle)
            addView(appsSubtitle)
            addView(appRulesContainer)
        }

        // Block Page Preview & Setup
        val previewBlock = UiStyle.button(
            this,
            "Preview block page & game",
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 24f,
            strokeColor = p.outline
        ).apply {
            setOnClickListener {
                startActivity(
                    Intent(this@MainActivity, BlockActivity::class.java)
                        .putExtra(BlockActivity.EXTRA_HOST, "example.com")
                )
            }
        }
        val openSettings = UiStyle.button(
            this,
            "Settings · Languages & Reading",
            p.secondaryContainer,
            p.onSecondaryContainer,
            radiusDp = 24f
        ).apply {
            setOnClickListener {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp20, UiStyle.dp(this@MainActivity, 44f), dp20, UiStyle.dp(this@MainActivity, 32f))
            addView(headerRow)
            addView(passageCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp20 })
            addView(protectionButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(batteryWarning, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(overlayWarning, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp12 })
            addView(usageWarning, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp12 })
            addView(appGuardWarning, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp12 })
            addView(allowCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp20 })
            addView(previewBlock, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(openSettings, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp12 })
            addView(appsCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(p.surface)
            addView(root)
        })
    }

    override fun onResume() {
        super.onResume()
        if (!::passage.isInitialized) return
        AppBlockerEngine.syncServices(this)
        val item = Passages.random(this)
        UiStyle.renderPassage(p, passage, passageTranslation, passageSource, item)
        updateWarnings()
        renderAppRules()
        renderProtectionState()
        ticker.removeCallbacks(tickRunnable)
        ticker.post(tickRunnable)
    }

    override fun onPause() {
        super.onPause()
        ticker.removeCallbacks(tickRunnable)
    }

    private fun renderProtectionState() {
        val active = BlockVpnService.isRunning
        if (active) {
            statusBadge.text = "Protection active"
            statusBadge.setTextColor(p.onPrimaryContainer)
            statusBadge.background = UiStyle.roundedBg(p.primaryContainer, 16f, this)
            if (lastRenderedActive != true) {
                lastRenderedActive = true
                protectionButton.text = "Turn protection off"
                protectionButton.setTextColor(p.onSurface)
                protectionButton.background = UiStyle.rippleBg(
                    p.surfaceContainerHigh,
                    (p.onSurface and 0x33FFFFFF),
                    26f,
                    this,
                    p.outline
                )
            }
        } else {
            val dnsStatus = DnsDetector.detectUnderlyingFamilyDns(this)
            val appGuardOn = AppBlockerEngine.isMonitoringActive(this) && AppRules.hasRestrictedApps(this)
            if (dnsStatus.isFamilyDnsActive) {
                statusBadge.text = if (appGuardOn) {
                    "Family DNS · App Guard on"
                } else {
                    "Family DNS · ${dnsStatus.matchedValue}"
                }
                statusBadge.setTextColor(p.onPrimaryContainer)
                statusBadge.background = UiStyle.roundedBg(p.primaryContainer, 16f, this)
            } else if (appGuardOn) {
                statusBadge.text = "App Guard active"
                statusBadge.setTextColor(p.onPrimaryContainer)
                statusBadge.background = UiStyle.roundedBg(p.primaryContainer, 16f, this)
            } else {
                statusBadge.text = "Protection off"
                statusBadge.setTextColor(p.onSurfaceVariant)
                statusBadge.background = UiStyle.roundedBg(p.surfaceContainerHigh, 16f, this)
            }
            if (lastRenderedActive != false) {
                lastRenderedActive = false
                protectionButton.text = "Turn protection on"
                protectionButton.setTextColor(p.onPrimary)
                protectionButton.background = UiStyle.rippleBg(
                    p.primary,
                    (p.onPrimary and 0x33FFFFFF),
                    26f,
                    this
                )
            }
        }
    }

    private fun requestAllowDomain() {
        val domain = Allowlist.normalizeDomain(allowInput.text.toString())
        if (domain.isEmpty()) {
            Toast.makeText(this, "Enter a valid domain like example.com", Toast.LENGTH_SHORT).show()
            return
        }
        if (ProtectionPolicy.isProtectedDomain(domain)) {
            allowInput.setText("")
            Toast.makeText(this, "$domain is always allowed.", Toast.LENGTH_SHORT).show()
            return
        }
        val existing = Allowlist.list(this).firstOrNull { it.domain == domain }
        if (existing != null) {
            val msg = if (existing.isActive()) "$domain is already allowed." else "$domain is already unlocking."
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            return
        }

        ChallengeDialog.confirm50CharCode(
            activity = this,
            p = p,
            title = "Allow $domain?",
            subtitle = "Type this 50-character code (no paste) to start the 5-minute unlock timer for $domain:",
            confirmLabel = "Request allow",
            cancelLabel = "Keep blocked"
        ) {
            val entry = Allowlist.requestAllow(this, domain)
            if (entry != null) {
                allowInput.setText("")
                val message = if (entry.isActive()) {
                    "${entry.domain} is already allowed."
                } else {
                    "${entry.domain} will unlock in 5 minutes."
                }
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                renderAllowlist()
            }
        }
    }

    private fun renderAllowlist() {
        allowlistContainer.removeAllViews()
        val now = System.currentTimeMillis()
        val entries = Allowlist.list(this)
        if (entries.isEmpty()) {
            allowlistContainer.addView(TextView(this).apply {
                text = "No allowlisted domains."
                textSize = 13f
                setTextColor(p.onSurfaceVariant)
            })
            return
        }
        val rowPad = UiStyle.dp(this, 10f)
        for (entry in entries) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, rowPad / 2, 0, rowPad / 2)
            }
            val remaining = entry.remainingMillis(now)
            val status = if (remaining <= 0L) {
                "${entry.domain} · allowed"
            } else {
                val secs = (remaining + 999L) / 1000L
                val mins = secs / 60L
                val remSecs = secs % 60L
                "${entry.domain} · ${mins}m ${remSecs}s"
            }
            val label = TextView(this).apply {
                text = status
                textSize = 14f
                setTextColor(p.onSurface)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val removeBtn = UiStyle.chipButton(
                this,
                if (remaining <= 0L) "Remove" else "Cancel",
                p.surfaceContainerHigh,
                p.onSurfaceVariant,
                p.outline
            ).apply {
                setOnClickListener {
                    Allowlist.remove(this@MainActivity, entry.domain)
                    renderAllowlist()
                }
            }
            row.addView(label)
            row.addView(removeBtn)
            allowlistContainer.addView(row)
        }
    }

    private fun renderAppRules() {
        appRulesContainer.removeAllViews()
        val apps = AppRules.getManagedApps(this)
        val rowPad = UiStyle.dp(this, 6f)
        for (app in apps) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, rowPad, 0, rowPad)
            }
            val title = TextView(this).apply {
                text = if (app.installed) app.label else "${app.label} · not installed"
                textSize = 14f
                setTextColor(if (app.installed) p.onSurface else p.onSurfaceVariant)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val (labelText, fill, fg) = when (app.mode) {
                AppMode.ALLOW -> Triple("Allow", p.surfaceContainerHigh, p.onSurfaceVariant)
                AppMode.DELAY -> Triple("Delay · 15s", p.tertiaryContainer, p.onTertiaryContainer)
                AppMode.BLOCK -> Triple("Block", p.errorContainer, p.onErrorContainer)
            }
            val modeBtn = UiStyle.chipButton(this, labelText, fill, fg).apply {
                setOnClickListener {
                    ChallengeDialog.chooseAppMode(this@MainActivity, p, app) {
                        if (BlockVpnService.isRunning) {
                            BlockVpnService.reload(this@MainActivity)
                        }
                        AppBlockerEngine.syncServices(this@MainActivity)
                        updateWarnings()
                        renderAppRules()
                        renderProtectionState()
                    }
                }
            }
            row.addView(title)
            row.addView(modeBtn)
            appRulesContainer.addView(row)
        }
    }

    private fun updateWarnings() {
        val pm = getSystemService(PowerManager::class.java)
        val ignoring = pm?.isIgnoringBatteryOptimizations(packageName) == true
        batteryWarning.visibility = if (ignoring) View.GONE else View.VISIBLE

        overlayWarning.visibility = if (Settings.canDrawOverlays(this)) View.GONE else View.VISIBLE

        val restricted = AppRules.hasRestrictedApps(this)
        val hasUsage = AppRules.hasUsageAccess(this)
        val needsUsage = restricted && !hasUsage && !SetupPrefs.isAccessibilityServiceEnabled(this)
        usageWarning.visibility = if (needsUsage) View.VISIBLE else View.GONE

        val appGuardPaused = restricted && !AppBlockerEngine.isMonitoringActive(this) && !needsUsage
        appGuardWarning.visibility = if (appGuardPaused) View.VISIBLE else View.GONE
    }

    private fun openOverlaySettings() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            } catch (_: Exception) {
                Toast.makeText(this, "Allow 'Display over other apps' in settings.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @SuppressLint("BatteryLife")
    private fun openBatterySettings() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "Open battery settings to allow unrestricted use.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openUsageSettings() {
        try {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(this, "Open Usage access settings and allow Blocker.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun start(forceStart: Boolean = false) {
        if (!forceStart) {
            val dnsStatus = DnsDetector.detectUnderlyingFamilyDns(this)
            if (dnsStatus.isFamilyDnsActive) {
                showFamilyDnsAlreadyActiveDialog(dnsStatus)
                return
            }
        }
        val ask = VpnService.prepare(this)
        if (ask != null) startActivityForResult(ask, 1) else {
            BlockVpnService.start(this)
            ticker.postDelayed({
                updateWarnings()
                renderProtectionState()
            }, 250L)
        }
    }

    private fun showFamilyDnsAlreadyActiveDialog(dnsStatus: DnsStatus) {
        val dp12 = UiStyle.dp(this, 12f)
        val dp16 = UiStyle.dp(this, 16f)
        val titleView = TextView(this).apply {
            text = "Family DNS is already active"
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val reason = if (dnsStatus.isPrivateDns) {
            "This device already has Private DNS set to ${dnsStatus.matchedValue}. Keeping the VPN off avoids routing DNS twice."
        } else {
            "This network already uses Cloudflare Family DNS (${dnsStatus.matchedValue}). Keeping the VPN off avoids double-routing DNS."
        }
        val bodyView = TextView(this).apply {
            text = reason
            textSize = 14f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.3f)
            setPadding(0, dp12 / 2, 0, dp16)
        }
        val holder = arrayOfNulls<AlertDialog>(1)
        val keepOffBtn = UiStyle.button(this, "Keep VPN off", p.primary, p.onPrimary, radiusDp = 22f, heightDp = 46f).apply {
            setOnClickListener { holder[0]?.dismiss() }
        }
        val runAnywayBtn = UiStyle.button(
            this,
            "Run local blocker anyway",
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 22f,
            strokeColor = p.outline,
            heightDp = 46f
        ).apply {
            setOnClickListener {
                holder[0]?.dismiss()
                start(forceStart = true)
            }
        }
        val content = UiStyle.card(this, p.surfaceContainerHigh, radiusDp = 28f, paddingDp = 24f).apply {
            addView(titleView)
            addView(bodyView)
            addView(keepOffBtn)
            addView(
                runAnywayBtn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp12 }
            )
        }
        val dialog = AlertDialog.Builder(this).setView(content).create()
        holder[0] = dialog
        dialog.window?.setBackgroundDrawable(UiStyle.roundedBg(p.surfaceContainerHigh, 28f, this))
        dialog.show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK) start(forceStart = true)
    }

    private fun confirmStop() {
        ChallengeDialog.confirm50CharCode(
            activity = this,
            p = p,
            title = "Is this just an impulse?",
            subtitle = "Type this 50-character code (no paste) to turn protection off:",
            confirmLabel = "Turn off",
            cancelLabel = "Keep it on"
        ) {
            BlockVpnService.stop(this@MainActivity)
            ticker.postDelayed({
                updateWarnings()
                renderProtectionState()
            }, 250L)
        }
    }
}
