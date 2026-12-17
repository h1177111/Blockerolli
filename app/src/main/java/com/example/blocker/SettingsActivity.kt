package com.example.blocker

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {
    private lateinit var p: M3Palette
    private lateinit var languagesContainer: LinearLayout
    private lateinit var quranArabicBtn: Button
    private lateinit var categoriesContainer: LinearLayout
    private lateinit var gameToggleBtn: Button
    private lateinit var safeSearchBtn: Button
    private lateinit var accessibilityStatusBtn: Button
    private lateinit var screenShieldBtn: Button
    private lateinit var keywordInput: EditText
    private lateinit var keywordCountView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        p = UiStyle.palette(this)
        UiStyle.applyWindowChrome(this, p)

        val dp8 = UiStyle.dp(this, 8f)
        val dp12 = UiStyle.dp(this, 12f)
        val dp16 = UiStyle.dp(this, 16f)
        val dp20 = UiStyle.dp(this, 20f)

        val titleView = TextView(this).apply {
            text = getString(R.string.settings_title)
            textSize = 28f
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

        // SafeSearch Card (Google, Bing, DuckDuckGo — YouTube untouched)
        val safeTitle = TextView(this).apply {
            text = getString(R.string.settings_safesearch_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val safeSub = TextView(this).apply {
            text = getString(R.string.settings_safesearch_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        safeSearchBtn = UiStyle.button(this, "", p.primaryContainer, p.onPrimaryContainer, radiusDp = 20f, heightDp = 46f).apply {
            setOnClickListener {
                val current = SetupPrefs.isSafeSearchEnabled(this@SettingsActivity)
                val next = !current
                if (ProtectionPolicy.isToggleLoosening(current, next)) {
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
                        if (BlockVpnService.isRunning) {
                            BlockVpnService.reload(this@SettingsActivity)
                        }
                    }
                } else {
                    SetupPrefs.setSafeSearchEnabled(this@SettingsActivity, true)
                    renderSafeSearchToggle()
                    if (BlockVpnService.isRunning) {
                        BlockVpnService.reload(this@SettingsActivity)
                    }
                }
            }
        }
        val safeSearchCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(safeTitle)
            addView(safeSub)
            addView(safeSearchBtn)
        }

        // Screen Shield (Accessibility) Card
        val shieldTitle = TextView(this).apply {
            text = getString(R.string.settings_shield_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val shieldSub = TextView(this).apply {
            text = getString(R.string.settings_shield_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        accessibilityStatusBtn = UiStyle.button(this, "", p.secondaryContainer, p.onSecondaryContainer, radiusDp = 20f, heightDp = 46f).apply {
            setOnClickListener { openAccessibilityDisclosure() }
        }
        screenShieldBtn = UiStyle.button(this, "", p.primaryContainer, p.onPrimaryContainer, radiusDp = 20f, heightDp = 46f).apply {
            setOnClickListener {
                val current = SetupPrefs.isScreenShieldEnabled(this@SettingsActivity)
                val next = !current
                if (ProtectionPolicy.isToggleLoosening(current, next)) {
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
            setPadding(0, dp12, 0, dp12)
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
        val shieldCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(shieldTitle)
            addView(shieldSub)
            addView(accessibilityStatusBtn)
            addView(
                screenShieldBtn,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp8
                }
            )
            addView(xNote)
            addView(kwTitle)
            addView(keywordInput)
            addView(
                kwBtnRow,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp8
                }
            )
            addView(keywordCountView)
        }

        // Extra Protection: Reddit Morphe Patch Guide
        val morpheTitle = TextView(this).apply {
            text = getString(R.string.settings_morphe_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val morpheSub = TextView(this).apply {
            text = getString(R.string.settings_morphe_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        val morpheGuideBtn = UiStyle.button(
            this,
            getString(R.string.settings_morphe_btn),
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 20f,
            strokeColor = p.outline,
            heightDp = 46f
        ).apply {
            setOnClickListener { showMorpheGuideDialog() }
        }
        val morpheCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(morpheTitle)
            addView(morpheSub)
            addView(morpheGuideBtn)
        }

        // Languages Card
        val langTitle = TextView(this).apply {
            text = getString(R.string.settings_languages_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val langSub = TextView(this).apply {
            text = getString(R.string.settings_languages_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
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

        // Quran Display Card
        val quranTitle = TextView(this).apply {
            text = getString(R.string.settings_quran_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val quranSub = TextView(this).apply {
            text = getString(R.string.settings_quran_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        quranArabicBtn = UiStyle.button(this, "", p.primaryContainer, p.onPrimaryContainer, radiusDp = 20f, heightDp = 46f).apply {
            setOnClickListener {
                val next = !SetupPrefs.isQuranArabicDefault(this@SettingsActivity)
                SetupPrefs.setQuranArabicDefault(this@SettingsActivity, next)
                renderQuranToggle()
            }
        }
        val quranCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(quranTitle)
            addView(quranSub)
            addView(quranArabicBtn)
        }

        // Reading Sources Card
        val readingTitle = TextView(this).apply {
            text = getString(R.string.settings_reading_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val readingSub = TextView(this).apply {
            text = getString(R.string.settings_reading_sub)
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

        // Block Screen Game Card
        val gameTitle = TextView(this).apply {
            text = getString(R.string.settings_game_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val gameSub = TextView(this).apply {
            text = getString(R.string.settings_game_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        gameToggleBtn = UiStyle.button(this, "", p.secondaryContainer, p.onSecondaryContainer, radiusDp = 20f, heightDp = 46f).apply {
            setOnClickListener {
                val next = !SetupPrefs.isGameEnabled(this@SettingsActivity)
                SetupPrefs.setGameEnabled(this@SettingsActivity, next)
                renderGameToggle()
            }
        }
        val gameCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(gameTitle)
            addView(gameSub)
            addView(gameToggleBtn)
        }

        // Privacy & Device Setup Card
        val privacyTitle = TextView(this).apply {
            text = getString(R.string.settings_privacy_title)
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val privacySub = TextView(this).apply {
            text = getString(R.string.settings_privacy_sub)
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        val setupBtn = UiStyle.button(
            this,
            getString(R.string.settings_setup_btn),
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 20f,
            strokeColor = p.outline,
            heightDp = 46f
        ).apply {
            setOnClickListener {
                startActivity(Intent(this@SettingsActivity, SetupActivity::class.java))
            }
        }
        val privacyCard = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 20f).apply {
            addView(privacyTitle)
            addView(privacySub)
            addView(setupBtn)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(headerRow)
            addView(safeSearchCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp20 })
            addView(shieldCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(morpheCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(languagesCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(quranCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(readingCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(gameCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
            addView(privacyCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp16 })
        }
        UiStyle.applyEdgeToEdgeInsets(root)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(p.surface)
            addView(root)
        })
    }

    override fun onResume() {
        super.onResume()
        renderSafeSearchToggle()
        renderScreenShieldControls()
        renderKeywordCount()
        renderLanguages()
        renderQuranToggle()
        renderCategories()
        renderGameToggle()
    }

    private fun renderSafeSearchToggle() {
        val enabled = SetupPrefs.isSafeSearchEnabled(this)
        if (enabled) {
            safeSearchBtn.text = getString(R.string.settings_safesearch_on)
            safeSearchBtn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 20f, this)
            safeSearchBtn.setTextColor(p.onPrimaryContainer)
        } else {
            safeSearchBtn.text = getString(R.string.settings_safesearch_off)
            safeSearchBtn.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurfaceVariant and 0x33FFFFFF), 20f, this, p.outline)
            safeSearchBtn.setTextColor(p.onSurfaceVariant)
        }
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

        val shieldOn = SetupPrefs.isScreenShieldEnabled(this)
        if (shieldOn) {
            screenShieldBtn.text = getString(R.string.settings_shield_toggle_on)
            screenShieldBtn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 20f, this)
            screenShieldBtn.setTextColor(p.onPrimaryContainer)
        } else {
            screenShieldBtn.text = getString(R.string.settings_shield_toggle_off)
            screenShieldBtn.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurfaceVariant and 0x33FFFFFF), 20f, this, p.outline)
            screenShieldBtn.setTextColor(p.onSurfaceVariant)
        }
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
                    val next = SetupPrefs.getSelectedLanguages(this@SettingsActivity).toMutableSet()
                    if (code in next) {
                        if (next.size == 1) {
                            Toast.makeText(this@SettingsActivity, getString(R.string.settings_languages_min), Toast.LENGTH_SHORT).show()
                            return@setOnClickListener
                        }
                        next.remove(code)
                    } else {
                        next.add(code)
                    }
                    SetupPrefs.setSelectedLanguages(this@SettingsActivity, next)
                    renderLanguages()
                }
            }
            languagesContainer.addView(
                btn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = margin }
            )
        }
    }

    private fun renderQuranToggle() {
        val enabled = SetupPrefs.isQuranArabicDefault(this)
        if (enabled) {
            quranArabicBtn.text = getString(R.string.settings_quran_on)
            quranArabicBtn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 20f, this)
            quranArabicBtn.setTextColor(p.onPrimaryContainer)
        } else {
            quranArabicBtn.text = getString(R.string.settings_quran_off)
            quranArabicBtn.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurfaceVariant and 0x33FFFFFF), 20f, this, p.outline)
            quranArabicBtn.setTextColor(p.onSurfaceVariant)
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
                    val next = SetupPrefs.getSelectedCategories(this@SettingsActivity).toMutableSet()
                    if (key in next) {
                        if (next.size == 1) {
                            Toast.makeText(this@SettingsActivity, getString(R.string.settings_reading_min), Toast.LENGTH_SHORT).show()
                            return@setOnClickListener
                        }
                        next.remove(key)
                    } else {
                        next.add(key)
                    }
                    SetupPrefs.setSelectedCategories(this@SettingsActivity, next)
                    renderCategories()
                }
            }
            categoriesContainer.addView(
                btn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = margin }
            )
        }
    }

    private fun renderGameToggle() {
        val enabled = SetupPrefs.isGameEnabled(this)
        if (enabled) {
            gameToggleBtn.text = getString(R.string.settings_game_on)
            gameToggleBtn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 20f, this)
            gameToggleBtn.setTextColor(p.onPrimaryContainer)
        } else {
            gameToggleBtn.text = getString(R.string.settings_game_off)
            gameToggleBtn.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurfaceVariant and 0x33FFFFFF), 20f, this, p.outline)
            gameToggleBtn.setTextColor(p.onSurfaceVariant)
        }
    }
}
