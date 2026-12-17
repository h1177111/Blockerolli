package com.example.blocker

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.net.InetAddress

object ProtectionTester {
    private const val TEST_DOMAIN = "example.com"
    private const val TEST_URL = "https://example.com"

    fun showExampleComTestDialog(activity: Activity, p: M3Palette) {
        val dp8 = UiStyle.dp(activity, 8f)
        val dp12 = UiStyle.dp(activity, 12f)
        val dp16 = UiStyle.dp(activity, 16f)

        val titleView = TextView(activity).apply {
            text = activity.getString(R.string.test_example_title)
            textSize = 20f
            setTextColor(p.onSurface)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val dnsResultView = TextView(activity).apply {
            text = activity.getString(R.string.test_example_checking)
            textSize = 14f
            setTextColor(p.onSurface)
            setLineSpacing(0f, 1.3f)
            setPadding(0, dp12 / 2, 0, dp8)
        }
        val overlayResultView = TextView(activity).apply {
            val ok = Settings.canDrawOverlays(activity)
            text = activity.getString(
                if (ok) R.string.test_example_overlay_ok else R.string.test_example_overlay_missing
            )
            textSize = 13f
            setTextColor(if (ok) p.primary else p.error)
            setLineSpacing(0f, 1.25f)
            setPadding(0, 0, 0, dp8)
        }
        val tipView = TextView(activity).apply {
            text = activity.getString(R.string.test_example_note)
            textSize = 12f
            setTextColor(p.onSurfaceVariant)
            setLineSpacing(0f, 1.25f)
            setPadding(0, 0, 0, dp16)
        }

        val holder = arrayOfNulls<AlertDialog>(1)
        val openBrowserBtn = UiStyle.button(
            activity,
            activity.getString(R.string.test_example_open_browser),
            p.primary,
            p.onPrimary,
            radiusDp = 22f,
            heightDp = 46f
        ).apply {
            setOnClickListener {
                holder[0]?.dismiss()
                BlockVpnService.clearExampleRedirectSuppression()
                try {
                    activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TEST_URL)))
                } catch (_: Exception) {
                    Toast.makeText(activity, TEST_URL, Toast.LENGTH_SHORT).show()
                }
            }
        }
        val previewBtn = UiStyle.button(
            activity,
            activity.getString(R.string.test_example_preview_screen),
            p.secondaryContainer,
            p.onSecondaryContainer,
            radiusDp = 22f,
            heightDp = 46f
        ).apply {
            setOnClickListener {
                holder[0]?.dismiss()
                activity.startActivity(
                    Intent(activity, BlockActivity::class.java)
                        .putExtra(BlockActivity.EXTRA_HOST, TEST_DOMAIN)
                )
            }
        }
        val closeBtn = UiStyle.button(
            activity,
            activity.getString(R.string.slow_unlock_close),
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
            addView(dnsResultView)
            addView(overlayResultView)
            addView(tipView)
            addView(openBrowserBtn)
            addView(
                previewBtn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp8 }
            )
            addView(
                closeBtn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp8 }
            )
        }
        val dialog = AlertDialog.Builder(activity).setView(content).create()
        holder[0] = dialog
        dialog.window?.setBackgroundDrawable(UiStyle.roundedBg(p.surfaceContainerHigh, 28f, activity))
        dialog.show()

        runDnsDiagnosis(activity) { statusText, isHealthy ->
            if (!activity.isFinishing && !activity.isDestroyed && dialog.isShowing) {
                dnsResultView.text = statusText
                dnsResultView.setTextColor(if (isHealthy) p.primary else p.error)
            }
        }
    }

    private fun runDnsDiagnosis(
        activity: Activity,
        onResult: (message: String, ok: Boolean) -> Unit
    ) {
        if (Allowlist.isAllowed(activity, TEST_DOMAIN)) {
            onResult(activity.getString(R.string.test_example_dns_allowlisted), false)
            return
        }
        val vpnOn = BlockVpnService.isRunning
        val dnsStatus = DnsDetector.detectUnderlyingFamilyDns(activity)
        if (!vpnOn) {
            val msg = if (dnsStatus.isFamilyDnsActive) {
                activity.getString(R.string.test_example_dns_family_only, dnsStatus.matchedValue)
            } else {
                activity.getString(R.string.test_example_dns_vpn_off)
            }
            onResult(msg, dnsStatus.isFamilyDnsActive)
            return
        }

        Thread {
            BlockVpnService.suppressExampleRedirectFor(2500L)
            val resolvedIp = try {
                InetAddress.getAllByName(TEST_DOMAIN).firstOrNull()?.hostAddress
            } catch (_: Exception) {
                null
            }
            activity.runOnUiThread {
                if (resolvedIp == null) {
                    onResult(activity.getString(R.string.test_example_dns_blocked), true)
                } else {
                    onResult(activity.getString(R.string.test_example_dns_resolved, resolvedIp), false)
                }
            }
        }.apply {
            isDaemon = true
            start()
        }
    }
}
