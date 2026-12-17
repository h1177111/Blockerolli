package com.example.blocker

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SetupActivity : Activity() {
    private lateinit var p: M3Palette
    private lateinit var languagesContainer: LinearLayout
    private lateinit var categoriesContainer: LinearLayout
    private lateinit var gameToggleBtn: Button
    private lateinit var slowUnlockContainer: LinearLayout
    private lateinit var overlayBtn: Button
    private lateinit var batteryBtn: Button
    private lateinit var vpnBtn: Button
    private lateinit var screenShieldBtn: Button
    private lateinit var uninstallGuardBtn: Button
    private lateinit var testExampleBtn: Button
    private lateinit var appsContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        p = UiStyle.palette(this)
        UiStyle.applyWindowChrome(this, p)

        val dp8 = UiStyle.dp(this, 8f)
        val dp12 = UiStyle.dp(this, 12f)
        val dp16 = UiStyle.dp(this, 16f)
        val dp20 = UiStyle.dp(this, 20f)

        val headerBadge = UiStyle.statusBadge(this, getString(R.string.setup_badge), p.primaryContainer, p.onPrimaryContainer)
        val titleView = TextView(this).apply {
            text = getString(R.string.setup_title)
            textSize = 28f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(0, dp12, 0, dp8 / 2)
        }
        val subtitleView = TextView(this).apply {
            text = getString(R.string.setup_sub)
            textSize = 14f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.3f)
        }

        // Languages card
        val langTitle = TextView(this).apply {
            text = getString(R.string.settings_languages_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val langSub = TextView(this).apply {
            text = getString(R.string.setup_lang_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        languagesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val languagesCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(langTitle)
            addView(langSub)
            addView(languagesContainer)
        }

        // 1. Reading preferences card
        val readingTitle = TextView(this).apply {
            text = getString(R.string.setup_reading_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val readingSub = TextView(this).apply {
            text = getString(R.string.setup_reading_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        categoriesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val readingCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(readingTitle)
            addView(readingSub)
            addView(categoriesContainer)
        }

        // 2. Block screen activity card
        val blockScreenTitle = TextView(this).apply {
            text = getString(R.string.setup_game_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val blockScreenSub = TextView(this).apply {
            text = getString(R.string.setup_game_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        gameToggleBtn = UiStyle.button(this, "", p.secondaryContainer, p.onSecondaryContainer, radiusDp = 20f, heightDp = 46f).apply {
            setOnClickListener {
                val next = !SetupPrefs.isGameEnabled(this@SetupActivity)
                SetupPrefs.setGameEnabled(this@SetupActivity, next)
                renderGameToggle()
            }
        }
        val blockScreenCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(blockScreenTitle)
            addView(blockScreenSub)
            addView(gameToggleBtn)
        }

        // 3. Slow Unlock (24h–48h optional impulse delay)
        val slowTitle = TextView(this).apply {
            text = getString(R.string.setup_slow_unlock_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val slowSub = TextView(this).apply {
            text = getString(R.string.setup_slow_unlock_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        slowUnlockContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val slowUnlockCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(slowTitle)
            addView(slowSub)
            addView(slowUnlockContainer)
        }

        // 4. Device permissions & DNS checklist
        val systemTitle = TextView(this).apply {
            text = getString(R.string.setup_system_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val systemSub = TextView(this).apply {
            text = getString(R.string.setup_system_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        overlayBtn = UiStyle.button(this, getString(R.string.setup_overlay_allow), p.surfaceContainerHigh, p.onSurface, radiusDp = 20f, strokeColor = p.outline, heightDp = 46f).apply {
            setOnClickListener { openOverlaySettings() }
        }
        batteryBtn = UiStyle.button(this, getString(R.string.setup_battery_allow), p.surfaceContainerHigh, p.onSurface, radiusDp = 20f, strokeColor = p.outline, heightDp = 46f).apply {
            setOnClickListener { openBatterySettings() }
        }
        vpnBtn = UiStyle.button(this, getString(R.string.setup_vpn_grant), p.surfaceContainerHigh, p.onSurface, radiusDp = 20f, strokeColor = p.outline, heightDp = 46f).apply {
            setOnClickListener { prepareVpn() }
        }
        screenShieldBtn = UiStyle.button(this, getString(R.string.settings_accessibility_enable), p.surfaceContainerHigh, p.onSurface, radiusDp = 20f, strokeColor = p.outline, heightDp = 46f).apply {
            setOnClickListener {
                startActivity(Intent(this@SetupActivity, AccessibilityDisclosureActivity::class.java))
            }
        }
        uninstallGuardBtn = UiStyle.button(this, getString(R.string.setup_uninstall_guard_allow), p.surfaceContainerHigh, p.onSurface, radiusDp = 20f, strokeColor = p.outline, heightDp = 46f).apply {
            setOnClickListener {
                if (!UninstallGuard.isActive(this@SetupActivity)) {
                    UninstallGuard.showAndroidLimitsDialog(this@SetupActivity, p) {
                        try {
                            startActivity(UninstallGuard.buildActivateIntent(this@SetupActivity))
                        } catch (_: Exception) {
                            Toast.makeText(this@SetupActivity, getString(R.string.uninstall_guard_unavailable_toast), Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    startActivity(Intent(this@SetupActivity, SettingsActivity::class.java))
                }
            }
        }
        testExampleBtn = UiStyle.button(this, getString(R.string.btn_test_example), p.secondaryContainer, p.onSecondaryContainer, radiusDp = 20f, heightDp = 46f).apply {
            setOnClickListener {
                ProtectionTester.showExampleComTestDialog(this@SetupActivity, p)
            }
        }
        val systemCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(systemTitle)
            addView(systemSub)
            addView(overlayBtn)
            addView(batteryBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp8 })
            addView(vpnBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp8 })
            addView(screenShieldBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp8 })
            addView(uninstallGuardBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp8 })
            addView(testExampleBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp12 })
        }

        // 4. Optional app targets quick-pick
        val appsTitle = TextView(this).apply {
            text = getString(R.string.setup_apps_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val appsSub = TextView(this).apply {
            text = getString(R.string.setup_apps_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        appsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val appsCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(appsTitle)
            addView(appsSub)
            addView(appsContainer)
        }

        val finishBtn = UiStyle.button(this, getString(R.string.setup_finish), p.primary, p.onPrimary).apply {
            setOnClickListener {
                SetupPrefs.setSetupComplete(this@SetupActivity, true)
                val dnsAlreadyActive = DnsDetector.detectUnderlyingFamilyDns(this@SetupActivity).isFamilyDnsActive
                if (BlockVpnService.isRunning) {
                    BlockVpnService.reload(this@SetupActivity)
                } else if (!dnsAlreadyActive && VpnService.prepare(this@SetupActivity) == null) {
                    BlockVpnService.start(this@SetupActivity)
                } else {
                    AppBlockerEngine.syncServices(this@SetupActivity)
                }
                startActivity(
                    Intent(this@SetupActivity, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
                finish()
            }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(headerBadge, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(titleView)
            addView(subtitleView)
            addView(readingCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp20 })
            addView(languagesCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(blockScreenCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(slowUnlockCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(systemCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(appsCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(finishBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp20 })
        }
        UiStyle.applyEdgeToEdgeInsets(root)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(p.surface)
            addView(root)
        })
    }

    override fun onResume() {
        super.onResume()
        renderLanguages()
        renderCategories()
        renderGameToggle()
        renderSlowUnlockOptions()
        renderDeviceChecks()
        renderTargetApps()
    }

    private fun renderLanguages() {
        languagesContainer.removeAllViews()
        val selected = SetupPrefs.getSelectedLanguages(this)
        val margin = UiStyle.dp(this, 8f)
        for ((code, label) in SetupPrefs.allLanguages) {
            val active = code in selected
            val fill = if (active) p.primaryContainer else p.surfaceContainerHigh
            val fg = if (active) p.onPrimaryContainer else p.onSurfaceVariant
            val stroke = if (active) null else p.outline
            val btn = UiStyle.button(
                context = this,
                label = if (active) getString(R.string.settings_selected_prefix, label) else label,
                fillColor = fill,
                textColor = fg,
                radiusDp = 18f,
                strokeColor = stroke,
                heightDp = 44f
            ).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setOnClickListener {
                    val next = SetupPrefs.getSelectedLanguages(this@SetupActivity).toMutableSet()
                    if (code in next) {
                        if (next.size == 1) {
                            Toast.makeText(this@SetupActivity, getString(R.string.settings_languages_min), Toast.LENGTH_SHORT).show()
                            return@setOnClickListener
                        }
                        next.remove(code)
                    } else {
                        next.add(code)
                    }
                    SetupPrefs.setSelectedLanguages(this@SetupActivity, next)
                    renderLanguages()
                }
            }
            languagesContainer.addView(btn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = margin
            })
        }
    }

    private fun renderCategories() {
        categoriesContainer.removeAllViews()
        val selected = SetupPrefs.getSelectedCategories(this)
        val margin = UiStyle.dp(this, 8f)
        for ((key, label) in SetupPrefs.allCategories) {
            val active = key in selected
            val fill = if (active) p.primaryContainer else p.surfaceContainerHigh
            val fg = if (active) p.onPrimaryContainer else p.onSurfaceVariant
            val stroke = if (active) null else p.outline
            val btn = UiStyle.button(
                context = this,
                label = if (active) getString(R.string.settings_selected_prefix, label) else label,
                fillColor = fill,
                textColor = fg,
                radiusDp = 18f,
                strokeColor = stroke,
                heightDp = 44f
            ).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setOnClickListener {
                    val next = SetupPrefs.getSelectedCategories(this@SetupActivity).toMutableSet()
                    if (key in next) {
                        if (next.size == 1) {
                            Toast.makeText(this@SetupActivity, getString(R.string.settings_reading_min), Toast.LENGTH_SHORT).show()
                            return@setOnClickListener
                        }
                        next.remove(key)
                    } else {
                        next.add(key)
                    }
                    SetupPrefs.setSelectedCategories(this@SetupActivity, next)
                    renderCategories()
                }
            }
            categoriesContainer.addView(btn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = margin
            })
        }
    }

    private fun renderGameToggle() {
        val enabled = SetupPrefs.isGameEnabled(this)
        if (enabled) {
            gameToggleBtn.text = getString(R.string.settings_game_on)
            gameToggleBtn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 20f, this)
            gameToggleBtn.setTextColor(p.onPrimaryContainer)
        } else {
            gameToggleBtn.text = getString(R.string.setup_game_off_reading)
            gameToggleBtn.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurfaceVariant and 0x33FFFFFF), 20f, this, p.outline)
            gameToggleBtn.setTextColor(p.onSurfaceVariant)
        }
    }

    private fun renderDeviceChecks() {
        val overlayOk = Settings.canDrawOverlays(this)
        applyCheckStyle(
            overlayBtn,
            getString(if (overlayOk) R.string.setup_overlay_allowed else R.string.setup_overlay_allow),
            overlayOk
        )

        val pm = getSystemService(PowerManager::class.java)
        val batteryOk = pm?.isIgnoringBatteryOptimizations(packageName) == true
        applyCheckStyle(
            batteryBtn,
            getString(if (batteryOk) R.string.setup_battery_ok else R.string.setup_battery_allow),
            batteryOk
        )

        val dnsStatus = DnsDetector.detectUnderlyingFamilyDns(this)
        val vpnReady = VpnService.prepare(this) == null
        applyCheckStyle(
            vpnBtn,
            when {
                dnsStatus.isFamilyDnsActive -> getString(R.string.setup_vpn_family, dnsStatus.matchedValue)
                vpnReady -> getString(R.string.setup_vpn_ready)
                else -> getString(R.string.setup_vpn_grant)
            },
            dnsStatus.isFamilyDnsActive || vpnReady
        )

        val shieldGranted = SetupPrefs.isAccessibilityServiceEnabled(this)
        applyCheckStyle(
            screenShieldBtn,
            getString(if (shieldGranted) R.string.settings_accessibility_active else R.string.settings_accessibility_enable),
            shieldGranted
        )

        val adminActive = UninstallGuard.isActive(this)
        applyCheckStyle(
            uninstallGuardBtn,
            getString(if (adminActive) R.string.setup_uninstall_guard_active else R.string.setup_uninstall_guard_allow),
            adminActive
        )
    }

    private fun renderSlowUnlockOptions() {
        slowUnlockContainer.removeAllViews()
        val current = SlowUnlockManager.getDuration(this)
        val margin = UiStyle.dp(this, 8f)
        val options = listOf(
            SlowUnlockDuration.OFF to getString(R.string.slow_unlock_off),
            SlowUnlockDuration.HOURS_24 to getString(R.string.slow_unlock_24h),
            SlowUnlockDuration.HOURS_48 to getString(R.string.slow_unlock_48h)
        )
        for ((option, label) in options) {
            val active = option == current
            val fill = if (active) p.primaryContainer else p.surfaceContainerHigh
            val fg = if (active) p.onPrimaryContainer else p.onSurfaceVariant
            val stroke = if (active) null else p.outline
            val btn = UiStyle.button(
                context = this,
                label = if (active) getString(R.string.settings_selected_prefix, label) else label,
                fillColor = fill,
                textColor = fg,
                radiusDp = 18f,
                strokeColor = stroke,
                heightDp = 44f
            ).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setOnClickListener {
                    if (option == current) return@setOnClickListener
                    if (SlowUnlockPolicy.isWeakeningDuration(current, option)) {
                        SlowUnlockManager.requireSlowUnlockOrProceed(
                            activity = this@SetupActivity,
                            p = p,
                            actionLabel = getString(R.string.slow_unlock_loosen_action)
                        ) {
                            ChallengeDialog.confirm50CharCode(
                                activity = this@SetupActivity,
                                p = p,
                                title = getString(R.string.slow_unlock_title),
                                subtitle = getString(R.string.mode_loosen_subtitle, "${current.hours}h", label),
                                confirmLabel = getString(R.string.mode_loosen_confirm),
                                cancelLabel = getString(R.string.slow_unlock_keep_locked)
                            ) {
                                SlowUnlockManager.setDuration(this@SetupActivity, option)
                                renderSlowUnlockOptions()
                            }
                        }
                    } else {
                        SlowUnlockManager.setDuration(this@SetupActivity, option)
                        renderSlowUnlockOptions()
                    }
                }
            }
            slowUnlockContainer.addView(
                btn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = margin }
            )
        }
    }

    private fun applyCheckStyle(btn: Button, label: String, ok: Boolean) {
        btn.text = label
        if (ok) {
            btn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 20f, this)
            btn.setTextColor(p.onPrimaryContainer)
        } else {
            btn.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurface and 0x33FFFFFF), 20f, this, p.outline)
            btn.setTextColor(p.onSurface)
        }
    }

    private fun renderTargetApps() {
        appsContainer.removeAllViews()
        val apps = AppRules.getManagedApps(this).take(5)
        val rowPad = UiStyle.dp(this, 6f)
        for (app in apps) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, rowPad, 0, rowPad)
            }
            val title = TextView(this).apply {
                text = app.label
                textSize = 14f
                setTextColor(p.onSurface)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val (labelText, fill, fg) = when (app.mode) {
                AppMode.ALLOW -> Triple(getString(R.string.mode_allow), p.surfaceContainerHigh, p.onSurfaceVariant)
                AppMode.DELAY -> Triple(getString(R.string.mode_delay), p.tertiaryContainer, p.onTertiaryContainer)
                AppMode.BLOCK -> Triple(getString(R.string.mode_block), p.errorContainer, p.onErrorContainer)
            }
            val modeBtn = UiStyle.chipButton(this, labelText, fill, fg).apply {
                setOnClickListener {
                    ChallengeDialog.chooseAppMode(this@SetupActivity, p, app) {
                        if (BlockVpnService.isRunning) {
                            BlockVpnService.reload(this@SetupActivity)
                        }
                        AppBlockerEngine.syncServices(this@SetupActivity)
                        renderTargetApps()
                    }
                }
            }
            row.addView(title)
            row.addView(modeBtn)
            appsContainer.addView(row)
        }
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
                Toast.makeText(this, "Allow 'Display over other apps' in system settings.", Toast.LENGTH_SHORT).show()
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

    private fun prepareVpn() {
        val dnsStatus = DnsDetector.detectUnderlyingFamilyDns(this)
        if (dnsStatus.isFamilyDnsActive) {
            Toast.makeText(
                this,
                getString(R.string.setup_vpn_already_family, dnsStatus.matchedValue),
                Toast.LENGTH_SHORT
            ).show()
            renderDeviceChecks()
            return
        }
        val ask = VpnService.prepare(this)
        if (ask != null) {
            startActivityForResult(ask, 11)
        } else {
            BlockVpnService.start(this)
            Toast.makeText(this, getString(R.string.setup_vpn_ready_toast), Toast.LENGTH_SHORT).show()
            renderDeviceChecks()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 11) {
            if (resultCode == RESULT_OK && !DnsDetector.detectUnderlyingFamilyDns(this).isFamilyDnsActive) {
                BlockVpnService.start(this)
            }
            renderDeviceChecks()
        }
    }
}
