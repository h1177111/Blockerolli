package com.example.blocker

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.net.VpnService
import android.os.Build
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
    private lateinit var passageSource: TextView
    private lateinit var onButton: Button
    private lateinit var offButton: Button
    private lateinit var batteryWarning: LinearLayout
    private lateinit var usageWarning: LinearLayout
    private lateinit var allowlistContainer: LinearLayout
    private lateinit var allowInput: EditText
    private lateinit var appRulesContainer: LinearLayout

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
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 2)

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
        passageSource = TextView(this).apply {
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val passageCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 28f, paddingDp = 22f, strokeColor = p.outline).apply {
            addView(passage)
            addView(passageSource)
        }

        // Primary Protection Actions
        onButton = UiStyle.button(this, "Turn protection on", p.primary, p.onPrimary).apply {
            setOnClickListener { start() }
        }
        offButton = UiStyle.button(this, "Turn protection off", p.surfaceContainerHigh, p.onSurface, strokeColor = p.outline).apply {
            setOnClickListener { confirmStop() }
        }
        val controlsGroup = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(onButton)
            addView(offButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp12
            })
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
        val openSetup = UiStyle.button(
            this,
            "Setup & reading preferences",
            p.secondaryContainer,
            p.onSecondaryContainer,
            radiusDp = 24f
        ).apply {
            setOnClickListener {
                startActivity(Intent(this@MainActivity, SetupActivity::class.java))
            }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp20, UiStyle.dp(this@MainActivity, 44f), dp20, UiStyle.dp(this@MainActivity, 32f))
            addView(headerRow)
            addView(passageCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp20 })
            addView(controlsGroup, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(batteryWarning, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(usageWarning, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp12 })
            addView(allowCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp20 })
            addView(previewBlock, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(openSetup, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp12 })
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
        val item = Passages.random(this)
        passage.text = item.text
        passageSource.text = "${item.source} · ${SetupPrefs.labelForTopic(item.topic)}"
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
            onButton.isEnabled = false
            onButton.alpha = 0.5f
            offButton.isEnabled = true
            offButton.alpha = 1f
        } else {
            statusBadge.text = "Protection off"
            statusBadge.setTextColor(p.onSurfaceVariant)
            statusBadge.background = UiStyle.roundedBg(p.surfaceContainerHigh, 16f, this)
            onButton.isEnabled = true
            onButton.alpha = 1f
            offButton.isEnabled = false
            offButton.alpha = 0.5f
        }
    }

    private fun requestAllowDomain() {
        val raw = allowInput.text.toString()
        val entry = Allowlist.requestAllow(this, raw)
        if (entry == null) {
            Toast.makeText(this, "Enter a valid domain like example.com", Toast.LENGTH_SHORT).show()
            return
        }
        allowInput.setText("")
        val message = if (entry.isActive()) {
            "${entry.domain} is already allowed."
        } else {
            "${entry.domain} will unlock in 5 minutes."
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        renderAllowlist()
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
                    val next = when (app.mode) {
                        AppMode.ALLOW -> AppMode.DELAY
                        AppMode.DELAY -> AppMode.BLOCK
                        AppMode.BLOCK -> AppMode.ALLOW
                    }
                    AppRules.setMode(this@MainActivity, app.packageName, next)
                    if (BlockVpnService.isRunning) {
                        startService(
                            Intent(this@MainActivity, BlockVpnService::class.java)
                                .setAction(BlockVpnService.ACTION_RELOAD)
                        )
                    }
                    updateWarnings()
                    renderAppRules()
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

        val needsUsage = AppRules.hasRestrictedApps(this) && !AppRules.hasUsageAccess(this)
        usageWarning.visibility = if (needsUsage) View.VISIBLE else View.GONE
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

    private fun start() {
        val ask = VpnService.prepare(this)
        if (ask != null) startActivityForResult(ask, 1) else {
            startService(Intent(this, BlockVpnService::class.java))
            ticker.postDelayed({ renderProtectionState() }, 250L)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK) start()
    }

    private fun confirmStop() {
        val chars = "abcdefghjkmnpqrstuvwxyz23456789"
        val code = (1..50).map { chars.random() }.joinToString("")
        val noMenu = object : android.view.ActionMode.Callback {
            override fun onCreateActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?) = false
            override fun onPrepareActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?) = false
            override fun onActionItemClicked(mode: android.view.ActionMode?, item: android.view.MenuItem?) = false
            override fun onDestroyActionMode(mode: android.view.ActionMode?) {}
        }

        val dp12 = UiStyle.dp(this, 12f)
        val dp16 = UiStyle.dp(this, 16f)
        val titleView = TextView(this).apply {
            text = "Is this just an impulse?"
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val subtitle = TextView(this).apply {
            text = "Type this 50-character code to turn protection off:"
            textSize = 14f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, dp12 / 2, 0, dp12)
        }
        val codeBox = TextView(this).apply {
            text = code
            textSize = 14f
            setTextColor(p.onSurface)
            typeface = Typeface.MONOSPACE
            setLineSpacing(0f, 1.35f)
            setPadding(dp16, dp12, dp16, dp12)
            background = UiStyle.roundedBg(p.surface, 16f, this@MainActivity, p.outline)
            isLongClickable = false
            customSelectionActionModeCallback = noMenu
        }
        val input = UiStyle.textField(this, "Enter 50-character code", p).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            typeface = Typeface.MONOSPACE
            isLongClickable = false
            customSelectionActionModeCallback = noMenu
            customInsertionActionModeCallback = noMenu
        }

        val dialogHolder = arrayOfNulls<AlertDialog>(1)
        val keepBtn = UiStyle.button(this, "Keep it on", p.primary, p.onPrimary, radiusDp = 22f, heightDp = 46f).apply {
            setOnClickListener { dialogHolder[0]?.dismiss() }
        }
        val offBtn = UiStyle.button(this, "Turn off", p.surfaceContainerHigh, p.onSurface, radiusDp = 22f, strokeColor = p.outline, heightDp = 46f).apply {
            setOnClickListener {
                dialogHolder[0]?.dismiss()
                if (input.text.toString() == code) {
                    startService(Intent(this@MainActivity, BlockVpnService::class.java).setAction(BlockVpnService.ACTION_STOP))
                    ticker.postDelayed({ renderProtectionState() }, 250L)
                } else {
                    Toast.makeText(this@MainActivity, "Doesn't match. Still on.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            addView(offBtn)
            addView(keepBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp12
            })
        }

        val content = UiStyle.card(this, p.surfaceContainerHigh, radiusDp = 28f, paddingDp = 24f).apply {
            addView(titleView)
            addView(subtitle)
            addView(codeBox)
            addView(input, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp12
            })
            addView(btnRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp16
            })
        }

        val dialog = AlertDialog.Builder(this)
            .setView(content)
            .create()
        dialogHolder[0] = dialog
        dialog.window?.setBackgroundDrawable(UiStyle.roundedBg(p.surfaceContainerHigh, 28f, this))
        dialog.show()
    }
}
