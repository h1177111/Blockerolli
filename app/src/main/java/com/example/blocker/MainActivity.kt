package com.example.blocker

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentCallbacks2
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.Uri
import android.net.VpnService
import android.util.LruCache
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private enum class MainTab { HOME, APPS, SITES }

    private lateinit var p: M3Palette
    private lateinit var contentScroll: ScrollView
    private lateinit var homePane: LinearLayout
    private lateinit var appsPane: LinearLayout
    private lateinit var sitesPane: LinearLayout
    private var currentTab: MainTab = MainTab.HOME

    private lateinit var statusBadge: TextView
    private lateinit var passage: TextView
    private lateinit var passageTranslation: TextView
    private lateinit var passageSource: TextView
    private lateinit var protectionButton: Button
    private lateinit var tempBlockCard: LinearLayout
    private lateinit var tempBlockTitleView: TextView
    private lateinit var tempBlockSubView: TextView
    private lateinit var tempBlockPrimaryBtn: Button
    private lateinit var tempBlockEndBtn: Button
    private lateinit var slowUnlockCard: LinearLayout
    private lateinit var slowUnlockStatusView: TextView
    private lateinit var slowUnlockCancelBtn: Button
    private lateinit var bedtimeCard: LinearLayout
    private lateinit var bedtimeBannerView: TextView
    private lateinit var settingsPauseCard: LinearLayout
    private lateinit var settingsPauseView: TextView
    private lateinit var batteryWarning: LinearLayout
    private lateinit var overlayWarning: LinearLayout
    private lateinit var usageWarning: LinearLayout
    private lateinit var appGuardWarning: LinearLayout

    // Apps tab
    private lateinit var appsSummaryView: TextView
    private lateinit var appSearchInput: EditText
    private lateinit var appSearchClearBtn: ImageButton
    private lateinit var appFilterRow: LinearLayout
    private lateinit var appRulesContainer: LinearLayout
    private var currentAppFilter: AppListFilter = AppListFilter.ALL
    private var allManagedApps: List<ManagedApp> = emptyList()
    private val appIconCache = LruCache<String, Drawable>(48)
    private val missingAppIcons = HashSet<String>()

    // Sites tab
    private lateinit var allowlistContainer: LinearLayout
    private lateinit var allowInput: EditText
    private lateinit var sitesSafeSearchView: TextView
    private lateinit var sitesProxyView: TextView
    private var hasPendingAllowlistEntry: Boolean = false

    // Bottom nav views
    private data class NavViews(
        val tab: MainTab,
        val root: LinearLayout,
        val pill: LinearLayout,
        val icon: ImageView,
        val label: TextView
    )
    private val navTabs = mutableListOf<NavViews>()

    private var lastRenderedActive: Boolean? = null
    private var lastStatusBadgeStyle: Int = -1 // 0 = off, 1 = active
    private var lastTempBlockUiMode: Int = -1 // 0 = idle, 1 = focus, 2 = apps
    private var cachedDnsStatus: DnsStatus? = null
    private var cachedDnsStatusAt: Long = 0L

    private val ticker = Handler(Looper.getMainLooper())
    private val tickRunnable = object : Runnable {
        override fun run() {
            if (currentTab == MainTab.SITES && hasPendingAllowlistEntry) {
                renderAllowlist()
            }
            renderProtectionState(allowDnsCache = true)
            if (currentTab == MainTab.HOME) {
                renderTempBlockCard()
                renderSlowUnlockCard()
                renderStage4Banners()
            }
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

        val dp4 = UiStyle.dp(this, 4f)
        val dp8 = UiStyle.dp(this, 8f)
        val dp10 = UiStyle.dp(this, 10f)
        val dp12 = UiStyle.dp(this, 12f)
        val dp16 = UiStyle.dp(this, 16f)

        // Sticky Header
        val titleView = TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 24f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        statusBadge = UiStyle.statusBadge(this, getString(R.string.status_protection_off), p.surfaceContainerHigh, p.onSurfaceVariant)
        val settingsIconBtn = UiStyle.iconButton(
            context = this,
            resId = R.drawable.ic_tune_24,
            fillColor = p.surfaceContainerHigh,
            iconTint = p.onSurface,
            contentDesc = getString(R.string.nav_settings_desc),
            sizeDp = 40f,
            strokeColor = p.outline
        ).apply {
            setOnClickListener { openSettings() }
        }
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(p.surface)
            addView(titleView)
            addView(statusBadge)
            addView(
                settingsIconBtn,
                LinearLayout.LayoutParams(UiStyle.dp(this@MainActivity, 40f), UiStyle.dp(this@MainActivity, 40f)).apply {
                    marginStart = dp8
                }
            )
        }
        UiStyle.applyHeaderInsets(headerRow, leftDp = 20f, topDp = 12f, rightDp = 20f, bottomDp = 10f)

        // ==================== HOME PANE ====================
        protectionButton = UiStyle.button(this, getString(R.string.btn_turn_protection_on), p.primary, p.onPrimary).apply {
            setOnClickListener {
                if (BlockVpnService.isRunning) confirmStop() else start()
            }
        }

        tempBlockTitleView = TextView(this).apply {
            textSize = 15f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        tempBlockSubView = TextView(this).apply {
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp4, 0, dp10)
        }
        tempBlockPrimaryBtn = UiStyle.chipButton(
            this,
            getString(R.string.temp_block_home_btn),
            p.secondaryContainer,
            p.onSecondaryContainer
        ).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { showTempBlockLauncherDialog() }
        }
        tempBlockEndBtn = UiStyle.chipButton(
            this,
            getString(R.string.temp_block_end_early_short),
            p.surface,
            p.onSurface,
            p.outline
        ).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp8
            }
            setOnClickListener { confirmEndFocusTempBlock() }
        }
        val tempBlockBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(tempBlockPrimaryBtn)
            addView(tempBlockEndBtn)
        }
        tempBlockCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 16f, strokeColor = p.outline).apply {
            addView(tempBlockTitleView)
            addView(tempBlockSubView)
            addView(tempBlockBtnRow)
        }

        slowUnlockStatusView = TextView(this).apply {
            textSize = 14f
            setTextColor(p.onSecondaryContainer)
            setPadding(0, 0, 0, dp10)
        }
        slowUnlockCancelBtn = UiStyle.button(
            this,
            getString(R.string.slow_unlock_cancel),
            p.surface,
            p.onSurface,
            radiusDp = 20f,
            heightDp = 42f
        ).apply {
            setOnClickListener {
                SlowUnlockManager.cancelUnlock(this@MainActivity)
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.slow_unlock_cancelled_toast),
                    Toast.LENGTH_SHORT
                ).show()
                renderSlowUnlockCard()
            }
        }
        slowUnlockCard = UiStyle.card(this, p.secondaryContainer, radiusDp = 22f, paddingDp = 16f).apply {
            visibility = View.GONE
            addView(slowUnlockStatusView)
            addView(slowUnlockCancelBtn)
        }

        bedtimeBannerView = TextView(this).apply {
            textSize = 14f
            setTextColor(p.onTertiaryContainer)
        }
        bedtimeCard = UiStyle.card(this, p.tertiaryContainer, radiusDp = 22f, paddingDp = 16f).apply {
            visibility = View.GONE
            addView(bedtimeBannerView)
        }

        settingsPauseView = TextView(this).apply {
            textSize = 14f
            setTextColor(p.onTertiaryContainer)
            setPadding(0, 0, 0, dp10)
        }
        val settingsPauseLockNowBtn = UiStyle.button(
            this,
            getString(R.string.main_settings_lock_now),
            p.surface,
            p.onSurface,
            radiusDp = 20f,
            heightDp = 42f
        ).apply {
            setOnClickListener {
                SetupPrefs.clearSettingsMaintenancePause(this@MainActivity)
                renderStage4Banners()
            }
        }
        settingsPauseCard = UiStyle.card(this, p.tertiaryContainer, radiusDp = 22f, paddingDp = 16f).apply {
            visibility = View.GONE
            addView(settingsPauseView)
            addView(settingsPauseLockNowBtn)
        }

        // Warnings
        batteryWarning = buildWarningCard(R.string.warning_battery_text, R.string.warning_battery_btn) { openBatterySettings() }
        overlayWarning = buildWarningCard(R.string.warning_overlay_text, R.string.warning_overlay_btn) { openOverlaySettings() }
        usageWarning = buildWarningCard(R.string.warning_usage_text, R.string.warning_usage_btn) { openUsageSettings() }
        appGuardWarning = buildWarningCard(R.string.warning_app_guard_text, R.string.warning_app_guard_btn) {
            AppBlockerEngine.syncServices(this@MainActivity)
            ticker.postDelayed({
                updateWarnings()
                renderProtectionState()
            }, 250L)
        }

        // Passage Card
        passage = TextView(this).apply {
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.SERIF
            setLineSpacing(0f, 1.35f)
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
            textSize = 12f
            setTextColor(p.onSurfaceVariant)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val nextPassageBtn = UiStyle.chipButton(
            this,
            getString(R.string.btn_another_passage),
            p.surfaceContainerHigh,
            p.onSurfaceVariant,
            p.outline
        ).apply {
            setOnClickListener {
                UiStyle.renderPassage(p, passage, passageTranslation, passageSource, Passages.random(this@MainActivity))
            }
        }
        val passageFooterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(passageSource)
            addView(nextPassageBtn)
        }
        val passageCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 18f, strokeColor = p.outline).apply {
            addView(passage)
            addView(passageTranslation)
            addView(passageFooterRow)
        }

        // Compact 2-column quick action row (Preview | Test)
        val previewTile = buildQuickActionTile(
            resId = R.drawable.ic_play_24,
            label = getString(R.string.quick_preview_short),
            fill = p.surfaceContainerHigh,
            fg = p.onSurface
        ) {
            startActivity(
                Intent(this@MainActivity, BlockActivity::class.java)
                    .putExtra(BlockActivity.EXTRA_HOST, "example.com")
            )
        }
        val testTile = buildQuickActionTile(
            resId = R.drawable.ic_shield_24,
            label = getString(R.string.quick_test_short),
            fill = p.secondaryContainer,
            fg = p.onSecondaryContainer
        ) {
            ProtectionTester.showExampleComTestDialog(this@MainActivity, p)
        }
        val quickRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(previewTile, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(
                testTile,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp10
                }
            )
        }

        homePane = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(protectionButton)
            addView(tempBlockCard, topMarginParams(dp10))
            addView(slowUnlockCard, topMarginParams(dp10))
            addView(bedtimeCard, topMarginParams(dp10))
            addView(settingsPauseCard, topMarginParams(dp10))
            addView(batteryWarning, topMarginParams(dp10))
            addView(overlayWarning, topMarginParams(dp10))
            addView(usageWarning, topMarginParams(dp10))
            addView(appGuardWarning, topMarginParams(dp10))
            addView(passageCard, topMarginParams(dp12))
            addView(quickRow, topMarginParams(dp12))
        }

        // ==================== APPS PANE ====================
        appsSummaryView = TextView(this).apply {
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(dp4, 0, dp4, dp8)
        }

        appSearchInput = EditText(this).apply {
            hint = getString(R.string.apps_search_hint)
            setHintTextColor(p.onSurfaceVariant and 0x99FFFFFF.toInt())
            setTextColor(p.onSurface)
            textSize = 14f
            background = null
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(dp8, dp8, dp8, dp8)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    appSearchClearBtn.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
                    renderFilteredAppList()
                }
            })
        }
        val searchIcon = UiStyle.iconView(this, R.drawable.ic_search_24, p.onSurfaceVariant, sizeDp = 18f)
        appSearchClearBtn = UiStyle.iconButton(
            context = this,
            resId = R.drawable.ic_close_24,
            fillColor = 0x00000000,
            iconTint = p.onSurfaceVariant,
            contentDesc = getString(R.string.apps_clear_search_desc),
            sizeDp = 32f
        ).apply {
            visibility = View.GONE
            setOnClickListener { appSearchInput.setText("") }
        }
        val searchBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = UiStyle.roundedBg(p.surfaceContainerHigh, 18f, this@MainActivity, p.outline)
            setPadding(dp12, dp4, dp8, dp4)
            addView(searchIcon)
            addView(appSearchInput)
            addView(appSearchClearBtn)
        }

        appFilterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val filterScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(appFilterRow)
        }

        appRulesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val appsListCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 14f).apply {
            addView(appRulesContainer)
        }

        appsPane = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            addView(appsSummaryView)
            addView(searchBox)
            addView(filterScroll, topMarginParams(dp10))
            addView(appsListCard, topMarginParams(dp10))
        }

        // ==================== SITES PANE ====================
        val allowTitle = TextView(this).apply {
            text = getString(R.string.allowlist_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val allowSubtitle = TextView(this).apply {
            text = getString(R.string.allowlist_subtitle)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, dp4, 0, dp10)
        }
        allowInput = UiStyle.textField(this, getString(R.string.allowlist_hint), p).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            textDirection = View.TEXT_DIRECTION_LTR
            setSingleLine(true)
        }
        val allowAdd = UiStyle.button(
            this,
            getString(R.string.allowlist_btn),
            p.secondaryContainer,
            p.onSecondaryContainer,
            radiusDp = 20f,
            heightDp = 44f
        ).apply {
            setOnClickListener { requestAllowDomain() }
        }
        allowlistContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp10, 0, 0)
        }
        val allowCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(allowTitle)
            addView(allowSubtitle)
            addView(allowInput)
            addView(allowAdd, topMarginParams(dp10))
            addView(allowlistContainer)
        }

        val webShieldsTitle = TextView(this).apply {
            text = getString(R.string.sites_guards_title)
            textSize = 17f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(0, 0, 0, dp8)
        }
        val hostsSummaryView = TextView(this).apply {
            text = getString(R.string.sites_hosts_summary)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, 0, 0, dp4)
        }
        sitesSafeSearchView = TextView(this).apply {
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, 0, 0, dp4)
        }
        sitesProxyView = TextView(this).apply {
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, 0, 0, dp12)
        }
        val testSitesBtn = UiStyle.button(
            this,
            getString(R.string.btn_test_example),
            p.secondaryContainer,
            p.onSecondaryContainer,
            radiusDp = 20f,
            heightDp = 44f
        ).apply {
            setOnClickListener { ProtectionTester.showExampleComTestDialog(this@MainActivity, p) }
        }
        val openGuardSettingsBtn = UiStyle.button(
            this,
            getString(R.string.sites_open_settings),
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 20f,
            strokeColor = p.outline,
            heightDp = 44f
        ).apply {
            setOnClickListener { openSettings(SettingsActivity.TAB_GUARDS) }
        }
        val sitesShieldsCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f).apply {
            addView(webShieldsTitle)
            addView(hostsSummaryView)
            addView(sitesSafeSearchView)
            addView(sitesProxyView)
            addView(testSitesBtn)
            addView(openGuardSettingsBtn, topMarginParams(dp8))
        }

        sitesPane = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            addView(allowCard)
            addView(sitesShieldsCard, topMarginParams(dp12))
        }

        // Scrollable tab workspace
        val bodyStack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp16, dp8, dp16, dp16)
            addView(homePane)
            addView(appsPane)
            addView(sitesPane)
        }
        contentScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            setBackgroundColor(p.surface)
            addView(bodyStack)
        }

        // Bottom Navigation Bar
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(p.surfaceContainer)
        }
        navTabs.clear()
        navTabs.add(buildBottomNavItem(MainTab.HOME, R.drawable.ic_shield_24, getString(R.string.nav_home)))
        navTabs.add(buildBottomNavItem(MainTab.APPS, R.drawable.ic_apps_24, getString(R.string.nav_apps)))
        navTabs.add(buildBottomNavItem(MainTab.SITES, R.drawable.ic_globe_24, getString(R.string.nav_sites)))
        for (item in navTabs) {
            bottomBar.addView(item.root, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        UiStyle.applyBottomNavInsets(bottomBar, leftDp = 12f, topDp = 8f, rightDp = 12f, bottomDp = 10f)

        val divider = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, UiStyle.dp(this@MainActivity, 1f))
            setBackgroundColor(p.outline and 0x55FFFFFF)
        }

        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.surface)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT)
            addView(headerRow)
            addView(contentScroll)
            addView(divider)
            addView(bottomBar)
        }
        setContentView(shell)
        selectTab(MainTab.HOME, scrollToTop = false)
    }

    private fun topMarginParams(topPx: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = topPx
        }

    private fun buildWarningCard(textRes: Int, btnRes: Int, onClick: () -> Unit): LinearLayout {
        val textView = TextView(this).apply {
            text = getString(textRes)
            textSize = 13f
            setTextColor(p.onTertiaryContainer)
            setPadding(0, 0, 0, UiStyle.dp(this@MainActivity, 10f))
        }
        val btn = UiStyle.button(
            this,
            getString(btnRes),
            p.surface,
            p.onSurface,
            radiusDp = 18f,
            heightDp = 42f
        ).apply {
            setOnClickListener { onClick() }
        }
        return UiStyle.card(this, p.tertiaryContainer, radiusDp = 22f, paddingDp = 16f).apply {
            visibility = View.GONE
            addView(textView)
            addView(btn)
        }
    }

    private fun buildQuickActionTile(
        resId: Int,
        label: String,
        fill: Int,
        fg: Int,
        onClick: () -> Unit
    ): LinearLayout {
        val dp8 = UiStyle.dp(this, 8f)
        val dp14 = UiStyle.dp(this, 14f)
        val icon = UiStyle.iconView(this, resId, fg, sizeDp = 18f)
        val textView = TextView(this).apply {
            text = label
            textSize = 13f
            setTextColor(fg)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp8
            }
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp14, dp14, dp14, dp14)
            background = UiStyle.rippleBg(fill, (fg and 0x33FFFFFF), 20f, this@MainActivity, p.outline)
            addView(icon)
            addView(textView)
            setOnClickListener { onClick() }
        }
    }

    private fun buildBottomNavItem(tab: MainTab, iconRes: Int, title: String): NavViews {
        val dp4 = UiStyle.dp(this, 4f)
        val dp16 = UiStyle.dp(this, 16f)
        val icon = UiStyle.iconView(this, iconRes, p.onSurfaceVariant, sizeDp = 20f)
        val pill = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(dp16, dp4, dp16, dp4)
            addView(icon)
        }
        val label = TextView(this).apply {
            text = title
            textSize = 12f
            gravity = Gravity.CENTER
            maxLines = 1
            setPadding(0, dp4, 0, 0)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp4, dp4, dp4, dp4)
            addView(pill, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(label, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            setOnClickListener { selectTab(tab, scrollToTop = true) }
        }
        return NavViews(tab, root, pill, icon, label)
    }

    private fun selectTab(tab: MainTab, scrollToTop: Boolean) {
        currentTab = tab
        homePane.visibility = if (tab == MainTab.HOME) View.VISIBLE else View.GONE
        appsPane.visibility = if (tab == MainTab.APPS) View.VISIBLE else View.GONE
        sitesPane.visibility = if (tab == MainTab.SITES) View.VISIBLE else View.GONE

        for (item in navTabs) {
            val active = item.tab == tab
            item.pill.background = if (active) UiStyle.roundedBg(p.secondaryContainer, 16f, this) else null
            item.icon.imageTintList = android.content.res.ColorStateList.valueOf(
                if (active) p.onSecondaryContainer else p.onSurfaceVariant
            )
            item.label.setTextColor(if (active) p.onSurface else p.onSurfaceVariant)
            item.label.typeface = Typeface.create(
                if (active) "sans-serif-medium" else "sans-serif",
                Typeface.NORMAL
            )
        }
        if (tab == MainTab.HOME && ::tempBlockCard.isInitialized) {
            renderTempBlockCard()
            renderSlowUnlockCard()
            renderStage4Banners()
        } else if (tab == MainTab.SITES) {
            renderAllowlist()
            renderSitesShieldSummary()
        }
        if (scrollToTop) {
            contentScroll.post { contentScroll.scrollTo(0, 0) }
        }
    }

    private fun openSettings(tabName: String? = null) {
        val intent = Intent(this, SettingsActivity::class.java)
        if (tabName != null) {
            intent.putExtra(SettingsActivity.EXTRA_TAB, tabName)
        }
        startActivity(intent)
    }

    override fun onResume() {
        super.onResume()
        if (!::passage.isInitialized) return
        SetupPrefs.syncNewInstalledApps(this)
        AppBlockerEngine.syncServices(this)
        val item = Passages.random(this)
        UiStyle.renderPassage(p, passage, passageTranslation, passageSource, item)
        updateWarnings()
        renderAppRules()
        renderSitesShieldSummary()
        renderAllowlist()
        renderProtectionState()
        renderTempBlockCard()
        renderSlowUnlockCard()
        renderStage4Banners()
        ticker.removeCallbacks(tickRunnable)
        ticker.post(tickRunnable)
    }

    private fun renderSitesShieldSummary() {
        val onWord = getString(R.string.sites_state_on)
        val offWord = getString(R.string.sites_state_off)
        sitesSafeSearchView.text = getString(
            R.string.sites_safesearch_summary,
            if (SetupPrefs.isSafeSearchEnabled(this)) onWord else offWord
        )
        sitesProxyView.text = getString(
            R.string.sites_proxy_summary,
            if (SetupPrefs.isBlockWebProxiesEnabled(this)) onWord else offWord
        )
    }

    private fun renderStage4Banners() {
        if (SetupPrefs.isBedtimeActiveNow(this)) {
            val endLabel = BedtimePolicy.formatMinutesOfDay(SetupPrefs.getBedtimeEndMinute(this))
            bedtimeBannerView.text = getString(R.string.main_bedtime_active, endLabel)
            bedtimeCard.visibility = View.VISIBLE
        } else {
            bedtimeCard.visibility = View.GONE
        }

        val pauseRem = if (SetupPrefs.isSettingsGuardEnabled(this)) {
            SetupPrefs.getSettingsMaintenanceRemainingMillis(this)
        } else {
            0L
        }
        if (pauseRem > 0L) {
            settingsPauseView.text = getString(
                R.string.main_settings_pause_active,
                SlowUnlockPolicy.formatDurationExact(pauseRem)
            )
            settingsPauseCard.visibility = View.VISIBLE
        } else {
            settingsPauseCard.visibility = View.GONE
        }
    }

    private fun renderTempBlockCard() {
        val now = System.currentTimeMillis()
        val focusRem = AppRules.getFocusTempBlockRemainingMillis(this, now)
        val appCount = AppRules.getActiveTempBlockedCount(this, now)
        when {
            focusRem > 0L -> {
                if (lastTempBlockUiMode != 1) {
                    lastTempBlockUiMode = 1
                    tempBlockCard.background = UiStyle.roundedBg(p.tertiaryContainer, 22f, this)
                    tempBlockTitleView.setTextColor(p.onTertiaryContainer)
                    tempBlockSubView.setTextColor(p.onTertiaryContainer)
                    tempBlockPrimaryBtn.text = getString(R.string.temp_block_extend_btn)
                    tempBlockPrimaryBtn.background = UiStyle.rippleBg(p.surface, (p.onSurface and 0x33FFFFFF), 18f, this)
                    tempBlockPrimaryBtn.setTextColor(p.onSurface)
                    tempBlockEndBtn.visibility = View.VISIBLE
                }
                tempBlockTitleView.text = getString(
                    R.string.temp_block_home_active_title,
                    SlowUnlockPolicy.formatDurationExact(focusRem)
                )
                tempBlockSubView.text = if (appCount > 0) {
                    getString(R.string.temp_block_home_active_both_sub, appCount)
                } else {
                    getString(R.string.temp_block_home_active_focus_sub)
                }
            }
            appCount > 0 -> {
                if (lastTempBlockUiMode != 2) {
                    lastTempBlockUiMode = 2
                    tempBlockCard.background = UiStyle.roundedBg(p.secondaryContainer, 22f, this)
                    tempBlockTitleView.setTextColor(p.onSecondaryContainer)
                    tempBlockSubView.setTextColor(p.onSecondaryContainer)
                    tempBlockSubView.text = getString(R.string.temp_block_home_apps_active_sub)
                    tempBlockPrimaryBtn.text = getString(R.string.temp_block_home_btn)
                    tempBlockPrimaryBtn.background = UiStyle.rippleBg(p.surface, (p.onSurface and 0x33FFFFFF), 18f, this)
                    tempBlockPrimaryBtn.setTextColor(p.onSurface)
                    tempBlockEndBtn.visibility = View.GONE
                }
                tempBlockTitleView.text = getString(R.string.temp_block_home_apps_active_title, appCount)
            }
            else -> {
                if (lastTempBlockUiMode != 0) {
                    lastTempBlockUiMode = 0
                    tempBlockCard.background = UiStyle.roundedBg(p.surfaceContainer, 22f, this, p.outline)
                    tempBlockTitleView.setTextColor(p.onSurface)
                    tempBlockSubView.setTextColor(p.onSurfaceVariant)
                    tempBlockTitleView.text = getString(R.string.temp_block_home_idle_title)
                    tempBlockSubView.text = getString(R.string.temp_block_home_idle_sub)
                    tempBlockPrimaryBtn.text = getString(R.string.temp_block_home_btn)
                    tempBlockPrimaryBtn.background = UiStyle.rippleBg(p.secondaryContainer, (p.onSecondaryContainer and 0x33FFFFFF), 18f, this)
                    tempBlockPrimaryBtn.setTextColor(p.onSecondaryContainer)
                    tempBlockEndBtn.visibility = View.GONE
                }
            }
        }
    }

    private fun showTempBlockLauncherDialog() {
        val dp8 = UiStyle.dp(this, 8f)
        val dp12 = UiStyle.dp(this, 12f)
        val dp16 = UiStyle.dp(this, 16f)

        val titleView = TextView(this).apply {
            text = getString(R.string.temp_block_launcher_title)
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val subView = TextView(this).apply {
            text = getString(R.string.temp_block_launcher_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.3f)
            setPadding(0, dp8 / 2, 0, dp16)
        }
        val holder = arrayOfNulls<AlertDialog>(1)
        val focusBtn = UiStyle.button(
            this,
            getString(R.string.temp_block_mode_focus_btn),
            p.primary,
            p.onPrimary,
            radiusDp = 20f,
            heightDp = 46f
        ).apply {
            setOnClickListener {
                holder[0]?.dismiss()
                ChallengeDialog.promptTempBlockMinutes(
                    activity = this@MainActivity,
                    p = p,
                    title = getString(R.string.temp_block_focus_title),
                    subtitle = getString(R.string.temp_block_focus_sub)
                ) { mins ->
                    AppRules.setFocusTempBlock(this@MainActivity, mins)
                    if (BlockVpnService.isRunning) BlockVpnService.reload(this@MainActivity)
                    AppBlockerEngine.syncServices(this@MainActivity)
                    renderTempBlockCard()
                    renderAppRules()
                    updateWarnings()
                    renderProtectionState()
                    Toast.makeText(
                        this@MainActivity,
                        getString(R.string.temp_block_focus_started_toast, mins),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        val pickAppsBtn = UiStyle.button(
            this,
            getString(R.string.temp_block_mode_pick_apps_btn),
            p.secondaryContainer,
            p.onSecondaryContainer,
            radiusDp = 20f,
            heightDp = 46f
        ).apply {
            setOnClickListener {
                holder[0]?.dismiss()
                showMultiAppTempBlockDialog()
            }
        }
        val cancelBtn = UiStyle.button(
            this,
            getString(R.string.temp_block_cancel),
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 20f,
            strokeColor = p.outline,
            heightDp = 44f
        ).apply {
            setOnClickListener { holder[0]?.dismiss() }
        }
        val card = UiStyle.card(this, p.surfaceContainerHigh, radiusDp = 28f, paddingDp = 24f).apply {
            addView(titleView)
            addView(subView)
            addView(focusBtn)
            addView(pickAppsBtn, topMarginParams(dp12))
            addView(cancelBtn, topMarginParams(dp12))
        }
        val dialog = AlertDialog.Builder(this).setView(card).create()
        holder[0] = dialog
        dialog.window?.setBackgroundDrawable(UiStyle.roundedBg(p.surfaceContainerHigh, 28f, this))
        dialog.show()
    }

    private fun showMultiAppTempBlockDialog() {
        val apps = AppRules.getManagedApps(this).filter { it.installed }
        if (apps.isEmpty()) {
            Toast.makeText(this, getString(R.string.apps_empty_search), Toast.LENGTH_SHORT).show()
            return
        }
        val labels = apps.map { it.label }.toTypedArray()
        val checked = BooleanArray(apps.size) { idx ->
            AppRules.isTempBlocked(this, apps[idx].packageName)
        }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.temp_block_pick_apps_title))
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            .setPositiveButton(getString(R.string.temp_block_next_minutes_btn)) { _, _ ->
                val selected = apps.filterIndexed { index, _ -> checked[index] }
                if (selected.isEmpty()) {
                    Toast.makeText(this, getString(R.string.temp_block_pick_at_least_one), Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                ChallengeDialog.promptTempBlockMinutes(
                    activity = this,
                    p = p,
                    title = getString(R.string.temp_block_selected_title, selected.size),
                    subtitle = getString(R.string.temp_block_app_sub)
                ) { mins ->
                    for (app in selected) {
                        AppRules.setTempBlock(this, app.packageName, mins)
                    }
                    if (BlockVpnService.isRunning) BlockVpnService.reload(this)
                    AppBlockerEngine.syncServices(this)
                    renderTempBlockCard()
                    renderAppRules()
                    updateWarnings()
                    renderProtectionState()
                    Toast.makeText(
                        this,
                        getString(R.string.temp_block_multi_started_toast, selected.size, mins),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .setNegativeButton(getString(R.string.temp_block_cancel), null)
            .show()
    }

    private fun confirmEndFocusTempBlock() {
        SlowUnlockManager.requireSlowUnlockOrProceed(
            activity = this,
            p = p,
            actionLabel = getString(R.string.slow_unlock_action_end_temp_block),
            scope = SlowUnlockScope.APP_RULES,
            onStateChanged = { renderSlowUnlockCard() }
        ) {
            ChallengeDialog.confirm50CharCode(
                activity = this,
                p = p,
                title = getString(R.string.temp_block_end_title),
                subtitle = getString(R.string.temp_block_end_focus_sub),
                confirmLabel = getString(R.string.temp_block_end_confirm),
                cancelLabel = getString(R.string.settings_keep_on)
            ) {
                AppRules.clearFocusTempBlock(this)
                if (BlockVpnService.isRunning) BlockVpnService.reload(this)
                AppBlockerEngine.syncServices(this)
                renderTempBlockCard()
                renderAppRules()
                Toast.makeText(this, getString(R.string.temp_block_ended_toast), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun renderSlowUnlockCard() {
        val state = SlowUnlockManager.getState(this)
        when (state.status) {
            SlowUnlockStatus.WAITING -> {
                slowUnlockCard.visibility = View.VISIBLE
                slowUnlockStatusView.text = getString(
                    R.string.slow_unlock_status_waiting,
                    SlowUnlockPolicy.formatDurationExact(state.remainingWaitMillis)
                )
                slowUnlockCancelBtn.text = getString(R.string.slow_unlock_cancel)
            }
            SlowUnlockStatus.READY -> {
                slowUnlockCard.visibility = View.VISIBLE
                slowUnlockStatusView.text = getString(
                    R.string.slow_unlock_status_ready,
                    SlowUnlockPolicy.formatDurationExact(state.remainingWindowMillis)
                )
                slowUnlockCancelBtn.text = getString(R.string.slow_unlock_lock_now)
            }
            else -> {
                slowUnlockCard.visibility = View.GONE
            }
        }
    }

    override fun onPause() {
        super.onPause()
        ticker.removeCallbacks(tickRunnable)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            appIconCache.evictAll()
        }
    }

    override fun onDestroy() {
        ticker.removeCallbacksAndMessages(null)
        appIconCache.evictAll()
        missingAppIcons.clear()
        super.onDestroy()
    }

    private fun applyStatusBadgeStyle(isActiveStyle: Boolean) {
        val styleCode = if (isActiveStyle) 1 else 0
        if (lastStatusBadgeStyle == styleCode) return
        lastStatusBadgeStyle = styleCode
        if (isActiveStyle) {
            statusBadge.setTextColor(p.onPrimaryContainer)
            statusBadge.background = UiStyle.roundedBg(p.primaryContainer, 16f, this)
        } else {
            statusBadge.setTextColor(p.onSurfaceVariant)
            statusBadge.background = UiStyle.roundedBg(p.surfaceContainerHigh, 16f, this)
        }
    }

    private fun renderProtectionState(allowDnsCache: Boolean = false) {
        val active = BlockVpnService.isRunning
        if (active) {
            statusBadge.text = getString(R.string.status_protection_active)
            applyStatusBadgeStyle(isActiveStyle = true)
            if (lastRenderedActive != true) {
                lastRenderedActive = true
                protectionButton.text = getString(R.string.btn_turn_protection_off)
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
            val now = System.currentTimeMillis()
            val dnsStatus = if (allowDnsCache && cachedDnsStatus != null && now - cachedDnsStatusAt < 5000L) {
                cachedDnsStatus!!
            } else {
                DnsDetector.detectUnderlyingFamilyDns(this).also {
                    cachedDnsStatus = it
                    cachedDnsStatusAt = now
                }
            }
            val appGuardOn = AppBlockerEngine.isMonitoringActive(this) && AppRules.hasRestrictedApps(this)
            if (dnsStatus.isFamilyDnsActive) {
                statusBadge.text = if (appGuardOn) {
                    getString(R.string.status_family_dns_app_guard)
                } else {
                    getString(R.string.status_family_dns, dnsStatus.matchedValue)
                }
                applyStatusBadgeStyle(isActiveStyle = true)
            } else if (appGuardOn) {
                statusBadge.text = getString(R.string.status_app_guard_active)
                applyStatusBadgeStyle(isActiveStyle = true)
            } else {
                statusBadge.text = getString(R.string.status_protection_off)
                applyStatusBadgeStyle(isActiveStyle = false)
            }
            if (lastRenderedActive != false) {
                lastRenderedActive = false
                protectionButton.text = getString(R.string.btn_turn_protection_on)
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
            Toast.makeText(this, getString(R.string.allowlist_invalid), Toast.LENGTH_SHORT).show()
            return
        }
        if (ProtectionPolicy.isProtectedDomain(domain)) {
            allowInput.setText("")
            Toast.makeText(this, getString(R.string.allowlist_always_allowed, domain), Toast.LENGTH_SHORT).show()
            return
        }
        val existing = Allowlist.list(this).firstOrNull { it.domain == domain }
        if (existing != null) {
            val msg = if (existing.isActive()) {
                getString(R.string.allowlist_already_allowed, domain)
            } else {
                getString(R.string.allowlist_already_unlocking, domain)
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            return
        }

        ChallengeDialog.confirm50CharCode(
            activity = this,
            p = p,
            title = getString(R.string.allowlist_confirm_title, domain),
            subtitle = getString(R.string.allowlist_confirm_subtitle, domain),
            confirmLabel = getString(R.string.allowlist_confirm_yes),
            cancelLabel = getString(R.string.allowlist_confirm_no)
        ) {
            val entry = Allowlist.requestAllow(this, domain)
            if (entry != null) {
                allowInput.setText("")
                val message = if (entry.isActive()) {
                    getString(R.string.allowlist_already_allowed, entry.domain)
                } else {
                    getString(R.string.allowlist_unlocked_in, entry.domain)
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
        hasPendingAllowlistEntry = false
        if (entries.isEmpty()) {
            allowlistContainer.addView(TextView(this).apply {
                text = getString(R.string.allowlist_empty)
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
            if (remaining > 0L) hasPendingAllowlistEntry = true
            val status = if (remaining <= 0L) {
                getString(R.string.allowlist_allowed, entry.domain)
            } else {
                val secs = (remaining + 999L) / 1000L
                val mins = secs / 60L
                val remSecs = secs % 60L
                getString(R.string.allowlist_countdown, entry.domain, mins, remSecs)
            }
            val label = TextView(this).apply {
                text = status
                textSize = 14f
                setTextColor(p.onSurface)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val removeBtn = UiStyle.chipButton(
                this,
                getString(if (remaining <= 0L) R.string.allowlist_remove else R.string.allowlist_cancel),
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
        allManagedApps = AppRules.getManagedApps(this)
        val restrictedCount = allManagedApps.count { it.mode != AppMode.ALLOW }
        appsSummaryView.text = getString(R.string.apps_summary_count, restrictedCount)
        renderAppFilterChips()
        renderFilteredAppList()
    }

    private fun renderAppFilterChips() {
        appFilterRow.removeAllViews()
        val dp8 = UiStyle.dp(this, 8f)
        val restrictedCount = allManagedApps.count { it.mode != AppMode.ALLOW }
        val filters = listOf(
            AppListFilter.ALL to getString(R.string.apps_filter_all, allManagedApps.size),
            AppListFilter.RESTRICTED to getString(R.string.apps_filter_restricted, restrictedCount),
            AppListFilter.BLOCKED to getString(R.string.apps_filter_blocked),
            AppListFilter.DELAYED to getString(R.string.apps_filter_delayed),
            AppListFilter.VPNS to getString(R.string.apps_filter_vpns)
        )
        filters.forEachIndexed { idx, (filter, label) ->
            val active = filter == currentAppFilter
            val chip = UiStyle.chipButton(
                context = this,
                label = label,
                fillColor = if (active) p.primaryContainer else p.surfaceContainerHigh,
                textColor = if (active) p.onPrimaryContainer else p.onSurfaceVariant,
                strokeColor = if (active) null else p.outline
            ).apply {
                setOnClickListener {
                    if (currentAppFilter != filter) {
                        currentAppFilter = filter
                        renderAppFilterChips()
                        renderFilteredAppList()
                    }
                }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            if (idx > 0) lp.marginStart = dp8
            appFilterRow.addView(chip, lp)
        }
    }

    private fun renderFilteredAppList() {
        appRulesContainer.removeAllViews()
        val query = appSearchInput.text?.toString().orEmpty()
        val filtered = AppListFilterPolicy.filterApps(allManagedApps, query, currentAppFilter)
        if (filtered.isEmpty()) {
            appRulesContainer.addView(TextView(this).apply {
                text = getString(R.string.apps_empty_search)
                textSize = 13f
                setTextColor(p.onSurfaceVariant)
                setPadding(UiStyle.dp(this@MainActivity, 6f), UiStyle.dp(this@MainActivity, 12f), UiStyle.dp(this@MainActivity, 6f), UiStyle.dp(this@MainActivity, 12f))
            })
            return
        }
        val rowPad = UiStyle.dp(this, 6f)
        val iconSize = UiStyle.dp(this, 32f)
        val dp10 = UiStyle.dp(this, 10f)
        val bedtimeActive = SetupPrefs.isBedtimeActiveNow(this)
        val vpnGuardOn = SetupPrefs.isGuardVpnAppsEnabled(this)
        for (app in filtered) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, rowPad, 0, rowPad)
            }
            val iconView = ImageView(this).apply {
                val cached = loadAppIcon(app)
                if (cached != null) {
                    setImageDrawable(cached)
                    imageTintList = null
                } else {
                    setImageResource(R.drawable.ic_apps_24)
                    imageTintList = android.content.res.ColorStateList.valueOf(p.onSurfaceVariant)
                }
                layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                    marginEnd = dp10
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            val textStack = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp10
                }
            }
            val title = TextView(this).apply {
                text = if (app.installed) app.label else getString(R.string.app_not_installed, app.label)
                textSize = 14f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(if (app.installed) p.onSurface else p.onSurfaceVariant)
            }
            val storedMode = AppRules.getRawStoredMode(this, app.packageName) ?: AppMode.ALLOW
            val tempBlockRem = AppRules.getEffectiveTempBlockRemainingMillis(this, app.packageName)
            val subSuffix = when {
                tempBlockRem > 0L ->
                    getString(R.string.apps_sub_temp_block, TempBlockPolicy.formatShortRemaining(tempBlockRem))
                bedtimeActive && app.mode == AppMode.BLOCK && storedMode != AppMode.BLOCK ->
                    getString(R.string.apps_sub_bedtime_block)
                vpnGuardOn && BypassGuardPolicy.isKnownVpnPackage(app.packageName) && storedMode == AppMode.ALLOW ->
                    getString(R.string.apps_sub_vpn_guard)
                else -> ""
            }
            val pkgSub = TextView(this).apply {
                text = app.packageName + subSuffix
                textSize = 11f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(p.onSurfaceVariant)
            }
            textStack.addView(title)
            textStack.addView(pkgSub)

            val (labelText, fill, fg) = when (app.mode) {
                AppMode.ALLOW -> Triple(getString(R.string.mode_allow), p.surfaceContainerHigh, p.onSurfaceVariant)
                AppMode.DELAY -> Triple(getString(R.string.mode_delay), p.tertiaryContainer, p.onTertiaryContainer)
                AppMode.BLOCK -> Triple(getString(R.string.mode_block), p.errorContainer, p.onErrorContainer)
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
            row.addView(iconView)
            row.addView(textStack)
            row.addView(modeBtn)
            appRulesContainer.addView(row)
        }
    }

    private fun loadAppIcon(app: ManagedApp): Drawable? {
        if (!app.installed) return null
        if (app.packageName in missingAppIcons) return null
        appIconCache.get(app.packageName)?.let { return it }
        val icon = try {
            packageManager.getApplicationIcon(app.packageName)
        } catch (_: Exception) {
            null
        }
        if (icon != null) {
            appIconCache.put(app.packageName, icon)
        } else {
            missingAppIcons.add(app.packageName)
        }
        return icon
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

    private fun openBatterySettings() {
        try {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (_: Exception) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")
                    )
                )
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
            text = getString(R.string.family_dns_title)
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val reason = if (dnsStatus.isPrivateDns) {
            getString(R.string.family_dns_private_body, dnsStatus.matchedValue)
        } else {
            getString(R.string.family_dns_network_body, dnsStatus.matchedValue)
        }
        val bodyView = TextView(this).apply {
            text = reason
            textSize = 14f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.3f)
            setPadding(0, dp12 / 2, 0, dp16)
        }
        val holder = arrayOfNulls<AlertDialog>(1)
        val keepOffBtn = UiStyle.button(this, getString(R.string.family_dns_keep_off), p.primary, p.onPrimary, radiusDp = 22f, heightDp = 46f).apply {
            setOnClickListener { holder[0]?.dismiss() }
        }
        val runAnywayBtn = UiStyle.button(
            this,
            getString(R.string.family_dns_run_anyway),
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
        SlowUnlockManager.requireSlowUnlockOrProceed(
            activity = this,
            p = p,
            actionLabel = getString(R.string.slow_unlock_action_stop_vpn),
            scope = SlowUnlockScope.CORE_PROTECTION,
            onStateChanged = { renderSlowUnlockCard() }
        ) {
            ChallengeDialog.confirm50CharCode(
                activity = this,
                p = p,
                title = getString(R.string.stop_confirm_title),
                subtitle = getString(R.string.stop_confirm_subtitle),
                confirmLabel = getString(R.string.stop_confirm_yes),
                cancelLabel = getString(R.string.stop_confirm_no)
            ) {
                BlockVpnService.stop(this@MainActivity)
                ticker.postDelayed({
                    updateWarnings()
                    renderProtectionState()
                }, 250L)
            }
        }
    }
}
