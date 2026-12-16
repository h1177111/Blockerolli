package com.example.blocker

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.view.ActionMode
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

object ChallengeDialog {
    fun modeLabel(mode: AppMode): String = when (mode) {
        AppMode.ALLOW -> "Allow"
        AppMode.DELAY -> "Delay · 15s"
        AppMode.BLOCK -> "Block"
    }

    fun chooseAppMode(
        activity: Activity,
        p: M3Palette,
        app: ManagedApp,
        onApplied: (AppMode) -> Unit
    ) {
        val dp8 = UiStyle.dp(activity, 8f)
        val dp16 = UiStyle.dp(activity, 16f)
        val titleView = TextView(activity).apply {
            text = app.label
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val subtitleView = TextView(activity).apply {
            text = "Current rule: ${modeLabel(app.mode)} (Block > Delay > Allow)"
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, dp8 / 2, 0, dp16)
        }

        val dialogHolder = arrayOfNulls<AlertDialog>(1)
        val content = UiStyle.card(activity, p.surfaceContainerHigh, radiusDp = 28f, paddingDp = 24f).apply {
            addView(titleView)
            addView(subtitleView)
        }

        for (candidate in listOf(AppMode.BLOCK, AppMode.DELAY, AppMode.ALLOW)) {
            val isCurrent = candidate == app.mode
            val loosening = ProtectionPolicy.isLoosening(app.mode, candidate)
            val label = buildString {
                append(modeLabel(candidate))
                if (isCurrent) append(" · current")
                else if (loosening) append(" · 50-char check")
            }
            val (fill, fg, stroke) = when {
                isCurrent && candidate == AppMode.BLOCK -> Triple(p.errorContainer, p.onErrorContainer, null)
                isCurrent && candidate == AppMode.DELAY -> Triple(p.tertiaryContainer, p.onTertiaryContainer, null)
                isCurrent -> Triple(p.primaryContainer, p.onPrimaryContainer, null)
                else -> Triple(p.surface, p.onSurface, p.outline)
            }
            val btn = UiStyle.button(
                context = activity,
                label = label,
                fillColor = fill,
                textColor = fg,
                radiusDp = 20f,
                strokeColor = stroke,
                heightDp = 46f
            ).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setOnClickListener {
                    dialogHolder[0]?.dismiss()
                    if (candidate == app.mode) return@setOnClickListener
                    if (loosening) {
                        confirm50CharCode(
                            activity = activity,
                            p = p,
                            title = "Loosen rule for ${app.label}?",
                            subtitle = "Type this 50-character code (no paste) to change from ${modeLabel(app.mode)} to ${modeLabel(candidate)}:",
                            confirmLabel = "Change rule",
                            cancelLabel = "Keep ${modeLabel(app.mode)}"
                        ) {
                            AppRules.setMode(activity, app.packageName, candidate)
                            onApplied(candidate)
                        }
                    } else {
                        AppRules.setMode(activity, app.packageName, candidate)
                        onApplied(candidate)
                    }
                }
            }
            content.addView(
                btn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp8 }
            )
        }

        val dialog = AlertDialog.Builder(activity)
            .setView(content)
            .create()
        dialogHolder[0] = dialog
        dialog.window?.setBackgroundDrawable(UiStyle.roundedBg(p.surfaceContainerHigh, 28f, activity))
        dialog.show()
    }

    fun confirm50CharCode(
        activity: Activity,
        p: M3Palette,
        title: String,
        subtitle: String,
        confirmLabel: String,
        cancelLabel: String,
        onVerified: () -> Unit
    ) {
        val chars = "abcdefghjkmnpqrstuvwxyz23456789"
        val code = (1..50).map { chars.random() }.joinToString("")
        val noMenu = object : ActionMode.Callback {
            override fun onCreateActionMode(mode: ActionMode?, menu: Menu?) = false
            override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?) = false
            override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?) = false
            override fun onDestroyActionMode(mode: ActionMode?) {}
        }

        val dp12 = UiStyle.dp(activity, 12f)
        val dp16 = UiStyle.dp(activity, 16f)
        val titleView = TextView(activity).apply {
            text = title
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val subtitleView = TextView(activity).apply {
            text = subtitle
            textSize = 14f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, dp12 / 2, 0, dp12)
        }
        val codeBox = TextView(activity).apply {
            text = code
            textSize = 14f
            setTextColor(p.onSurface)
            typeface = Typeface.MONOSPACE
            setLineSpacing(0f, 1.35f)
            setPadding(dp16, dp12, dp16, dp12)
            background = UiStyle.roundedBg(p.surface, 16f, activity, p.outline)
            isLongClickable = false
            customSelectionActionModeCallback = noMenu
        }
        val input = NoPasteEditText(activity).apply {
            hint = "Type 50-character code (paste disabled)"
            setHintTextColor(p.onSurfaceVariant and 0x99FFFFFF.toInt())
            setTextColor(p.onSurface)
            textSize = 15f
            minHeight = UiStyle.dp(activity, 52f)
            setPadding(dp16, dp12, dp16, dp12)
            background = UiStyle.roundedBg(p.surfaceContainerHigh, 16f, activity, p.outline)
        }

        val dialogHolder = arrayOfNulls<AlertDialog>(1)
        val cancelBtn = UiStyle.button(activity, cancelLabel, p.primary, p.onPrimary, radiusDp = 22f, heightDp = 46f).apply {
            setOnClickListener { dialogHolder[0]?.dismiss() }
        }
        val confirmBtn = UiStyle.button(
            activity,
            confirmLabel,
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 22f,
            strokeColor = p.outline,
            heightDp = 46f
        ).apply {
            setOnClickListener {
                dialogHolder[0]?.dismiss()
                if (input.text.toString() == code) {
                    onVerified()
                } else {
                    Toast.makeText(activity, "Doesn't match. No change made.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val btnRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            addView(confirmBtn)
            addView(cancelBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp12
            })
        }

        val content = UiStyle.card(activity, p.surfaceContainerHigh, radiusDp = 28f, paddingDp = 24f).apply {
            addView(titleView)
            addView(subtitleView)
            addView(codeBox)
            addView(input, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp12
            })
            addView(btnRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp16
            })
        }

        val dialog = AlertDialog.Builder(activity)
            .setView(content)
            .create()
        dialogHolder[0] = dialog
        dialog.window?.setBackgroundDrawable(UiStyle.roundedBg(p.surfaceContainerHigh, 28f, activity))
        dialog.show()
    }
}
