package com.example.blocker

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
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
            text = "Settings"
            textSize = 28f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val doneBtn = UiStyle.chipButton(this, "Done", p.primary, p.onPrimary).apply {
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
            text = "SafeSearch"
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val safeSub = TextView(this).apply {
            text = "Enforce strict SafeSearch on Google, Bing, and DuckDuckGo via DNS. YouTube is left untouched."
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
                        title = "Turn off SafeSearch?",
                        subtitle = "Type this 50-character code (no paste) to turn off SafeSearch:",
                        confirmLabel = "Turn off",
                        cancelLabel = "Keep on"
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
            text = "Screen shield (Accessibility)"
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val shieldSub = TextView(this).apply {
            text = "Covers sensitive posts, NSFW cards, and 18+ toggles in X, Reddit, and browsers instead of closing the whole app."
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        accessibilityStatusBtn = UiStyle.button(this, "", p.secondaryContainer, p.onSecondaryContainer, radiusDp = 20f, heightDp = 46f).apply {
            setOnClickListener { openAccessibilitySettings() }
        }
        screenShieldBtn = UiStyle.button(this, "", p.primaryContainer, p.onPrimaryContainer, radiusDp = 20f, heightDp = 46f).apply {
            setOnClickListener {
                val current = SetupPrefs.isScreenShieldEnabled(this@SettingsActivity)
                val next = !current
                if (ProtectionPolicy.isToggleLoosening(current, next)) {
                    ChallengeDialog.confirm50CharCode(
                        activity = this@SettingsActivity,
                        p = p,
                        title = "Turn off Screen shield?",
                        subtitle = "Type this 50-character code (no paste) to turn off Screen shield:",
                        confirmLabel = "Turn off",
                        cancelLabel = "Keep on"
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
            text = "Covers X sensitive-media toggles, warning screens, captions, and URLs. Accessibility reads on-screen text/labels only and cannot inspect unlabelled photos or videos."
            textSize = 12f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp12, 0, dp12)
        }
        val kwTitle = TextView(this).apply {
            text = "Personal hidden words (masked on-device)"
            textSize = 14f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(0, dp8 / 2, 0, dp8)
        }
        keywordInput = UiStyle.textField(this, "Type word (at least 3 chars)", p).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }
        val kwAddBtn = UiStyle.chipButton(this, "Add hidden word", p.primary, p.onPrimary).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                val added = SetupPrefs.addPersonalKeyword(this@SettingsActivity, keywordInput.text.toString())
                if (added) {
                    keywordInput.setText("")
                    renderKeywordCount()
                    Toast.makeText(this@SettingsActivity, "Saved hidden word on-device.", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@SettingsActivity, "Enter at least 3 characters.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val kwClearBtn = UiStyle.chipButton(
            this,
            "Clear all",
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
                    title = "Clear hidden words?",
                    subtitle = "Type this 50-character code (no paste) to remove all $count saved hidden words:",
                    confirmLabel = "Clear",
                    cancelLabel = "Keep them"
                ) {
                    SetupPrefs.clearPersonalKeywords(this@SettingsActivity)
                    renderKeywordCount()
                    Toast.makeText(this@SettingsActivity, "Hidden words cleared.", Toast.LENGTH_SHORT).show()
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
                    leftMargin = dp8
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
            text = "Extra protection · Reddit (Morphe)"
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val morpheSub = TextView(this).apply {
            text = "Optional advanced step: remove Reddit's 18+ toggle externally using Morphe patches so it cannot be switched back on."
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        val morpheGuideBtn = UiStyle.button(
            this,
            "Patch Reddit with Morphe (guide)",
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
            text = "Languages"
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val langSub = TextView(this).apply {
            text = "Pick which languages appear on home and block screens"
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
            text = "Quran display"
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val quranSub = TextView(this).apply {
            text = "By default, Quran verses show in Arabic with an English (or chosen language) translation below in smaller muted text."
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
            text = "Reading sources"
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val readingSub = TextView(this).apply {
            text = "Choose what appears when sites or apps are blocked"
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
            text = "Block screen distraction"
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val gameSub = TextView(this).apply {
            text = "Keep quick calm games (Memory Match & Tic-Tac-Toe) available on block pages"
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
            text = "On-device & setup"
            textSize = 18f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val privacySub = TextView(this).apply {
            text = "All rules, allowlists, hidden words, and passages stay on your phone. Nothing is sent off-device."
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp8 / 2, 0, dp12)
        }
        val setupBtn = UiStyle.button(
            this,
            "Open setup & device permissions",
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
            setPadding(dp20, UiStyle.dp(this@SettingsActivity, 44f), dp20, UiStyle.dp(this@SettingsActivity, 32f))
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
            safeSearchBtn.text = "SafeSearch (Google, Bing, DuckDuckGo) · On"
            safeSearchBtn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 20f, this)
            safeSearchBtn.setTextColor(p.onPrimaryContainer)
        } else {
            safeSearchBtn.text = "SafeSearch (Google, Bing, DuckDuckGo) · Off"
            safeSearchBtn.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurfaceVariant and 0x33FFFFFF), 20f, this, p.outline)
            safeSearchBtn.setTextColor(p.onSurfaceVariant)
        }
    }

    private fun renderScreenShieldControls() {
        val permGranted = SetupPrefs.isAccessibilityServiceEnabled(this)
        if (permGranted) {
            accessibilityStatusBtn.text = "Accessibility service · Active"
            accessibilityStatusBtn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 20f, this)
            accessibilityStatusBtn.setTextColor(p.onPrimaryContainer)
        } else {
            accessibilityStatusBtn.text = "Enable Screen Shield in Accessibility"
            accessibilityStatusBtn.background = UiStyle.rippleBg(p.tertiaryContainer, (p.onTertiaryContainer and 0x33FFFFFF), 20f, this)
            accessibilityStatusBtn.setTextColor(p.onTertiaryContainer)
        }

        val shieldOn = SetupPrefs.isScreenShieldEnabled(this)
        if (shieldOn) {
            screenShieldBtn.text = "Cover NSFW cards & 18+ toggles · On"
            screenShieldBtn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 20f, this)
            screenShieldBtn.setTextColor(p.onPrimaryContainer)
        } else {
            screenShieldBtn.text = "Cover NSFW cards & 18+ toggles · Off"
            screenShieldBtn.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurfaceVariant and 0x33FFFFFF), 20f, this, p.outline)
            screenShieldBtn.setTextColor(p.onSurfaceVariant)
        }
    }

    private fun renderKeywordCount() {
        val count = SetupPrefs.getPersonalKeywords(this).size
        keywordCountView.text = when (count) {
            0 -> "0 hidden words saved"
            1 -> "1 hidden word saved (kept hidden)"
            else -> "$count hidden words saved (kept hidden)"
        }
    }

    private fun openAccessibilitySettings() {
        Toast.makeText(
            this,
            "Select Blocker Screen Shield. On Android 13+, tap App Info ⋮ > Allow restricted settings first if greyed out.",
            Toast.LENGTH_LONG
        ).show()
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(this, "Open Android Settings > Accessibility.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showMorpheGuideDialog() {
        val dp12 = UiStyle.dp(this, 12f)
        val dp16 = UiStyle.dp(this, 16f)
        val titleView = TextView(this).apply {
            text = "Patch Reddit externally (Morphe)"
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val bodyView = TextView(this).apply {
            text = "Blocker never ships or modifies third-party APKs itself. For stronger Reddit protection:\n\n" +
                "1. Install Morphe Manager and load a verified .mpp patch bundle that targets com.reddit.frontpage to remove the 18+ / NSFW settings toggle.\n\n" +
                "2. Patch an official stock Reddit APK externally and replace Reddit with the patched build.\n\n" +
                "3. Keep Screen Shield + Family DNS enabled in Blocker so browser links and unpatched toggles stay covered."
            textSize = 14f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.35f)
            setPadding(0, dp12 / 2, 0, dp16)
        }
        val holder = arrayOfNulls<AlertDialog>(1)
        val closeBtn = UiStyle.button(this, "Got it", p.primary, p.onPrimary, radiusDp = 22f, heightDp = 46f).apply {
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
                label = if (active) "Selected · $label" else label,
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
                            Toast.makeText(this@SettingsActivity, "Keep at least one language selected.", Toast.LENGTH_SHORT).show()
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
            quranArabicBtn.text = "Arabic Quran + translation below · On"
            quranArabicBtn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 20f, this)
            quranArabicBtn.setTextColor(p.onPrimaryContainer)
        } else {
            quranArabicBtn.text = "Arabic Quran + translation below · Off"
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
                label = if (active) "Selected · $label" else label,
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
                            Toast.makeText(this@SettingsActivity, "Keep at least one reading source selected.", Toast.LENGTH_SHORT).show()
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
            gameToggleBtn.text = "Quick game on block screen · On"
            gameToggleBtn.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 20f, this)
            gameToggleBtn.setTextColor(p.onPrimaryContainer)
        } else {
            gameToggleBtn.text = "Quick game on block screen · Off"
            gameToggleBtn.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurfaceVariant and 0x33FFFFFF), 20f, this, p.outline)
            gameToggleBtn.setTextColor(p.onSurfaceVariant)
        }
    }
}
