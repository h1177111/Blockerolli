package com.example.blocker

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class BlockActivity : Activity() {
    companion object {
        const val EXTRA_HOST = "blocked_host"
        const val EXTRA_PACKAGE = "blocked_package"
        const val EXTRA_DELAY_MODE = "delay_mode"
    }

    private lateinit var p: M3Palette
    private lateinit var headingBadge: TextView
    private lateinit var passage: TextView
    private lateinit var passageSource: TextView
    private lateinit var delayButton: Button
    private lateinit var gameToggle: Button
    private lateinit var gameView: SimpleGameView

    private val handler = Handler(Looper.getMainLooper())
    private var delayedPackage: String = ""
    private var secondsLeft: Int = 0

    private val delayTick = object : Runnable {
        override fun run() {
            if (secondsLeft > 0) {
                delayButton.text = "Wait ${secondsLeft}s to continue"
                delayButton.isEnabled = false
                delayButton.background = UiStyle.roundedBg(p.surfaceContainerHigh, 26f, this@BlockActivity, p.outline)
                delayButton.setTextColor(p.onSurfaceVariant)
                secondsLeft--
                handler.postDelayed(this, 1000L)
            } else {
                delayButton.text = "Continue for 10 minutes"
                delayButton.isEnabled = true
                delayButton.background = UiStyle.rippleBg(p.primary, (p.onPrimary and 0x33FFFFFF), 26f, this@BlockActivity)
                delayButton.setTextColor(p.onPrimary)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        p = UiStyle.palette(this)
        UiStyle.applyWindowChrome(this, p)

        headingBadge = UiStyle.statusBadge(this, "Take a moment", p.tertiaryContainer, p.onTertiaryContainer)

        passage = TextView(this).apply {
            textSize = 22f
            setTextColor(p.onSurface)
            typeface = Typeface.SERIF
            setLineSpacing(0f, 1.35f)
            setPadding(0, UiStyle.dp(this@BlockActivity, 18f), 0, UiStyle.dp(this@BlockActivity, 12f))
        }
        passageSource = TextView(this).apply {
            textSize = 14f
            setTextColor(p.onSurfaceVariant)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }

        val heroCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 28f, paddingDp = 24f, strokeColor = p.outline).apply {
            addView(headingBadge, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(passage)
            addView(passageSource)
        }

        delayButton = UiStyle.button(this, "Wait", p.surfaceContainerHigh, p.onSurfaceVariant).apply {
            visibility = View.GONE
            setOnClickListener { continueToDelayedApp() }
        }
        val another = UiStyle.button(this, "Another passage", p.primaryContainer, p.onPrimaryContainer).apply {
            setOnClickListener { showRandomPassage() }
        }
        gameView = SimpleGameView(this).apply {
            visibility = View.GONE
        }
        gameToggle = UiStyle.button(this, "Play a quick game", p.secondaryContainer, p.onSecondaryContainer).apply {
            setOnClickListener {
                val show = gameView.visibility != View.VISIBLE
                gameView.visibility = if (show) View.VISIBLE else View.GONE
                text = if (show) "Hide game" else "Play a quick game"
            }
        }
        val openApp = UiStyle.button(this, "Open Blocker", p.surfaceContainerHigh, p.onSurface, strokeColor = p.outline).apply {
            setOnClickListener {
                startActivity(Intent(this@BlockActivity, MainActivity::class.java))
                finish()
            }
        }
        val close = UiStyle.button(this, "Go home", p.primary, p.onPrimary).apply {
            setOnClickListener {
                startActivity(
                    Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                finish()
            }
        }

        val gap = UiStyle.dp(this, 10f)
        val sectionGap = UiStyle.dp(this, 20f)
        val pad = UiStyle.dp(this, 20f)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, UiStyle.dp(this@BlockActivity, 44f), pad, pad)
            addView(heroCard)
            addView(delayButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = sectionGap })
            addView(close, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = sectionGap })
            addView(another, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
            addView(gameToggle, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
            addView(gameView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
            addView(openApp, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(p.surface)
            addView(root)
        })
        bind(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        bind(intent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(delayTick)
        super.onDestroy()
    }

    private fun showRandomPassage() {
        val item = Passages.random(this)
        passage.text = item.text
        passageSource.text = "${item.source} · ${SetupPrefs.labelForTopic(item.topic)}"
    }

    private fun bind(intent: Intent?) {
        handler.removeCallbacks(delayTick)
        val gameEnabled = SetupPrefs.isGameEnabled(this)
        gameToggle.visibility = if (gameEnabled) View.VISIBLE else View.GONE
        if (!gameEnabled) {
            gameView.visibility = View.GONE
            gameToggle.text = "Play a quick game"
        }

        val host = intent?.getStringExtra(EXTRA_HOST).orEmpty().trim()
        val pkg = intent?.getStringExtra(EXTRA_PACKAGE).orEmpty().trim()
        val isDelay = intent?.getBooleanExtra(EXTRA_DELAY_MODE, false) == true

        headingBadge.text = when {
            isDelay && pkg.isNotEmpty() -> "Pause · ${AppRules.labelForPackage(this, pkg)}"
            pkg.isNotEmpty() -> "Blocked · ${AppRules.labelForPackage(this, pkg)}"
            host.isNotEmpty() -> "Blocked · $host"
            else -> "Take a moment"
        }
        showRandomPassage()

        if (isDelay && pkg.isNotEmpty()) {
            delayedPackage = pkg
            secondsLeft = AppRules.DELAY_SECONDS
            delayButton.visibility = View.VISIBLE
            handler.post(delayTick)
        } else {
            delayedPackage = ""
            delayButton.visibility = View.GONE
        }
    }

    private fun continueToDelayedApp() {
        if (delayedPackage.isEmpty()) return
        AppRules.grantTempAllow(this, delayedPackage)
        if (BlockVpnService.isRunning) {
            startService(Intent(this, BlockVpnService::class.java).setAction(BlockVpnService.ACTION_RELOAD))
        }
        val launch = packageManager.getLaunchIntentForPackage(delayedPackage)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launch)
        }
        finish()
    }
}
