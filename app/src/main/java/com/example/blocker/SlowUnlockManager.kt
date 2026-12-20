package com.example.blocker

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Typeface
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

object SlowUnlockManager {
    private const val PREFS = "blocker_prefs"
    private const val KEY_DURATION_HOURS = "slow_unlock_hours"
    private const val KEY_REQUESTED_AT = "slow_unlock_requested_at"
    private const val KEY_LOCKED_SCOPES = "slow_unlock_scopes"

    fun getDuration(context: Context): SlowUnlockDuration {
        val hours = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_DURATION_HOURS, SlowUnlockDuration.OFF.hours)
        return SlowUnlockDuration.fromHours(hours)
    }

    fun setDuration(context: Context, duration: SlowUnlockDuration) {
        BlockerLog.d("BlockerSlowUnlock") { "Slow Unlock duration set to $duration" }
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_DURATION_HOURS, duration.hours)
        if (duration == SlowUnlockDuration.OFF) {
            editor.remove(KEY_REQUESTED_AT)
        }
        editor.apply()
    }

    fun getLockedScopes(context: Context): Set<SlowUnlockScope> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_LOCKED_SCOPES)) {
            return SlowUnlockPolicy.defaultScopes
        }
        val raw = prefs.getStringSet(KEY_LOCKED_SCOPES, emptySet()) ?: emptySet()
        return raw.mapNotNull { name ->
            try {
                SlowUnlockScope.valueOf(name)
            } catch (_: Exception) {
                null
            }
        }.toSet()
    }

    fun isScopeLocked(context: Context, scope: SlowUnlockScope): Boolean =
        scope in getLockedScopes(context)

    fun setScopeLocked(context: Context, scope: SlowUnlockScope, locked: Boolean) {
        val next = getLockedScopes(context).toMutableSet()
        if (locked) next.add(scope) else next.remove(scope)
        BlockerLog.d("BlockerSlowUnlock") { "Slow Unlock scope $scope locked=$locked" }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_LOCKED_SCOPES, HashSet(next.map { it.name }))
            .apply()
    }

    fun getState(context: Context, now: Long = System.currentTimeMillis()): SlowUnlockState {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val duration = SlowUnlockDuration.fromHours(prefs.getInt(KEY_DURATION_HOURS, SlowUnlockDuration.OFF.hours))
        val requestedAt = prefs.getLong(KEY_REQUESTED_AT, 0L)
        return SlowUnlockPolicy.evaluate(duration, requestedAt, now)
    }

    fun requestUnlock(context: Context, now: Long = System.currentTimeMillis()) {
        BlockerLog.d("BlockerSlowUnlock") { "Slow Unlock timer started at $now (${getDuration(context)})" }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_REQUESTED_AT, now)
            .apply()
    }

    fun cancelUnlock(context: Context) {
        BlockerLog.d("BlockerSlowUnlock") { "Slow Unlock timer cleared" }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_REQUESTED_AT)
            .apply()
    }

    fun requireSlowUnlockOrProceed(
        activity: Activity,
        p: M3Palette,
        actionLabel: String,
        scope: SlowUnlockScope? = null,
        onStateChanged: () -> Unit = {},
        onReadyToProceed: () -> Unit
    ) {
        val state = getState(activity)
        if (!SlowUnlockPolicy.isScopeGated(state.duration, getLockedScopes(activity), scope)) {
            onReadyToProceed()
            return
        }
        when (state.status) {
            SlowUnlockStatus.DISABLED,
            SlowUnlockStatus.READY -> onReadyToProceed()

            SlowUnlockStatus.WAITING -> {
                showWaitingDialog(activity, p, actionLabel, state, onStateChanged)
            }

            SlowUnlockStatus.LOCKED,
            SlowUnlockStatus.EXPIRED -> {
                if (state.status == SlowUnlockStatus.EXPIRED) {
                    cancelUnlock(activity)
                }
                ChallengeDialog.confirm50CharCode(
                    activity = activity,
                    p = p,
                    title = activity.getString(R.string.slow_unlock_request_title, state.duration.hours),
                    subtitle = activity.getString(
                        R.string.slow_unlock_request_sub,
                        actionLabel,
                        state.duration.hours
                    ),
                    confirmLabel = activity.getString(R.string.slow_unlock_request_btn, state.duration.hours),
                    cancelLabel = activity.getString(R.string.slow_unlock_keep_locked)
                ) {
                    requestUnlock(activity)
                    Toast.makeText(
                        activity,
                        activity.getString(R.string.slow_unlock_started_toast, state.duration.hours),
                        Toast.LENGTH_LONG
                    ).show()
                    onStateChanged()
                }
            }
        }
    }

    private fun showWaitingDialog(
        activity: Activity,
        p: M3Palette,
        actionLabel: String,
        state: SlowUnlockState,
        onStateChanged: () -> Unit
    ) {
        val dp12 = UiStyle.dp(activity, 12f)
        val dp16 = UiStyle.dp(activity, 16f)
        val titleView = TextView(activity).apply {
            text = activity.getString(R.string.slow_unlock_waiting_title)
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val bodyView = TextView(activity).apply {
            text = activity.getString(
                R.string.slow_unlock_waiting_sub,
                actionLabel,
                SlowUnlockPolicy.formatDurationExact(state.remainingWaitMillis)
            )
            textSize = 14f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.3f)
            setPadding(0, dp12 / 2, 0, dp16)
        }
        val holder = arrayOfNulls<AlertDialog>(1)
        val closeBtn = UiStyle.button(
            activity,
            activity.getString(R.string.slow_unlock_close),
            p.primary,
            p.onPrimary,
            radiusDp = 22f,
            heightDp = 46f
        ).apply {
            setOnClickListener { holder[0]?.dismiss() }
        }
        val cancelBtn = UiStyle.button(
            activity,
            activity.getString(R.string.slow_unlock_cancel),
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 22f,
            strokeColor = p.outline,
            heightDp = 46f
        ).apply {
            setOnClickListener {
                holder[0]?.dismiss()
                cancelUnlock(activity)
                Toast.makeText(
                    activity,
                    activity.getString(R.string.slow_unlock_cancelled_toast),
                    Toast.LENGTH_SHORT
                ).show()
                onStateChanged()
            }
        }
        val content = UiStyle.card(activity, p.surfaceContainerHigh, radiusDp = 28f, paddingDp = 24f).apply {
            addView(titleView)
            addView(bodyView)
            addView(closeBtn)
            addView(
                cancelBtn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp12 }
            )
        }
        val dialog = AlertDialog.Builder(activity).setView(content).create()
        holder[0] = dialog
        dialog.window?.setBackgroundDrawable(UiStyle.roundedBg(p.surfaceContainerHigh, 28f, activity))
        dialog.show()
    }
}
