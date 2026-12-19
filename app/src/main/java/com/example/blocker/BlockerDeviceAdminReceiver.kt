package com.example.blocker

import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.widget.LinearLayout
import android.widget.TextView

class BlockerDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        context.getString(R.string.device_admin_disable_warning)
}

object UninstallGuard {
    fun componentName(context: Context): ComponentName =
        ComponentName(context, BlockerDeviceAdminReceiver::class.java)

    fun isActive(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        return dpm.isAdminActive(componentName(context))
    }

    fun buildActivateIntent(context: Context): Intent {
        SetupPrefs.markDeviceAdminActivationPending(context)
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, componentName(context))
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                context.getString(R.string.device_admin_description)
            )
        }
    }

    fun deactivate(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return
        if (dpm.isAdminActive(componentName(context))) {
            dpm.removeActiveAdmin(componentName(context))
        }
    }

    fun showAndroidLimitsDialog(
        activity: Activity,
        p: M3Palette,
        onContinueToSystem: () -> Unit
    ) {
        val dp12 = UiStyle.dp(activity, 12f)
        val dp16 = UiStyle.dp(activity, 16f)
        val titleView = TextView(activity).apply {
            text = activity.getString(R.string.uninstall_guard_limits_title)
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val bodyView = TextView(activity).apply {
            text = activity.getString(R.string.uninstall_guard_limits_body)
            textSize = 14f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.35f)
            setPadding(0, dp12 / 2, 0, dp16)
        }
        val holder = arrayOfNulls<AlertDialog>(1)
        val continueBtn = UiStyle.button(
            activity,
            activity.getString(R.string.uninstall_guard_continue),
            p.primary,
            p.onPrimary,
            radiusDp = 22f,
            heightDp = 46f
        ).apply {
            setOnClickListener {
                holder[0]?.dismiss()
                onContinueToSystem()
            }
        }
        val cancelBtn = UiStyle.button(
            activity,
            activity.getString(R.string.disclosure_later_btn),
            p.surfaceContainerHigh,
            p.onSurface,
            radiusDp = 22f,
            strokeColor = p.outline,
            heightDp = 46f
        ).apply {
            setOnClickListener { holder[0]?.dismiss() }
        }
        val content = UiStyle.card(activity, p.surfaceContainerHigh, radiusDp = 28f, paddingDp = 24f).apply {
            addView(titleView)
            addView(bodyView)
            addView(continueBtn)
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
