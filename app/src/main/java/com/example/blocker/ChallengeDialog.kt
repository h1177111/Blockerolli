package com.example.blocker

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.text.InputType
import android.view.ActionMode
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

object ChallengeDialog {
    fun modeLabel(context: Activity, mode: AppMode): String = when (mode) {
        AppMode.ALLOW -> context.getString(R.string.mode_allow)
        AppMode.DELAY -> context.getString(R.string.mode_delay)
        AppMode.BLOCK -> context.getString(R.string.mode_block)
    }

    fun promptTempBlockMinutes(
        activity: Activity,
        p: M3Palette,
        title: String,
        subtitle: String,
        onMinutesChosen: (Int) -> Unit
    ) {
        val dp6 = UiStyle.dp(activity, 6f)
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
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.3f)
            setPadding(0, dp6, 0, dp12)
        }

        val input = UiStyle.textField(activity, activity.getString(R.string.temp_block_minutes_hint), p).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            setText("30")
        }

        val dialogHolder = arrayOfNulls<AlertDialog>(1)
        val presetsRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        TempBlockPolicy.quickPresetMinutes.forEachIndexed { idx, mins ->
            val chip = UiStyle.chipButton(
                context = activity,
                label = activity.getString(R.string.temp_block_preset_mins, mins),
                fillColor = p.primaryContainer,
                textColor = p.onPrimaryContainer
            ).apply {
                setOnClickListener {
                    input.setText(mins.toString())
                    input.setSelection(input.text.length)
                }
            }
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            if (idx > 0) lp.marginStart = dp6
            presetsRow.addView(chip, lp)
        }

        val startBtn = UiStyle.button(
            activity,
            activity.getString(R.string.temp_block_start_btn),
            p.primary,
            p.onPrimary,
            radiusDp = 22f,
            heightDp = 46f
        ).apply {
            setOnClickListener {
                val mins = TempBlockPolicy.parseMinutesInput(input.text.toString())
                if (mins == null) {
                    Toast.makeText(activity, activity.getString(R.string.temp_block_invalid_minutes), Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                dialogHolder[0]?.dismiss()
                onMinutesChosen(mins)
            }
        }
        val cancelBtn = UiStyle.button(
            activity,
            activity.getString(R.string.temp_block_cancel),
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 22f,
            strokeColor = p.outline,
            heightDp = 46f
        ).apply {
            setOnClickListener { dialogHolder[0]?.dismiss() }
        }

        val content = UiStyle.card(activity, p.surfaceContainerHigh, radiusDp = 28f, paddingDp = 24f).apply {
            addView(titleView)
            addView(subtitleView)
            addView(presetsRow)
            addView(
                input,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp12 }
            )
            addView(
                startBtn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp16 }
            )
            addView(
                cancelBtn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp12 }
            )
        }

        val dialog = AlertDialog.Builder(activity).setView(content).create()
        dialogHolder[0] = dialog
        dialog.window?.setBackgroundDrawable(UiStyle.roundedBg(p.surfaceContainerHigh, 28f, activity))
        dialog.show()
    }

    fun chooseAppMode(
        activity: Activity,
        p: M3Palette,
        app: ManagedApp,
        onApplied: (AppMode) -> Unit
    ) {
        val dp8 = UiStyle.dp(activity, 8f)
        val dp16 = UiStyle.dp(activity, 16f)
        val directTempRem = AppRules.getTempBlockRemainingMillis(activity, app.packageName)
        val titleView = TextView(activity).apply {
            text = app.label
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val subtitleText = if (directTempRem > 0L) {
            activity.getString(
                R.string.mode_subtitle_temp_block,
                modeLabel(activity, app.mode),
                TempBlockPolicy.formatShortRemaining(directTempRem)
            )
        } else {
            activity.getString(R.string.mode_subtitle, modeLabel(activity, app.mode))
        }
        val subtitleView = TextView(activity).apply {
            text = subtitleText
            textSize = 13f
            setTextColor(p.onSurfaceVariant)
            setPadding(0, dp8 / 2, 0, dp16)
        }

        val dialogHolder = arrayOfNulls<AlertDialog>(1)
        val content = UiStyle.card(activity, p.surfaceContainerHigh, radiusDp = 28f, paddingDp = 24f).apply {
            addView(titleView)
            addView(subtitleView)
        }

        val tempBlockBtn = UiStyle.button(
            context = activity,
            label = if (directTempRem > 0L) {
                activity.getString(R.string.temp_block_app_extend_btn)
            } else {
                activity.getString(R.string.temp_block_app_btn)
            },
            fillColor = p.secondaryContainer,
            textColor = p.onSecondaryContainer,
            radiusDp = 20f,
            heightDp = 46f
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setOnClickListener {
                dialogHolder[0]?.dismiss()
                promptTempBlockMinutes(
                    activity = activity,
                    p = p,
                    title = activity.getString(R.string.temp_block_app_title, app.label),
                    subtitle = activity.getString(R.string.temp_block_app_sub)
                ) { mins ->
                    AppRules.setTempBlock(activity, app.packageName, mins)
                    Toast.makeText(
                        activity,
                        activity.getString(R.string.temp_block_app_started_toast, app.label, mins),
                        Toast.LENGTH_SHORT
                    ).show()
                    onApplied(AppMode.BLOCK)
                }
            }
        }
        content.addView(
            tempBlockBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp8 }
        )

        if (directTempRem > 0L) {
            val endTempBtn = UiStyle.button(
                context = activity,
                label = activity.getString(R.string.temp_block_end_early_btn),
                fillColor = p.surface,
                textColor = p.onSurface,
                radiusDp = 20f,
                strokeColor = p.outline,
                heightDp = 46f
            ).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setOnClickListener {
                    dialogHolder[0]?.dismiss()
                    SlowUnlockManager.requireSlowUnlockOrProceed(
                        activity = activity,
                        p = p,
                        actionLabel = activity.getString(R.string.slow_unlock_action_end_temp_block),
                        scope = SlowUnlockScope.APP_RULES
                    ) {
                        confirm50CharCode(
                            activity = activity,
                            p = p,
                            title = activity.getString(R.string.temp_block_end_title),
                            subtitle = activity.getString(R.string.temp_block_end_app_sub, app.label),
                            confirmLabel = activity.getString(R.string.temp_block_end_confirm),
                            cancelLabel = activity.getString(R.string.settings_keep_on)
                        ) {
                            AppRules.clearTempBlock(activity, app.packageName)
                            Toast.makeText(activity, activity.getString(R.string.temp_block_ended_toast), Toast.LENGTH_SHORT).show()
                            onApplied(AppRules.getMode(activity, app.packageName))
                        }
                    }
                }
            }
            content.addView(
                endTempBtn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp8 }
            )
        }

        for (candidate in listOf(AppMode.BLOCK, AppMode.DELAY, AppMode.ALLOW)) {
            val isCurrent = candidate == app.mode && directTempRem <= 0L
            val loosening = ProtectionPolicy.isLoosening(app.mode, candidate)
            val needs50Char = ProtectionPolicy.requires50CharChallengeForModeChange(app.mode, candidate)
            val label = buildString {
                append(modeLabel(activity, candidate))
                if (isCurrent) append(activity.getString(R.string.mode_current_suffix))
                else if (needs50Char) append(activity.getString(R.string.mode_check_suffix))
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
                    if (isCurrent) return@setOnClickListener
                    if (loosening) {
                        val currentLabel = modeLabel(activity, app.mode)
                        val nextLabel = modeLabel(activity, candidate)
                        SlowUnlockManager.requireSlowUnlockOrProceed(
                            activity = activity,
                            p = p,
                            actionLabel = activity.getString(R.string.slow_unlock_action_loosen_app, app.label),
                            scope = SlowUnlockScope.APP_RULES
                        ) {
                            if (needs50Char) {
                                confirm50CharCode(
                                    activity = activity,
                                    p = p,
                                    title = activity.getString(R.string.mode_loosen_title, app.label),
                                    subtitle = activity.getString(R.string.mode_loosen_subtitle, currentLabel, nextLabel),
                                    confirmLabel = activity.getString(R.string.mode_loosen_confirm),
                                    cancelLabel = activity.getString(R.string.mode_loosen_cancel, currentLabel)
                                ) {
                                    AppRules.clearTempBlock(activity, app.packageName)
                                    AppRules.setMode(activity, app.packageName, candidate)
                                    onApplied(candidate)
                                }
                            } else {
                                AppRules.clearTempBlock(activity, app.packageName)
                                AppRules.setMode(activity, app.packageName, candidate)
                                onApplied(candidate)
                            }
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
            textDirection = View.TEXT_DIRECTION_LTR
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setLineSpacing(0f, 1.35f)
            setPadding(dp16, dp12, dp16, dp12)
            background = UiStyle.roundedBg(p.surface, 16f, activity, p.outline)
            isLongClickable = false
            customSelectionActionModeCallback = noMenu
        }
        val input = NoPasteEditText(activity).apply {
            hint = activity.getString(R.string.challenge_input_hint)
            setHintTextColor(p.onSurfaceVariant and 0x99FFFFFF.toInt())
            setTextColor(p.onSurface)
            textSize = 15f
            textDirection = View.TEXT_DIRECTION_LTR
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
                    Toast.makeText(activity, activity.getString(R.string.challenge_mismatch), Toast.LENGTH_SHORT).show()
                }
            }
        }
        val btnRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            addView(confirmBtn)
            addView(cancelBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp12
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
