package com.example.blocker

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private lateinit var passage: TextView
    private lateinit var batteryWarning: LinearLayout
    private lateinit var usageWarning: LinearLayout
    private lateinit var allowlistContainer: LinearLayout
    private lateinit var allowInput: EditText
    private lateinit var appRulesContainer: LinearLayout

    private val ticker = Handler(Looper.getMainLooper())
    private val tickRunnable = object : Runnable {
        override fun run() {
            renderAllowlist()
            ticker.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 2)
        passage = TextView(this).apply { textSize = 22f; setPadding(0, 0, 0, 64) }
        val on = Button(this).apply { text = "Turn protection on"; setOnClickListener { start() } }
        val off = Button(this).apply { text = "Turn protection off"; setOnClickListener { confirmStop() } }

        val batteryText = TextView(this).apply {
            text = "Battery optimisation is on. Android may stop protection in the background."
            textSize = 14f
            setPadding(0, 0, 0, 16)
        }
        val batteryButton = Button(this).apply {
            text = "Allow unrestricted battery"
            setOnClickListener { openBatterySettings() }
        }
        batteryWarning = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 48, 0, 0)
            visibility = View.GONE
            addView(batteryText); addView(batteryButton)
        }

        val usageText = TextView(this).apply {
            text = "Usage access is needed to enforce Delay/Block when opening apps."
            textSize = 14f
            setPadding(0, 0, 0, 16)
        }
        val usageButton = Button(this).apply {
            text = "Allow usage access"
            setOnClickListener { openUsageSettings() }
        }
        usageWarning = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 32, 0, 0)
            visibility = View.GONE
            addView(usageText); addView(usageButton)
        }

        val allowHeader = TextView(this).apply {
            text = "Allowlist (5 min delay)"
            textSize = 16f
            setPadding(0, 64, 0, 16)
        }
        allowInput = EditText(this).apply {
            hint = "domain.com"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
        }
        val allowAdd = Button(this).apply {
            text = "Request allow"
            setOnClickListener { requestAllowDomain() }
        }
        allowlistContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 16, 0, 0)
        }

        val previewBlock = Button(this).apply {
            text = "Preview block page & game"
            setOnClickListener {
                startActivity(
                    Intent(this@MainActivity, BlockActivity::class.java)
                        .putExtra(BlockActivity.EXTRA_HOST, "example.com")
                )
            }
        }

        val appsHeader = TextView(this).apply {
            text = "Per-app rules (Calls, contacts & health stay allowed)"
            textSize = 16f
            setPadding(0, 64, 0, 16)
        }
        appRulesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 120, 48, 48)
            addView(passage)
            addView(on)
            addView(off)
            addView(batteryWarning)
            addView(usageWarning)
            addView(allowHeader)
            addView(allowInput)
            addView(allowAdd)
            addView(allowlistContainer)
            addView(previewBlock)
            addView(appsHeader)
            addView(appRulesContainer)
        }
        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        passage.text = Passages.random(this).format()
        updateWarnings()
        renderAppRules()
        ticker.removeCallbacks(tickRunnable)
        ticker.post(tickRunnable)
    }

    override fun onPause() {
        super.onPause()
        ticker.removeCallbacks(tickRunnable)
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
                textSize = 14f
                setPadding(0, 8, 0, 16)
            })
            return
        }
        for (entry in entries) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 12, 0, 12)
            }
            val remaining = entry.remainingMillis(now)
            val status = if (remaining <= 0L) {
                "${entry.domain} — allowed"
            } else {
                val secs = (remaining + 999L) / 1000L
                val mins = secs / 60L
                val remSecs = secs % 60L
                "${entry.domain} — active in ${mins}m ${remSecs}s"
            }
            val label = TextView(this).apply {
                text = status
                textSize = 14f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val removeBtn = Button(this).apply {
                text = if (remaining <= 0L) "Remove" else "Cancel"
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
        for (app in apps) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 10, 0, 10)
            }
            val title = TextView(this).apply {
                text = if (app.installed) app.label else "${app.label} (not installed)"
                textSize = 14f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val modeBtn = Button(this).apply {
                text = when (app.mode) {
                    AppMode.ALLOW -> "Allow"
                    AppMode.DELAY -> "Delay (15s)"
                    AppMode.BLOCK -> "Block"
                }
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
        if (ask != null) startActivityForResult(ask, 1) else startService(Intent(this, BlockVpnService::class.java))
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
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            isLongClickable = false // no paste menu
            customSelectionActionModeCallback = noMenu
            customInsertionActionModeCallback = noMenu
        }
        AlertDialog.Builder(this)
            .setTitle("Is this just an impulse?")
            .setMessage("Type this to turn off:\n\n$code")
            .setView(input)
            .setPositiveButton("Turn off") { _, _ ->
                if (input.text.toString() == code)
                    startService(Intent(this, BlockVpnService::class.java).setAction(BlockVpnService.ACTION_STOP))
                else Toast.makeText(this, "Doesn't match. Still on.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Keep it on", null)
            .show()
    }
}
