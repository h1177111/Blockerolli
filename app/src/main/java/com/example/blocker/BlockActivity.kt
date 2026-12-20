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
import android.widget.Toast

class BlockActivity : Activity() {
    companion object {
        const val EXTRA_HOST = "blocked_host"
        const val EXTRA_PACKAGE = "blocked_package"
        const val EXTRA_DELAY_MODE = "delay_mode"
        const val EXTRA_BEDTIME = "bedtime_mode"
        const val EXTRA_TEMP_BLOCK_REMAINING_MS = "temp_block_remaining_ms"

        @Volatile
        var isVisible: Boolean = false
            private set
    }

    private lateinit var p: M3Palette
    private lateinit var headingBadge: TextView
    private lateinit var tabPassages: Button
    private lateinit var tabStories: Button
    private lateinit var tabGames: Button
    private lateinit var heroCard: LinearLayout
    private lateinit var passage: TextView
    private lateinit var passageTranslation: TextView
    private lateinit var passageSource: TextView
    private lateinit var nextContentBtn: Button
    private lateinit var delayButton: Button
    private lateinit var gameView: SimpleGameView

    private val handler = Handler(Looper.getMainLooper())
    private var activeBlockedPackage: String = ""
    private var delayedPackage: String = ""
    private var secondsLeft: Int = 0
    private var activeTab = 0 // 0 = Passages, 1 = Stories, 2 = Games
    private var delayBtnStyle: Int = -1 // 0 = waiting, 1 = ready

    private val delayTick = object : Runnable {
        override fun run() {
            if (secondsLeft > 0) {
                delayButton.text = getString(R.string.block_wait_seconds, secondsLeft)
                if (delayBtnStyle != 0) {
                    delayBtnStyle = 0
                    delayButton.isEnabled = false
                    delayButton.background = UiStyle.roundedBg(p.surfaceContainerHigh, 26f, this@BlockActivity, p.outline)
                    delayButton.setTextColor(p.onSurfaceVariant)
                }
                secondsLeft--
                handler.postDelayed(this, 1000L)
            } else {
                delayButton.text = getString(R.string.block_continue_10m)
                if (delayBtnStyle != 1) {
                    delayBtnStyle = 1
                    delayButton.isEnabled = true
                    delayButton.background = UiStyle.rippleBg(p.primary, (p.onPrimary and 0x33FFFFFF), 26f, this@BlockActivity)
                    delayButton.setTextColor(p.onPrimary)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        p = UiStyle.palette(this)
        UiStyle.applyWindowChrome(this, p)

        headingBadge = UiStyle.statusBadge(this, getString(R.string.block_take_moment), p.tertiaryContainer, p.onTertiaryContainer)

        val dp6 = UiStyle.dp(this, 6f)
        val dp10 = UiStyle.dp(this, 10f)
        val dp16 = UiStyle.dp(this, 16f)
        val dp20 = UiStyle.dp(this, 20f)

        tabPassages = UiStyle.chipButton(this, getString(R.string.block_tab_passages), p.primaryContainer, p.onPrimaryContainer).apply {
            setOnClickListener { selectTab(0) }
        }
        tabStories = UiStyle.chipButton(this, getString(R.string.block_tab_stories), p.surfaceContainerHigh, p.onSurfaceVariant, p.outline).apply {
            setOnClickListener { selectTab(1) }
        }
        tabGames = UiStyle.chipButton(this, getString(R.string.block_tab_games), p.surfaceContainerHigh, p.onSurfaceVariant, p.outline).apply {
            setOnClickListener { selectTab(2) }
        }
        val optionTabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(tabPassages, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp6 })
            addView(tabStories, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp6 })
            addView(tabGames, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }

        passage = TextView(this).apply {
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.SERIF
            setLineSpacing(0f, 1.38f)
            setPadding(0, 0, 0, dp10)
        }
        passageTranslation = TextView(this).apply {
            textSize = 14f
            setTextColor(UiStyle.blend(p.onSurfaceVariant, p.surface, 0.35f))
            setLineSpacing(0f, 1.3f)
            setPadding(0, 0, 0, dp10)
            visibility = View.GONE
        }
        passageSource = TextView(this).apply {
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        nextContentBtn = UiStyle.button(this, getString(R.string.block_next_passage), p.primaryContainer, p.onPrimaryContainer, radiusDp = 20f, heightDp = 44f).apply {
            setOnClickListener { refreshReading() }
        }

        heroCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 28f, paddingDp = 22f, strokeColor = p.outline).apply {
            addView(passage)
            addView(passageTranslation)
            addView(passageSource)
            addView(nextContentBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
        }

        gameView = SimpleGameView(this).apply {
            visibility = View.GONE
        }

        delayButton = UiStyle.button(this, "", p.surfaceContainerHigh, p.onSurfaceVariant).apply {
            visibility = View.GONE
            setOnClickListener { continueToDelayedApp() }
        }
        val forceEndBtn = UiStyle.button(
            this,
            getString(R.string.block_force_end),
            p.errorContainer,
            p.onErrorContainer
        ).apply {
            setOnClickListener { forceEndBlockedTask() }
        }
        val openApp = UiStyle.button(this, getString(R.string.block_open_app), p.surfaceContainerHigh, p.onSurface, strokeColor = p.outline).apply {
            setOnClickListener {
                startActivity(Intent(this@BlockActivity, MainActivity::class.java))
                finish()
            }
        }
        val close = UiStyle.button(this, getString(R.string.block_go_home), p.primary, p.onPrimary).apply {
            setOnClickListener {
                BlockVpnService.suppressRedirectsFor(12_000L)
                startActivity(
                    Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                finish()
            }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(headingBadge, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(optionTabs, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(heroCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(gameView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(delayButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp20 })
            addView(forceEndBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(close, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp10 })
            addView(openApp, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp10 })
        }
        UiStyle.applyEdgeToEdgeInsets(root)
        setContentView(ScrollView(this).apply {
            setBackgroundColor(p.surface)
            addView(root)
        })
        bind(intent)
    }

    override fun onResume() {
        super.onResume()
        isVisible = true
    }

    override fun onPause() {
        isVisible = false
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        bind(intent)
    }

    override fun onDestroy() {
        isVisible = false
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun forceEndBlockedTask() {
        // Silence follow-up BlockActivity pop-ups from background sub-links/retries
        // while keeping every blocked DNS request silently dropped with NXDOMAIN.
        BlockVpnService.suppressRedirectsFor(30_000L)
        BlockerAccessibilityService.suppressRedirectsFor(8_000L)
        if (activeBlockedPackage.isNotEmpty()) {
            AppRules.revokeTempAllow(this, activeBlockedPackage)
            AppBlockerEngine.suppressPackageBriefly(activeBlockedPackage, 6_000L)
        }
        Toast.makeText(this, getString(R.string.block_force_end_toast), Toast.LENGTH_SHORT).show()
        val handledByAccessibility = BlockerAccessibilityService.requestGoHome()
        if (!handledByAccessibility) {
            try {
                startActivity(
                    Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
        }
        finishAndRemoveTask()
    }

    private fun selectTab(tab: Int) {
        activeTab = tab
        styleTab(tabPassages, tab == 0)
        styleTab(tabStories, tab == 1)
        styleTab(tabGames, tab == 2)

        if (tab == 2) {
            heroCard.visibility = View.GONE
            gameView.visibility = View.VISIBLE
        } else {
            gameView.visibility = View.GONE
            heroCard.visibility = View.VISIBLE
            nextContentBtn.text = getString(if (tab == 1) R.string.block_next_story else R.string.block_next_passage)
            refreshReading()
        }
    }

    private fun styleTab(btn: Button, selected: Boolean) {
        if (selected) {
            btn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 18f, this)
            btn.setTextColor(p.onPrimaryContainer)
        } else {
            btn.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurfaceVariant and 0x33FFFFFF), 18f, this, p.outline)
            btn.setTextColor(p.onSurfaceVariant)
        }
    }

    private fun refreshReading() {
        val item = if (activeTab == 1) Passages.randomStory(this) else Passages.randomPassageOnly(this)
        UiStyle.renderPassage(p, passage, passageTranslation, passageSource, item)
    }

    private fun bind(intent: Intent?) {
        handler.removeCallbacks(delayTick)
        val gameEnabled = SetupPrefs.isGameEnabled(this)
        tabGames.visibility = if (gameEnabled) View.VISIBLE else View.GONE

        val host = intent?.getStringExtra(EXTRA_HOST).orEmpty().trim()
        val pkg = intent?.getStringExtra(EXTRA_PACKAGE).orEmpty().trim()
        val isDelay = intent?.getBooleanExtra(EXTRA_DELAY_MODE, false) == true
        val isBedtime = intent?.getBooleanExtra(EXTRA_BEDTIME, false) == true
        val tempBlockRem = intent?.getLongExtra(EXTRA_TEMP_BLOCK_REMAINING_MS, 0L) ?: 0L
        activeBlockedPackage = pkg

        headingBadge.text = when {
            tempBlockRem > 0L && pkg.isNotEmpty() -> getString(
                R.string.block_temp_block_app,
                AppRules.labelForPackage(this, pkg),
                TempBlockPolicy.formatShortRemaining(tempBlockRem)
            )
            isBedtime && pkg.isNotEmpty() -> getString(R.string.block_bedtime_app, AppRules.labelForPackage(this, pkg))
            isDelay && pkg.isNotEmpty() -> getString(R.string.block_pause_app, AppRules.labelForPackage(this, pkg))
            pkg.isNotEmpty() -> getString(R.string.block_blocked_target, AppRules.labelForPackage(this, pkg))
            host.isNotEmpty() -> getString(R.string.block_blocked_target, host)
            else -> getString(R.string.block_take_moment)
        }

        selectTab(0)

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
            BlockVpnService.reload(this)
        }
        val launch = packageManager.getLaunchIntentForPackage(delayedPackage)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launch)
        }
        finish()
    }
}
