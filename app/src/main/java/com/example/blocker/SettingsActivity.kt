package com.example.blocker

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextUtils
import android.text.format.DateFormat
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {
    companion object {
        const val EXTRA_TAB = "settings_tab"
        const val TAB_GUARDS = "GUARDS"
        const val TAB_LOCKS = "LOCKS"
        const val TAB_READING = "READING"
    }

    private enum class SettingsTab { GUARDS, LOCKS, READING }

    private lateinit var p: M3Palette
    private lateinit var contentScroll: ScrollView
    private lateinit var guardsPane: LinearLayout
    private lateinit var locksPane: LinearLayout
    private lateinit var readingPane: LinearLayout
    private var currentTab: SettingsTab = SettingsTab.GUARDS

    private data class SegTabViews(
        val tab: SettingsTab,
        val container: LinearLayout,
        val icon: ImageView,
        val label: TextView
    )
    private val segmentTabs = mutableListOf<SegTabViews>()

    private lateinit var languagesContainer: LinearLayout
    private lateinit var quranArabicBtn: Button
    private lateinit var categoriesContainer: LinearLayout
    private lateinit var gameToggleBtn: Button
    private lateinit var safeSearchBtn: Button
    private lateinit var slowUnlockButtonsContainer: LinearLayout
    private lateinit var slowUnlockStatusView: TextView
    private lateinit var slowUnlockCancelBtn: Button
    private lateinit var uninstallGuardBtn: Button
    private lateinit var newAppModeButtonsContainer: LinearLayout
    private lateinit var guardVpnAppsBtn: Button
    private lateinit var blockProxiesBtn: Button
    private lateinit var settingsGuardBtn: Button
    private lateinit var pauseSettingsGuardBtn: Button
    private lateinit var bedtimeToggleBtn: Button
    private lateinit var bedtimeStartBtn: Button
    private lateinit var bedtimeEndBtn: Button
    private lateinit var bedtimeStatusView: TextView
    private lateinit var accessibilityStatusBtn: Button
    private lateinit var screenShieldBtn: Button
    private lateinit var keywordInput: EditText
    private lateinit var keywordCountView: TextView

    private val ticker = Handler(Looper.getMainLooper())
    private val tickRunnable = object : Runnable {
        override fun run() {
            renderSlowUnlockSection()
            renderPauseSettingsGuardButton()
            renderBedtimeControls()
            ticker.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        p = UiStyle.palette(this)
        UiStyle.applyWindowChrome(this, p)

        val dp8 = UiStyle.dp(this, 8f)
        val dp10 = UiStyle.dp(this, 10f)
        val dp12 = UiStyle.dp(this, 12f)
        val dp16 = UiStyle.dp(this, 16f)

        // Sticky Header + Segmented Tabs
        val titleView = TextView(this).apply {
            text = getString(R.string.settings_title)
            textSize = 24f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val doneBtn = UiStyle.chipButton(this, getString(R.string.settings_done), p.primary, p.onPrimary).apply {
            setOnClickListener { finish() }
        }
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(titleView)
            addView(doneBtn)
        }

        val segmentRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(UiStyle.dp(this@SettingsActivity, 4f), UiStyle.dp(this@SettingsActivity, 4f), UiStyle.dp(this@SettingsActivity, 4f), UiStyle.dp(this@SettingsActivity, 4f))
            background = UiStyle.roundedBg(p.surfaceContainer, 20f, this@SettingsActivity, p.outline)
        }
        segmentTabs.clear()
        segmentTabs.add(buildSegmentTab(SettingsTab.GUARDS, R.drawable.ic_lock_24, getString(R.string.settings_tab_guards)))
        segmentTabs.add(buildSegmentTab(SettingsTab.LOCKS, R.drawable.ic_schedule_24, getString(R.string.settings_tab_locks)))
        segmentTabs.add(buildSegmentTab(SettingsTab.READING, R.drawable.ic_book_24, getString(R.string.settings_tab_reading)))
        segmentTabs.forEachIndexed { idx, seg ->
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            if (idx > 0) lp.marginStart = UiStyle.dp(this, 4f)
            segmentRow.addView(seg.container, lp)
        }

        val stickyTop = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.surface)
            addView(headerRow)
            addView(segmentRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp10
            })
        }
        UiStyle.applyHeaderInsets(stickyTop, leftDp = 20f, topDp = 12f, rightDp = 20f, bottomDp = 10f)

        // ==================== TAB 1: GUARDS ====================
        val safeTitle = cardTitle(getString(R.string.settings_safesearch_title))
        val safeSub = cardSub(getString(R.string.settings_safesearch_sub))
        safeSearchBtn = UiStyle.button(this, "", p.primaryContainer, p.onPrimaryContainer, radiusDp = 20f, heightDp = 44f).apply {
            setOnClickListener {
                val current = SetupPrefs.isSafeSearchEnabled(this@SettingsActivity)
                val next = !current
                if (ProtectionPolicy.isToggleLoosening(current, next)) {
                    SlowUnlockManager.requireSlowUnlockOrProceed(
                        activity = this@SettingsActivity,
                        p = p,
                        actionLabel = getString(R.string.slow_unlock_action_safesearch),
                        onStateChanged = { renderSlowUnlockSection() }
                    ) {
                        ChallengeDialog.confirm50CharCode(
                            activity = this@SettingsActivity,
                            p = p,
                            title = getString(R.string.settings_safesearch_loosen_title),
                            subtitle = getString(R.string.settings_safesearch_loosen_sub),
                            confirmLabel = getString(R.string.stop_confirm_yes),
                            cancelLabel = getString(R.string.settings_keep_on)
                        ) {
                            SetupPrefs.setSafeSearchEnabled(this@SettingsActivity, false)
                            renderSafeSearchToggle()
                            if (BlockVpnService.isRunning) BlockVpnService.reload(this@SettingsActivity)
                        }
                    }
                } else {
                    SetupPrefs.setSafeSearchEnabled(this@SettingsActivity, true)
                    renderSafeSearchToggle()
                    if (BlockVpnService.isRunning) BlockVpnService.reload(this@SettingsActivity)
                }
            }
        }
        val hostsNoteView = TextView(this).apply {
            text = getString(R.string.settings_hosts_note)
            textSize = 12f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp10, 0, 0)
        }
        val safeSearchCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(safeTitle)
            addView(safeSub)
            addView(safeSearchBtn)
            addView(hostsNoteView)
        }

        val shieldTitle = cardTitle(getString(R.string.settings_shield_title))
        val shieldSub = cardSub(getString(R.string.settings_shield_sub))
        accessibilityStatusBtn = UiStyle.button(this, "", p.secondaryContainer, p.onSecondaryContainer, radiusDp = 20f, heightDp = 44f).apply {
            setOnClickListener { openAccessibilityDisclosure() }
        }
        screenShieldBtn = UiStyle.button(this, "", p.primaryContainer, p.onPrimaryContainer, radiusDp = 20f, heightDp = 44f).apply {
            setOnClickListener {
                val current = SetupPrefs.isScreenShieldEnabled(this@SettingsActivity)
                val next = !current
                if (ProtectionPolicy.isToggleLoosening(current, next)) {
                    SlowUnlockManager.requireSlowUnlockOrProceed(
                        activity = this@SettingsActivity,
                        p = p,
                        actionLabel = getString(R.string.slow_unlock_action_shield),
                        onStateChanged = { renderSlowUnlockSection() }
                    ) {
                        ChallengeDialog.confirm50CharCode(
                            activity = this@SettingsActivity,
                            p = p,
                            title = getString(R.string.settings_shield_loosen_title),
                            subtitle = getString(R.string.settings_shield_loosen_sub),
                            confirmLabel = getString(R.string.stop_confirm_yes),
                            cancelLabel = getString(R.string.settings_keep_on)
                        ) {
                            SetupPrefs.setScreenShieldEnabled(this@SettingsActivity, false)
                            renderScreenShieldControls()
                        }
                    }
                } else {
                    SetupPrefs.setScreenShieldEnabled(this@SettingsActivity, true)
                    renderScreenShieldControls()
                }
            }
        }
        val xNote = TextView(this).apply {
            text = getString(R.string.settings_shield_note)
            textSize = 12f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp10, 0, dp10)
        }
        val kwTitle = TextView(this).apply {
            text = getString(R.string.settings_kw_title)
            textSize = 14f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(0, dp8 / 2, 0, dp8)
        }
        keywordInput = UiStyle.textField(this, getString(R.string.settings_kw_hint), p).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }
        val kwAddBtn = UiStyle.chipButton(this, getString(R.string.settings_kw_add), p.primary, p.onPrimary).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                val added = SetupPrefs.addPersonalKeyword(this@SettingsActivity, keywordInput.text.toString())
                if (added) {
                    keywordInput.setText("")
                    renderKeywordCount()
                    Toast.makeText(this@SettingsActivity, getString(R.string.settings_kw_saved), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@SettingsActivity, getString(R.string.settings_kw_too_short), Toast.LENGTH_SHORT).show()
                }
            }
        }
        val kwClearBtn = UiStyle.chipButton(
            this,
            getString(R.string.settings_kw_clear),
            p.surfaceContainerHigh,
            p.onSurfaceVariant,
            p.outline
        ).apply {
            setOnClickListener {
                val count = SetupPrefs.getPersonalKeywords(this@SettingsActivity).size
                if (count == 0) return@setOnClickListener
                SlowUnlockManager.requireSlowUnlockOrProceed(
                    activity = this@SettingsActivity,
                    p = p,
                    actionLabel = getString(R.string.slow_unlock_action_clear_kw),
                    onStateChanged = { renderSlowUnlockSection() }
                ) {
                    ChallengeDialog.confirm50CharCode(
                        activity = this@SettingsActivity,
                        p = p,
                        title = getString(R.string.settings_kw_clear_title),
                        subtitle = getString(R.string.settings_kw_clear_sub, count),
                        confirmLabel = getString(R.string.settings_kw_clear_yes),
                        cancelLabel = getString(R.string.settings_kw_clear_no)
                    ) {
                        SetupPrefs.clearPersonalKeywords(this@SettingsActivity)
                        renderKeywordCount()
                        Toast.makeText(this@SettingsActivity, getString(R.string.settings_kw_cleared), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        val kwBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(kwAddBtn)
            addView(
                kwClearBtn,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = dp8
                }
            )
        }
        keywordCountView = TextView(this).apply {
            textSize = 12f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, dp8, 0, 0)
        }
        val shieldCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(shieldTitle)
            addView(shieldSub)
            addView(accessibilityStatusBtn)
            addView(screenShieldBtn, topMarginParams(dp8))
            addView(xNote)
            addView(kwTitle)
            addView(keywordInput)
            addView(kwBtnRow, topMarginParams(dp8))
            addView(keywordCountView)
        }

        val morpheTitle = cardTitle(getString(R.string.settings_morphe_title))
        val morpheSub = cardSub(getString(R.string.settings_morphe_sub))
        val morpheGuideBtn = UiStyle.button(
            this,
            getString(R.string.settings_morphe_btn),
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 20f,
            strokeColor = p.outline,
            heightDp = 44f
        ).apply {
            setOnClickListener { showMorpheGuideDialog() }
        }
        val morpheCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(morpheTitle)
            addView(morpheSub)
            addView(morpheGuideBtn)
        }

        guardsPane = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(safeSearchCard)
            addView(shieldCard, topMarginParams(dp12))
            addView(morpheCard, topMarginParams(dp12))
        }

        // ==================== TAB 2: LOCKS ====================
        val slowTitle = cardTitle(getString(R.string.slow_unlock_title))
        val slowSub = cardSub(getString(R.string.slow_unlock_sub))
        slowUnlockButtonsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        slowUnlockStatusView = TextView(this).apply {
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp10, 0, dp8)
        }
        slowUnlockCancelBtn = UiStyle.button(
            this,
            getString(R.string.slow_unlock_cancel),
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 20f,
            strokeColor = p.outline,
            heightDp = 42f
        ).apply {
            visibility = View.GONE
            setOnClickListener {
                SlowUnlockManager.cancelUnlock(this@SettingsActivity)
                Toast.makeText(
                    this@SettingsActivity,
                    getString(R.string.slow_unlock_cancelled_toast),
                    Toast.LENGTH_SHORT
                ).show()
                renderSlowUnlockSection()
            }
        }
        val slowUnlockCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(slowTitle)
            addView(slowSub)
            addView(slowUnlockButtonsContainer)
            addView(slowUnlockStatusView)
            addView(slowUnlockCancelBtn)
        }

        val bedtimeTitle = cardTitle(getString(R.string.settings_bedtime_title))
        val bedtimeSub = cardSub(getString(R.string.settings_bedtime_sub))
        bedtimeToggleBtn = UiStyle.button(this, "", p.primaryContainer, p.onPrimaryContainer, radiusDp = 20f, heightDp = 44f).apply {
            setOnClickListener { onToggleBedtime() }
        }
        bedtimeStartBtn = UiStyle.chipButton(this, "", p.surfaceContainerHigh, p.onSurface, p.outline).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { pickBedtimeMinute(isStart = true) }
        }
        bedtimeEndBtn = UiStyle.chipButton(this, "", p.surfaceContainerHigh, p.onSurface, p.outline).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp8
            }
            setOnClickListener { pickBedtimeMinute(isStart = false) }
        }
        val bedtimeTimeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(bedtimeStartBtn)
            addView(bedtimeEndBtn)
        }
        bedtimeStatusView = TextView(this).apply {
            textSize = 12f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp10, 0, 0)
        }
        val bedtimeCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(bedtimeTitle)
            addView(bedtimeSub)
            addView(bedtimeToggleBtn)
            addView(bedtimeTimeRow, topMarginParams(dp8))
            addView(bedtimeStatusView)
        }

        val bypassTitle = cardTitle(getString(R.string.settings_bypass_title))
        val bypassSub = cardSub(getString(R.string.settings_bypass_sub))
        val newAppsLabel = TextView(this).apply {
            text = getString(R.string.settings_new_apps_label)
            textSize = 13f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(0, 0, 0, dp8)
        }
        newAppModeButtonsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        guardVpnAppsBtn = UiStyle.button(this, "", p.primaryContainer, p.onPrimaryContainer, radiusDp = 20f, heightDp = 44f).apply {
            setOnClickListener { onToggleVpnGuard() }
        }
        blockProxiesBtn = UiStyle.button(this, "", p.primaryContainer, p.onPrimaryContainer, radiusDp = 20f, heightDp = 44f).apply {
            setOnClickListener { onToggleBlockProxies() }
        }
        settingsGuardBtn = UiStyle.button(this, "", p.primaryContainer, p.onPrimaryContainer, radiusDp = 20f, heightDp = 44f).apply {
            setOnClickListener { onToggleSettingsGuard() }
        }
        pauseSettingsGuardBtn = UiStyle.button(
            this,
            "",
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 20f,
            strokeColor = p.outline,
            heightDp = 42f
        ).apply {
            setOnClickListener { onPauseSettingsGuardClicked() }
        }
        val tamperNote = TextView(this).apply {
            text = getString(R.string.settings_tamper_guard_note)
            textSize = 12f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp10, 0, 0)
        }
        val bypassCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(bypassTitle)
            addView(bypassSub)
            addView(newAppsLabel)
            addView(newAppModeButtonsContainer)
            addView(guardVpnAppsBtn, topMarginParams(dp8))
            addView(blockProxiesBtn, topMarginParams(dp8))
            addView(settingsGuardBtn, topMarginParams(dp8))
            addView(pauseSettingsGuardBtn, topMarginParams(dp8))
            addView(tamperNote)
        }

        val guardTitle = cardTitle(getString(R.string.uninstall_guard_title))
        val guardSub = cardSub(getString(R.string.uninstall_guard_sub))
        uninstallGuardBtn = UiStyle.button(this, "", p.primaryContainer, p.onPrimaryContainer, radiusDp = 20f, heightDp = 44f).apply {
            setOnClickListener { onUninstallGuardClicked() }
        }
        val uninstallGuardCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(guardTitle)
            addView(guardSub)
            addView(uninstallGuardBtn)
        }

        locksPane = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            addView(slowUnlockCard)
            addView(bedtimeCard, topMarginParams(dp12))
            addView(bypassCard, topMarginParams(dp12))
            addView(uninstallGuardCard, topMarginParams(dp12))
        }

        // ==================== TAB 3: READING ====================
        val langTitle = cardTitle(getString(R.string.settings_languages_title))
        val langSub = cardSub(getString(R.string.settings_languages_sub))
        languagesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val languagesCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(langTitle)
            addView(langSub)
            addView(languagesContainer)
        }

        val readingTitle = cardTitle(getString(R.string.settings_reading_title))
        val readingSub = cardSub(getString(R.string.settings_reading_sub))
        categoriesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val readingCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(readingTitle)
            addView(readingSub)
            addView(categoriesContainer)
        }

        val quranTitle = cardTitle(getString(R.string.settings_quran_title))
        val quranSub = cardSub(getString(R.string.settings_quran_sub))
        quranArabicBtn = UiStyle.button(this, "", p.primaryContainer, p.onPrimaryContainer, radiusDp = 20f, heightDp = 44f).apply {
            setOnClickListener {
                val next = !SetupPrefs.isQuranArabicDefault(this@SettingsActivity)
                SetupPrefs.setQuranArabicDefault(this@SettingsActivity, next)
                renderQuranToggle()
            }
        }
        val quranCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(quranTitle)
            addView(quranSub)
            addView(quranArabicBtn)
        }

        val gameTitle = cardTitle(getString(R.string.settings_game_title))
        val gameSub = cardSub(getString(R.string.settings_game_sub))
        gameToggleBtn = UiStyle.button(this, "", p.secondaryContainer, p.onSecondaryContainer, radiusDp = 20f, heightDp = 44f).apply {
            setOnClickListener {
                val next = !SetupPrefs.isGameEnabled(this@SettingsActivity)
                SetupPrefs.setGameEnabled(this@SettingsActivity, next)
                renderGameToggle()
            }
        }
        val gameCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(gameTitle)
            addView(gameSub)
            addView(gameToggleBtn)
        }

        val privacyTitle = cardTitle(getString(R.string.settings_privacy_title))
        val privacySub = cardSub(getString(R.string.settings_privacy_sub))
        val setupBtn = UiStyle.button(
            this,
            getString(R.string.settings_setup_btn),
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 20f,
            strokeColor = p.outline,
            heightDp = 44f
        ).apply {
            setOnClickListener {
                startActivity(Intent(this@SettingsActivity, SetupActivity::class.java))
            }
        }
        val privacyCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(privacyTitle)
            addView(privacySub)
            addView(setupBtn)
        }

        readingPane = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            addView(languagesCard)
            addView(readingCard, topMarginParams(dp12))
            addView(quranCard, topMarginParams(dp12))
            addView(gameCard, topMarginParams(dp12))
            addView(privacyCard, topMarginParams(dp12))
        }

        val bodyStack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(guardsPane)
            addView(locksPane)
            addView(readingPane)
        }
        UiStyle.applyBottomNavInsets(bodyStack, leftDp = 16f, topDp = 8f, rightDp = 16f, bottomDp = 24f)

        contentScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            setBackgroundColor(p.surface)
            addView(bodyStack)
        }

        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.surface)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT)
            addView(stickyTop)
            addView(contentScroll)
        }
        setContentView(shell)

        val requested = intent.getStringExtra(EXTRA_TAB)
        val initialTab = when (requested) {
            TAB_LOCKS -> SettingsTab.LOCKS
            TAB_READING -> SettingsTab.READING
            else -> SettingsTab.GUARDS
        }
        selectTab(initialTab, scrollToTop = false)
    }

    private fun topMarginParams(topPx: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = topPx
        }

    private fun cardTitle(textValue: String): TextView = TextView(this).apply {
        text = textValue
        textSize = 17f
        setTextColor(p.onSurface)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun cardSub(textValue: String): TextView = TextView(this).apply {
        text = textValue
        textSize = 13f
        setTextColor(p.onSurfaceVariant)
        setLineSpacing(0f, 1.25f)
        setPadding(0, UiStyle.dp(this@SettingsActivity, 4f), 0, UiStyle.dp(this@SettingsActivity, 10f))
    }

    private fun buildSegmentTab(tab: SettingsTab, iconRes: Int, title: String): SegTabViews {
        val dp6 = UiStyle.dp(this, 6f)
        val dp10 = UiStyle.dp(this, 10f)
        val icon = UiStyle.iconView(this, iconRes, p.onSurfaceVariant, sizeDp = 16f)
        val label = TextView(this).apply {
            text = title
            textSize = 13f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp6
            }
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp10, dp10, dp10, dp10)
            addView(icon)
            addView(label)
            setOnClickListener { selectTab(tab, scrollToTop = true) }
        }
        return SegTabViews(tab, container, icon, label)
    }

    private fun selectTab(tab: SettingsTab, scrollToTop: Boolean) {
        currentTab = tab
        guardsPane.visibility = if (tab == SettingsTab.GUARDS) View.VISIBLE else View.GONE
        locksPane.visibility = if (tab == SettingsTab.LOCKS) View.VISIBLE else View.GONE
        readingPane.visibility = if (tab == SettingsTab.READING) View.VISIBLE else View.GONE

        for (seg in segmentTabs) {
            val active = seg.tab == tab
            seg.container.background = if (active) {
                UiStyle.roundedBg(p.primaryContainer, 16f, this)
            } else {
                null
            }
            val fg = if (active) p.onPrimaryContainer else p.onSurfaceVariant
            seg.icon.imageTintList = ColorStateList.valueOf(fg)
            seg.label.setTextColor(fg)
            seg.label.typeface = Typeface.create(
                if (active) "sans-serif-medium" else "sans-serif",
                Typeface.NORMAL
            )
        }
        if (scrollToTop) {
            contentScroll.post { contentScroll.scrollTo(0, 0) }
        }
    }

    override fun onResume() {
        super.onResume()
        renderSafeSearchToggle()
        renderSlowUnlockSection()
        renderUninstallGuardButton()
        renderBypassProtectionControls()
        renderBedtimeControls()
        renderScreenShieldControls()
        renderKeywordCount()
        renderLanguages()
        renderQuranToggle()
        renderCategories()
        renderGameToggle()
        ticker.removeCallbacks(tickRunnable)
        ticker.post(tickRunnable)
    }

    override fun onPause() {
        super.onPause()
        ticker.removeCallbacks(tickRunnable)
    }

    private fun renderSlowUnlockSection() {
        val state = SlowUnlockManager.getState(this)
        slowUnlockButtonsContainer.removeAllViews()
        val gap = UiStyle.dp(this, 6f)
        val options = listOf(
            SlowUnlockDuration.OFF to getString(R.string.slow_unlock_off).substringBefore(" ("),
            SlowUnlockDuration.HOURS_24 to "${SlowUnlockDuration.HOURS_24.hours}h",
            SlowUnlockDuration.HOURS_48 to "${SlowUnlockDuration.HOURS_48.hours}h"
        )
        options.forEachIndexed { idx, (option, label) ->
            val active = option == state.duration
            val fill = if (active) p.primaryContainer else p.surfaceContainerHigh
            val fg = if (active) p.onPrimaryContainer else p.onSurfaceVariant
            val stroke = if (active) null else p.outline
            val btn = UiStyle.chipButton(this, label, fill, fg, stroke).apply {
                setOnClickListener {
                    if (option == state.duration) return@setOnClickListener
                    if (SlowUnlockPolicy.isWeakeningDuration(state.duration, option)) {
                        SlowUnlockManager.requireSlowUnlockOrProceed(
                            activity = this@SettingsActivity,
                            p = p,
                            actionLabel = getString(R.string.slow_unlock_loosen_action),
                            onStateChanged = { renderSlowUnlockSection() }
                        ) {
                            ChallengeDialog.confirm50CharCode(
                                activity = this@SettingsActivity,
                                p = p,
                                title = getString(R.string.slow_unlock_title),
                                subtitle = getString(R.string.mode_loosen_subtitle, "${state.duration.hours}h", label),
                                confirmLabel = getString(R.string.mode_loosen_confirm),
                                cancelLabel = getString(R.string.slow_unlock_keep_locked)
                            ) {
                                SlowUnlockManager.setDuration(this@SettingsActivity, option)
                                renderSlowUnlockSection()
                            }
                        }
                    } else {
                        SlowUnlockManager.setDuration(this@SettingsActivity, option)
                        renderSlowUnlockSection()
                    }
                }
            }
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            if (idx > 0) lp.marginStart = gap
            slowUnlockButtonsContainer.addView(btn, lp)
        }

        when (state.status) {
            SlowUnlockStatus.DISABLED -> {
                slowUnlockStatusView.text = getString(R.string.slow_unlock_status_off)
                slowUnlockCancelBtn.visibility = View.GONE
            }
            SlowUnlockStatus.LOCKED,
            SlowUnlockStatus.EXPIRED -> {
                slowUnlockStatusView.text = getString(R.string.slow_unlock_status_locked, state.duration.hours)
                slowUnlockCancelBtn.visibility = View.GONE
            }
            SlowUnlockStatus.WAITING -> {
                slowUnlockStatusView.text = getString(
                    R.string.slow_unlock_status_waiting,
                    SlowUnlockPolicy.formatDurationExact(state.remainingWaitMillis)
                )
                slowUnlockCancelBtn.text = getString(R.string.slow_unlock_cancel)
                slowUnlockCancelBtn.visibility = View.VISIBLE
            }
            SlowUnlockStatus.READY -> {
                slowUnlockStatusView.text = getString(
                    R.string.slow_unlock_status_ready,
                    SlowUnlockPolicy.formatDurationExact(state.remainingWindowMillis)
                )
                slowUnlockCancelBtn.text = getString(R.string.slow_unlock_lock_now)
                slowUnlockCancelBtn.visibility = View.VISIBLE
            }
        }
    }

    private fun renderUninstallGuardButton() {
        val active = UninstallGuard.isActive(this)
        renderToggleButtonStyle(
            btn = uninstallGuardBtn,
            enabled = active,
            onText = getString(R.string.uninstall_guard_on),
            offText = getString(R.string.uninstall_guard_off)
        )
    }

    private fun onUninstallGuardClicked() {
        if (!UninstallGuard.isActive(this)) {
            UninstallGuard.showAndroidLimitsDialog(this, p) {
                try {
                    startActivity(UninstallGuard.buildActivateIntent(this))
                } catch (_: Exception) {
                    Toast.makeText(this, getString(R.string.uninstall_guard_unavailable_toast), Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            SlowUnlockManager.requireSlowUnlockOrProceed(
                activity = this,
                p = p,
                actionLabel = getString(R.string.slow_unlock_action_admin_off),
                onStateChanged = { renderSlowUnlockSection() }
            ) {
                ChallengeDialog.confirm50CharCode(
                    activity = this,
                    p = p,
                    title = getString(R.string.uninstall_guard_disable_title),
                    subtitle = getString(R.string.uninstall_guard_disable_sub),
                    confirmLabel = getString(R.string.stop_confirm_yes),
                    cancelLabel = getString(R.string.settings_keep_on)
                ) {
                    UninstallGuard.deactivate(this)
                    renderUninstallGuardButton()
                    Toast.makeText(this, getString(R.string.uninstall_guard_disabled_toast), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun renderBypassProtectionControls() {
        renderNewAppLockModes()
        renderToggleButtonStyle(
            btn = guardVpnAppsBtn,
            enabled = SetupPrefs.isGuardVpnAppsEnabled(this),
            onText = getString(R.string.settings_vpn_guard_on),
            offText = getString(R.string.settings_vpn_guard_off)
        )
        renderToggleButtonStyle(
            btn = blockProxiesBtn,
            enabled = SetupPrefs.isBlockWebProxiesEnabled(this),
            onText = getString(R.string.settings_proxy_guard_on),
            offText = getString(R.string.settings_proxy_guard_off)
        )
        renderToggleButtonStyle(
            btn = settingsGuardBtn,
            enabled = SetupPrefs.isSettingsGuardEnabled(this),
            onText = getString(R.string.settings_tamper_guard_on),
            offText = getString(R.string.settings_tamper_guard_off)
        )
        renderPauseSettingsGuardButton()
    }

    private fun renderNewAppLockModes() {
        val current = SetupPrefs.getNewAppLockMode(this)
        newAppModeButtonsContainer.removeAllViews()
        val gap = UiStyle.dp(this, 6f)
        val options = listOf(
            AppMode.BLOCK to getString(R.string.mode_block),
            AppMode.DELAY to getString(R.string.mode_delay),
            AppMode.ALLOW to getString(R.string.mode_allow)
        )
        options.forEachIndexed { idx, (mode, label) ->
            val active = mode == current
            val fill = if (active) p.primaryContainer else p.surfaceContainerHigh
            val fg = if (active) p.onPrimaryContainer else p.onSurfaceVariant
            val stroke = if (active) null else p.outline
            val btn = UiStyle.chipButton(this, label, fill, fg, stroke).apply {
                setOnClickListener {
                    if (mode == current) return@setOnClickListener
                    if (ProtectionPolicy.isLoosening(current, mode)) {
                        SlowUnlockManager.requireSlowUnlockOrProceed(
                            activity = this@SettingsActivity,
                            p = p,
                            actionLabel = getString(R.string.slow_unlock_action_new_apps),
                            onStateChanged = { renderSlowUnlockSection() }
                        ) {
                            ChallengeDialog.confirm50CharCode(
                                activity = this@SettingsActivity,
                                p = p,
                                title = getString(R.string.settings_new_apps_loosen_title),
                                subtitle = getString(R.string.mode_loosen_subtitle, current.name, mode.name),
                                confirmLabel = getString(R.string.mode_loosen_confirm),
                                cancelLabel = getString(R.string.settings_keep_on)
                            ) {
                                SetupPrefs.setNewAppLockMode(this@SettingsActivity, mode)
                                renderNewAppLockModes()
                            }
                        }
                    } else {
                        SetupPrefs.setNewAppLockMode(this@SettingsActivity, mode)
                        renderNewAppLockModes()
                    }
                }
            }
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            if (idx > 0) lp.marginStart = gap
            newAppModeButtonsContainer.addView(btn, lp)
        }
    }

    private fun onToggleVpnGuard() {
        val current = SetupPrefs.isGuardVpnAppsEnabled(this)
        val next = !current
        if (ProtectionPolicy.isToggleLoosening(current, next)) {
            SlowUnlockManager.requireSlowUnlockOrProceed(
                activity = this,
                p = p,
                actionLabel = getString(R.string.slow_unlock_action_vpn_guard),
                onStateChanged = { renderSlowUnlockSection() }
            ) {
                ChallengeDialog.confirm50CharCode(
                    activity = this,
                    p = p,
                    title = getString(R.string.settings_vpn_guard_loosen_title),
                    subtitle = getString(R.string.settings_vpn_guard_loosen_sub),
                    confirmLabel = getString(R.string.stop_confirm_yes),
                    cancelLabel = getString(R.string.settings_keep_on)
                ) {
                    SetupPrefs.setGuardVpnAppsEnabled(this, false)
                    AppBlockerEngine.syncServices(this)
                    renderBypassProtectionControls()
                }
            }
        } else {
            SetupPrefs.setGuardVpnAppsEnabled(this, true)
            AppBlockerEngine.syncServices(this)
            renderBypassProtectionControls()
        }
    }

    private fun onToggleBlockProxies() {
        val current = SetupPrefs.isBlockWebProxiesEnabled(this)
        val next = !current
        if (ProtectionPolicy.isToggleLoosening(current, next)) {
            SlowUnlockManager.requireSlowUnlockOrProceed(
                activity = this,
                p = p,
                actionLabel = getString(R.string.slow_unlock_action_proxy_guard),
                onStateChanged = { renderSlowUnlockSection() }
            ) {
                ChallengeDialog.confirm50CharCode(
                    activity = this,
                    p = p,
                    title = getString(R.string.settings_proxy_guard_loosen_title),
                    subtitle = getString(R.string.settings_proxy_guard_loosen_sub),
                    confirmLabel = getString(R.string.stop_confirm_yes),
                    cancelLabel = getString(R.string.settings_keep_on)
                ) {
                    SetupPrefs.setBlockWebProxiesEnabled(this, false)
                    if (BlockVpnService.isRunning) BlockVpnService.reload(this)
                    renderBypassProtectionControls()
                }
            }
        } else {
            SetupPrefs.setBlockWebProxiesEnabled(this, true)
            if (BlockVpnService.isRunning) BlockVpnService.reload(this)
            renderBypassProtectionControls()
        }
    }

    private fun onToggleSettingsGuard() {
        val current = SetupPrefs.isSettingsGuardEnabled(this)
        val next = !current
        if (ProtectionPolicy.isToggleLoosening(current, next)) {
            SlowUnlockManager.requireSlowUnlockOrProceed(
                activity = this,
                p = p,
                actionLabel = getString(R.string.slow_unlock_action_settings_guard),
                onStateChanged = { renderSlowUnlockSection() }
            ) {
                ChallengeDialog.confirm50CharCode(
                    activity = this,
                    p = p,
                    title = getString(R.string.settings_tamper_guard_loosen_title),
                    subtitle = getString(R.string.settings_tamper_guard_loosen_sub),
                    confirmLabel = getString(R.string.stop_confirm_yes),
                    cancelLabel = getString(R.string.settings_keep_on)
                ) {
                    SetupPrefs.setSettingsGuardEnabled(this, false)
                    renderBypassProtectionControls()
                }
            }
        } else {
            SetupPrefs.setSettingsGuardEnabled(this, true)
            renderBypassProtectionControls()
        }
    }

    private fun renderPauseSettingsGuardButton() {
        val guardOn = SetupPrefs.isSettingsGuardEnabled(this)
        if (!guardOn) {
            pauseSettingsGuardBtn.visibility = View.GONE
            return
        }
        pauseSettingsGuardBtn.visibility = View.VISIBLE
        val rem = SetupPrefs.getSettingsMaintenanceRemainingMillis(this)
        if (rem > 0L) {
            pauseSettingsGuardBtn.text = getString(
                R.string.settings_tamper_pause_active,
                SlowUnlockPolicy.formatDurationExact(rem)
            )
            pauseSettingsGuardBtn.background = UiStyle.rippleBg(p.tertiaryContainer, (p.onTertiaryContainer and 0x33FFFFFF), 20f, this)
            pauseSettingsGuardBtn.setTextColor(p.onTertiaryContainer)
        } else {
            pauseSettingsGuardBtn.text = getString(R.string.settings_tamper_pause_btn)
            pauseSettingsGuardBtn.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurface and 0x33FFFFFF), 20f, this, p.outline)
            pauseSettingsGuardBtn.setTextColor(p.onSurface)
        }
    }

    private fun onPauseSettingsGuardClicked() {
        if (SetupPrefs.isSettingsMaintenancePauseActive(this)) {
            SetupPrefs.clearSettingsMaintenancePause(this)
            Toast.makeText(this, getString(R.string.settings_tamper_pause_locked), Toast.LENGTH_SHORT).show()
            renderPauseSettingsGuardButton()
            return
        }
        SlowUnlockManager.requireSlowUnlockOrProceed(
            activity = this,
            p = p,
            actionLabel = getString(R.string.slow_unlock_action_settings_pause),
            onStateChanged = { renderSlowUnlockSection() }
        ) {
            ChallengeDialog.confirm50CharCode(
                activity = this,
                p = p,
                title = getString(R.string.settings_tamper_pause_title),
                subtitle = getString(R.string.settings_tamper_pause_sub),
                confirmLabel = getString(R.string.settings_tamper_pause_confirm),
                cancelLabel = getString(R.string.settings_keep_on)
            ) {
                SetupPrefs.grantSettingsMaintenancePause(this)
                Toast.makeText(this, getString(R.string.settings_tamper_pause_started), Toast.LENGTH_SHORT).show()
                renderPauseSettingsGuardButton()
            }
        }
    }

    private fun renderBedtimeControls() {
        val enabled = SetupPrefs.isBedtimeEnabled(this)
        val startMin = SetupPrefs.getBedtimeStartMinute(this)
        val endMin = SetupPrefs.getBedtimeEndMinute(this)
        val startLabel = BedtimePolicy.formatMinutesOfDay(startMin)
        val endLabel = BedtimePolicy.formatMinutesOfDay(endMin)
        renderToggleButtonStyle(
            btn = bedtimeToggleBtn,
            enabled = enabled,
            onText = getString(R.string.settings_bedtime_on),
            offText = getString(R.string.settings_bedtime_off)
        )
        bedtimeStartBtn.text = getString(R.string.settings_bedtime_start, startLabel)
        bedtimeEndBtn.text = getString(R.string.settings_bedtime_end, endLabel)
        bedtimeStatusView.text = if (enabled) {
            val activeNow = SetupPrefs.isBedtimeActiveNow(this)
            getString(
                R.string.settings_bedtime_status_on,
                startLabel,
                endLabel,
                getString(if (activeNow) R.string.settings_bedtime_yes else R.string.settings_bedtime_no)
            )
        } else {
            getString(R.string.settings_bedtime_status_off)
        }
    }

    private fun onToggleBedtime() {
        val current = SetupPrefs.isBedtimeEnabled(this)
        val next = !current
        if (ProtectionPolicy.isToggleLoosening(current, next)) {
            SlowUnlockManager.requireSlowUnlockOrProceed(
                activity = this,
                p = p,
                actionLabel = getString(R.string.slow_unlock_action_bedtime),
                onStateChanged = { renderSlowUnlockSection() }
            ) {
                ChallengeDialog.confirm50CharCode(
                    activity = this,
                    p = p,
                    title = getString(R.string.settings_bedtime_loosen_title),
                    subtitle = getString(R.string.settings_bedtime_loosen_sub),
                    confirmLabel = getString(R.string.stop_confirm_yes),
                    cancelLabel = getString(R.string.settings_keep_on)
                ) {
                    SetupPrefs.setBedtimeEnabled(this, false)
                    if (BlockVpnService.isRunning) BlockVpnService.reload(this)
                    AppBlockerEngine.syncServices(this)
                    renderBedtimeControls()
                }
            }
        } else {
            SetupPrefs.setBedtimeEnabled(this, true)
            if (BlockVpnService.isRunning) BlockVpnService.reload(this)
            AppBlockerEngine.syncServices(this)
            renderBedtimeControls()
        }
    }

    private fun pickBedtimeMinute(isStart: Boolean) {
        val oldStart = SetupPrefs.getBedtimeStartMinute(this)
        val oldEnd = SetupPrefs.getBedtimeEndMinute(this)
        val initial = if (isStart) oldStart else oldEnd
        TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                val chosen = hourOfDay * 60 + minute
                val newStart = if (isStart) chosen else oldStart
                val newEnd = if (isStart) oldEnd else chosen
                val enabled = SetupPrefs.isBedtimeEnabled(this)
                if (BedtimePolicy.isWeakeningChange(enabled, enabled, oldStart, oldEnd, newStart, newEnd)) {
                    SlowUnlockManager.requireSlowUnlockOrProceed(
                        activity = this,
                        p = p,
                        actionLabel = getString(R.string.slow_unlock_action_bedtime),
                        onStateChanged = { renderSlowUnlockSection() }
                    ) {
                        ChallengeDialog.confirm50CharCode(
                            activity = this,
                            p = p,
                            title = getString(R.string.settings_bedtime_loosen_title),
                            subtitle = getString(R.string.settings_bedtime_loosen_sub),
                            confirmLabel = getString(R.string.mode_loosen_confirm),
                            cancelLabel = getString(R.string.settings_keep_on)
                        ) {
                            SetupPrefs.setBedtimeWindow(this, newStart, newEnd)
                            if (BlockVpnService.isRunning) BlockVpnService.reload(this)
                            AppBlockerEngine.syncServices(this)
                            renderBedtimeControls()
                        }
                    }
                } else {
                    SetupPrefs.setBedtimeWindow(this, newStart, newEnd)
                    if (BlockVpnService.isRunning) BlockVpnService.reload(this)
                    AppBlockerEngine.syncServices(this)
                    renderBedtimeControls()
                }
            },
            initial / 60,
            initial % 60,
            DateFormat.is24HourFormat(this)
        ).show()
    }

    private fun renderToggleButtonStyle(btn: Button, enabled: Boolean, onText: String, offText: String) {
        if (enabled) {
            btn.text = onText
            btn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 20f, this)
            btn.setTextColor(p.onPrimaryContainer)
        } else {
            btn.text = offText
            btn.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurfaceVariant and 0x33FFFFFF), 20f, this, p.outline)
            btn.setTextColor(p.onSurfaceVariant)
        }
    }

    private fun renderSafeSearchToggle() {
        renderToggleButtonStyle(
            btn = safeSearchBtn,
            enabled = SetupPrefs.isSafeSearchEnabled(this),
            onText = getString(R.string.settings_safesearch_on),
            offText = getString(R.string.settings_safesearch_off)
        )
    }

    private fun renderScreenShieldControls() {
        val permGranted = SetupPrefs.isAccessibilityServiceEnabled(this)
        if (permGranted) {
            accessibilityStatusBtn.text = getString(R.string.settings_accessibility_active)
            accessibilityStatusBtn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 20f, this)
            accessibilityStatusBtn.setTextColor(p.onPrimaryContainer)
        } else {
            accessibilityStatusBtn.text = getString(R.string.settings_accessibility_enable)
            accessibilityStatusBtn.background = UiStyle.rippleBg(p.tertiaryContainer, (p.onTertiaryContainer and 0x33FFFFFF), 20f, this)
            accessibilityStatusBtn.setTextColor(p.onTertiaryContainer)
        }

        renderToggleButtonStyle(
            btn = screenShieldBtn,
            enabled = SetupPrefs.isScreenShieldEnabled(this),
            onText = getString(R.string.settings_shield_toggle_on),
            offText = getString(R.string.settings_shield_toggle_off)
        )
    }

    private fun renderKeywordCount() {
        val count = SetupPrefs.getPersonalKeywords(this).size
        keywordCountView.text = when (count) {
            0 -> getString(R.string.settings_kw_count_zero)
            1 -> getString(R.string.settings_kw_count_one)
            else -> getString(R.string.settings_kw_count_many, count)
        }
    }

    private fun openAccessibilityDisclosure() {
        startActivity(Intent(this, AccessibilityDisclosureActivity::class.java))
    }

    private fun showMorpheGuideDialog() {
        val dp12 = UiStyle.dp(this, 12f)
        val dp16 = UiStyle.dp(this, 16f)
        val titleView = TextView(this).apply {
            text = getString(R.string.settings_morphe_dialog_title)
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val bodyView = TextView(this).apply {
            text = getString(R.string.settings_morphe_dialog_body)
            textSize = 14f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.35f)
            setPadding(0, dp12 / 2, 0, dp16)
        }
        val holder = arrayOfNulls<AlertDialog>(1)
        val closeBtn = UiStyle.button(this, getString(R.string.settings_got_it), p.primary, p.onPrimary, radiusDp = 22f, heightDp = 46f).apply {
            setOnClickListener { holder[0]?.dismiss() }
        }
        val card = UiStyle.card(this, p.surfaceContainerHigh, radiusDp = 28f, paddingDp = 24f).apply {
            addView(titleView)
            addView(bodyView)
            addView(closeBtn)
        }
        val dialog = AlertDialog.Builder(this).setView(card).create()
        holder[0] = dialog
        dialog.window?.setBackgroundDrawable(UiStyle.roundedBg(p.surfaceContainerHigh, 28f, this))
        dialog.show()
    }

    private fun renderLanguages() {
        languagesContainer.removeAllViews()
        val selected = SetupPrefs.getSelectedLanguages(this)
        renderTwoColumnChips(
            container = languagesContainer,
            items = SetupPrefs.allLanguages,
            isSelected = { code -> code in selected },
            onToggle = { code ->
                val next = SetupPrefs.getSelectedLanguages(this).toMutableSet()
                if (code in next) {
                    if (next.size == 1) {
                        Toast.makeText(this, getString(R.string.settings_languages_min), Toast.LENGTH_SHORT).show()
                        return@renderTwoColumnChips
                    }
                    next.remove(code)
                } else {
                    next.add(code)
                }
                SetupPrefs.setSelectedLanguages(this, next)
                renderLanguages()
            }
        )
    }

    private fun renderQuranToggle() {
        renderToggleButtonStyle(
            btn = quranArabicBtn,
            enabled = SetupPrefs.isQuranArabicDefault(this),
            onText = getString(R.string.settings_quran_on),
            offText = getString(R.string.settings_quran_off)
        )
    }

    private fun renderCategories() {
        categoriesContainer.removeAllViews()
        val selected = SetupPrefs.getSelectedCategories(this)
        renderTwoColumnChips(
            container = categoriesContainer,
            items = SetupPrefs.allCategories,
            isSelected = { key -> key in selected },
            onToggle = { key ->
                val next = SetupPrefs.getSelectedCategories(this).toMutableSet()
                if (key in next) {
                    if (next.size == 1) {
                        Toast.makeText(this, getString(R.string.settings_reading_min), Toast.LENGTH_SHORT).show()
                        return@renderTwoColumnChips
                    }
                    next.remove(key)
                } else {
                    next.add(key)
                }
                SetupPrefs.setSelectedCategories(this, next)
                renderCategories()
            }
        )
    }

    private fun renderTwoColumnChips(
        container: LinearLayout,
        items: List<Pair<String, String>>,
        isSelected: (String) -> Boolean,
        onToggle: (String) -> Unit
    ) {
        val gap = UiStyle.dp(this, 8f)
        val pairs = items.chunked(2)
        pairs.forEachIndexed { rowIdx, pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            for ((colIdx, entry) in pair.withIndex()) {
                val (key, label) = entry
                val active = isSelected(key)
                val btn = UiStyle.chipButton(
                    context = this,
                    label = if (active) "✓ $label" else label,
                    fillColor = if (active) p.primaryContainer else p.surfaceContainerHigh,
                    textColor = if (active) p.onPrimaryContainer else p.onSurfaceVariant,
                    strokeColor = if (active) null else p.outline
                ).apply {
                    setOnClickListener { onToggle(key) }
                }
                val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                if (colIdx > 0) lp.marginStart = gap
                row.addView(btn, lp)
            }
            if (pair.size == 1) {
                val spacer = View(this)
                val lp = LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = gap }
                row.addView(spacer, lp)
            }
            val rowLp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            if (rowIdx > 0) rowLp.topMargin = gap
            container.addView(row, rowLp)
        }
    }

    private fun renderGameToggle() {
        renderToggleButtonStyle(
            btn = gameToggleBtn,
            enabled = SetupPrefs.isGameEnabled(this),
            onText = getString(R.string.settings_game_on),
            offText = getString(R.string.settings_game_off)
        )
    }
}
