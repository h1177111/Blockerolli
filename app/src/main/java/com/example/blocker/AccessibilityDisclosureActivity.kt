package com.example.blocker

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class AccessibilityDisclosureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = UiStyle.palette(this)
        UiStyle.applyWindowChrome(this, p)

        val dp8 = UiStyle.dp(this, 8f)
        val dp12 = UiStyle.dp(this, 12f)
        val dp16 = UiStyle.dp(this, 16f)
        val dp20 = UiStyle.dp(this, 20f)

        val badge = UiStyle.statusBadge(
            this,
            getString(R.string.disclosure_badge),
            p.primaryContainer,
            p.onPrimaryContainer
        )
        val titleView = TextView(this).apply {
            text = getString(R.string.disclosure_title)
            textSize = 26f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(0, dp12, 0, dp8)
        }
        val introView = TextView(this).apply {
            text = getString(R.string.disclosure_intro)
            textSize = 14f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.35f)
        }

        fun infoCard(headingRes: Int, bodyRes: Int): LinearLayout {
            val heading = TextView(this).apply {
                text = getString(headingRes)
                textSize = 16f
                setTextColor(p.onSurface)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(0, 0, 0, dp8 / 2)
            }
            val body = TextView(this).apply {
                text = getString(bodyRes)
                textSize = 13f
                setTextColor(p.onSurfaceVariant)
                setLineSpacing(0f, 1.35f)
            }
            return UiStyle.card(this, p.surfaceContainer, radiusDp = 22f, paddingDp = 18f, strokeColor = p.outline).apply {
                addView(heading)
                addView(body)
            }
        }

        val readsCard = infoCard(R.string.disclosure_reads_heading, R.string.disclosure_reads_body)
        val skipsCard = infoCard(R.string.disclosure_skips_heading, R.string.disclosure_skips_body)
        val localCard = infoCard(R.string.disclosure_local_heading, R.string.disclosure_local_body)

        val continueBtn = UiStyle.button(
            this,
            getString(R.string.disclosure_continue_btn),
            p.primary,
            p.onPrimary
        ).apply {
            setOnClickListener {
                Toast.makeText(
                    this@AccessibilityDisclosureActivity,
                    getString(R.string.disclosure_toast_hint),
                    Toast.LENGTH_LONG
                ).show()
                try {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                } catch (_: Exception) {
                    Toast.makeText(
                        this@AccessibilityDisclosureActivity,
                        getString(R.string.disclosure_fallback_toast),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                finish()
            }
        }

        val laterBtn = UiStyle.button(
            this,
            getString(R.string.disclosure_later_btn),
            p.surfaceContainerHigh,
            p.onSurface,
            strokeColor = p.outline
        ).apply {
            setOnClickListener { finish() }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(badge, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(titleView)
            addView(introView)
            addView(readsCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp20 })
            addView(skipsCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp12 })
            addView(localCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp12 })
            addView(continueBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp20 })
            addView(laterBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp12 })
        }
        UiStyle.applyEdgeToEdgeInsets(root)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(p.surface)
            addView(root)
        })
    }
}
