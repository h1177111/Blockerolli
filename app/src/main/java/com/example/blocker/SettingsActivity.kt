package com.example.blocker

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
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
            text = "All rules, allowlists, and passages stay on your phone. Nothing is sent off-device."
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
            addView(languagesCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp20 })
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
        renderLanguages()
        renderQuranToggle()
        renderCategories()
        renderGameToggle()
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
