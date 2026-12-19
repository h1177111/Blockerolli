package com.example.blocker

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView

class BlockerAccessibilityService : AccessibilityService() {
    companion object {
        private const val TAG = "BlockerAccessibility"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var wm: WindowManager? = null
    private var overlayView: View? = null
    private var lastOverlayRect: Rect? = null
    private var lastOverlayReason: String = ""
    private var lastSettingsBounceAt: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WindowManager::class.java)
        BlockerLog.d(TAG) { "Accessibility service connected" }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root = rootInActiveWindow
        val pkg = (event?.packageName ?: root?.packageName)?.toString().orEmpty()
        if (pkg.isEmpty() || AppRules.isProtectedApp(this, pkg)) {
            removeOverlay()
            return
        }

        if (root != null && pkg.lowercase() in SettingsGuardPolicy.settingsAndInstallerPackages) {
            val texts = collectWindowTexts(root)
            val slowState = SlowUnlockManager.getState(this)
            val isSlowReady = slowState.duration != SlowUnlockDuration.OFF &&
                slowState.status == SlowUnlockStatus.READY
            val isDeviceAdminActivating = !UninstallGuard.isActive(this) &&
                SetupPrefs.isDeviceAdminActivationPending(this)
            val action = SettingsGuardPolicy.evaluateSettingsWindow(
                packageName = pkg,
                windowTexts = texts,
                guardEnabled = SetupPrefs.isSettingsGuardEnabled(this),
                isSlowUnlockReady = isSlowReady,
                isMaintenancePauseActive = SetupPrefs.isSettingsMaintenancePauseActive(this),
                isDeviceAdminActivationPending = isDeviceAdminActivating
            )
            if (action == SettingsGuardAction.BLOCK_SETTINGS_TAMPER) {
                removeOverlay()
                val now = System.currentTimeMillis()
                if (now - lastSettingsBounceAt > 1800L) {
                    lastSettingsBounceAt = now
                    BlockerLog.d(TAG) { "Settings tamper guard bounced pkg=$pkg" }
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    if (Settings.canDrawOverlays(this)) {
                        val intent = Intent(this, BlockActivity::class.java).apply {
                            putExtra(BlockActivity.EXTRA_HOST, getString(R.string.settings_guard_reason))
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                            )
                        }
                        try {
                            startActivity(intent)
                        } catch (_: Exception) {
                        }
                    }
                }
                return
            }
        }

        AppBlockerEngine.onAccessibilityPackage(this, pkg)

        if (!SetupPrefs.isScreenShieldEnabled(this) || root == null) {
            removeOverlay()
            return
        }

        val personalKeywords = SetupPrefs.getPersonalKeywords(this)
        val extraProtected = AppRules.systemProtectedPackages(this)
        val blockWebProxies = SetupPrefs.isBlockWebProxiesEnabled(this)
        val match = scanWindowForMatch(root, pkg, personalKeywords, extraProtected, blockWebProxies)
        if (match == null) {
            removeOverlay()
            return
        }

        val now = System.currentTimeMillis()
        BlockerLog.d(TAG) { "Screen Shield action=${match.decision.action} pkg=$pkg reason=${match.decision.reason}" }
        when (match.decision.action) {
            GuardActionType.COVER_SETTINGS_TOGGLE -> {
                if (now - lastSettingsBounceAt > 1500L) {
                    lastSettingsBounceAt = now
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }
                showCoverOverlay(match.bounds, match.decision.reason, fullScreen = true)
            }
            GuardActionType.COVER_NODE -> {
                showCoverOverlay(match.bounds, match.decision.reason, fullScreen = false)
            }
            GuardActionType.REDIRECT_BLOCK -> {
                removeOverlay()
                if (now - lastSettingsBounceAt > 2000L) {
                    lastSettingsBounceAt = now
                    val intent = Intent(this, BlockActivity::class.java).apply {
                        putExtra(BlockActivity.EXTRA_HOST, match.decision.reason)
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        )
                    }
                    try {
                        startActivity(intent)
                    } catch (_: Exception) {
                        showCoverOverlay(match.bounds, match.decision.reason, fullScreen = true)
                    }
                }
            }
            GuardActionType.NONE -> removeOverlay()
        }
    }

    private data class NodeMatch(
        val decision: GuardDecision,
        val bounds: Rect
    )

    private fun collectWindowTexts(root: AccessibilityNodeInfo): List<String> {
        val result = ArrayList<String>(48)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 180) {
            val node = queue.removeFirst()
            visited++
            node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add(it) }
            node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add(it) }
            val count = node.childCount
            for (i in 0 until count) {
                val child = node.getChild(i) ?: continue
                queue.addLast(child)
            }
            if (node !== root && Build.VERSION.SDK_INT < 33) {
                try {
                    @Suppress("DEPRECATION")
                    node.recycle()
                } catch (_: Exception) {
                }
            }
        }
        while (queue.isNotEmpty()) {
            val leftover = queue.removeFirst()
            if (leftover !== root && Build.VERSION.SDK_INT < 33) {
                try {
                    @Suppress("DEPRECATION")
                    leftover.recycle()
                } catch (_: Exception) {
                }
            }
        }
        return result
    }

    private fun scanWindowForMatch(
        root: AccessibilityNodeInfo,
        pkg: String,
        personalKeywords: Set<String>,
        extraProtectedPackages: Set<String>,
        blockWebProxies: Boolean
    ): NodeMatch? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        var bestMatch: NodeMatch? = null

        while (queue.isNotEmpty() && visited < 250) {
            val node = queue.removeFirst()
            visited++

            val isPwd = node.isPassword || ContentGuardPolicy.isPasswordInputType(node.inputType)
            if (!isPwd && bestMatch == null) {
                val text = buildString {
                    node.text?.let { append(it).append(' ') }
                    node.contentDescription?.let { append(it) }
                }.trim()
                if (text.isNotEmpty()) {
                    val decision = ContentGuardPolicy.evaluateNode(
                        packageName = pkg,
                        rawText = text,
                        isPassword = false,
                        inputType = node.inputType,
                        personalKeywords = personalKeywords,
                        extraProtectedPackages = extraProtectedPackages,
                        blockWebProxies = blockWebProxies
                    )
                    if (decision.action != GuardActionType.NONE) {
                        val rect = findContainerBounds(node)
                        bestMatch = NodeMatch(decision, rect)
                    }
                }
            }

            if (bestMatch == null) {
                val count = node.childCount
                for (i in 0 until count) {
                    val child = node.getChild(i) ?: continue
                    queue.addLast(child)
                }
            }

            if (node !== root && Build.VERSION.SDK_INT < 33) {
                try {
                    @Suppress("DEPRECATION")
                    node.recycle()
                } catch (_: Exception) {
                }
            }
        }

        while (queue.isNotEmpty()) {
            val leftover = queue.removeFirst()
            if (leftover !== root && Build.VERSION.SDK_INT < 33) {
                try {
                    @Suppress("DEPRECATION")
                    leftover.recycle()
                } catch (_: Exception) {
                }
            }
        }

        return bestMatch
    }

    private fun findContainerBounds(node: AccessibilityNodeInfo): Rect {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        val dm = resources.displayMetrics
        val minCoverHeight = UiStyle.dp(this, 140f)
        val maxCoverHeight = (dm.heightPixels * 0.78f).toInt()

        var current: AccessibilityNodeInfo? = node
        var climbed = 0
        while (current != null && climbed < 3 && rect.height() < minCoverHeight) {
            val parent = try {
                current.parent
            } catch (_: Exception) {
                null
            }
            if (current !== node && Build.VERSION.SDK_INT < 33) {
                try {
                    @Suppress("DEPRECATION")
                    current.recycle()
                } catch (_: Exception) {
                }
            }
            if (parent == null) break
            val pRect = Rect()
            parent.getBoundsInScreen(pRect)
            if (pRect.height() in minCoverHeight..maxCoverHeight && pRect.width() > 0) {
                rect.set(pRect)
                if (Build.VERSION.SDK_INT < 33) {
                    try {
                        @Suppress("DEPRECATION")
                        parent.recycle()
                    } catch (_: Exception) {
                    }
                }
                break
            }
            current = parent
            climbed++
        }
        return rect
    }

    private fun showCoverOverlay(bounds: Rect, reason: String, fullScreen: Boolean) {
        mainHandler.post {
            val windowManager = wm ?: getSystemService(WindowManager::class.java)?.also { wm = it } ?: return@post
            val validCard = !fullScreen && bounds.width() > 40 && bounds.height() > 40
            if (overlayView != null && lastOverlayReason == reason && lastOverlayRect == bounds) {
                return@post
            }
            removeOverlayImmediate()

            val p = UiStyle.palette(this)
            val dp12 = UiStyle.dp(this, 12f)
            val dp16 = UiStyle.dp(this, 16f)

            val badge = UiStyle.statusBadge(this, reason, p.tertiaryContainer, p.onTertiaryContainer)
            val title = TextView(this).apply {
                text = getString(R.string.shield_covered_title)
                textSize = 18f
                setTextColor(p.onSurface)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(0, dp12, 0, dp12 / 2)
            }
            val sub = TextView(this).apply {
                text = if (fullScreen) {
                    getString(R.string.shield_locked_sub)
                } else {
                    getString(R.string.shield_scroll_sub)
                }
                textSize = 13f
                setTextColor(p.onSurfaceVariant)
                setLineSpacing(0f, 1.3f)
                setPadding(0, 0, 0, dp12)
            }
            val openBtn = UiStyle.chipButton(this, getString(R.string.block_open_app), p.primary, p.onPrimary).apply {
                setOnClickListener {
                    removeOverlayImmediate()
                    startActivity(
                        Intent(this@BlockerAccessibilityService, BlockActivity::class.java)
                            .putExtra(BlockActivity.EXTRA_HOST, reason)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    )
                }
            }
            val dismissBtn = UiStyle.chipButton(
                this,
                getString(if (fullScreen) R.string.shield_go_back else R.string.shield_dismiss),
                p.surfaceContainerHigh,
                p.onSurfaceVariant,
                p.outline
            ).apply {
                setOnClickListener {
                    removeOverlayImmediate()
                    if (fullScreen) performGlobalAction(GLOBAL_ACTION_BACK)
                }
            }
            val btnRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(openBtn)
                addView(
                    dismissBtn,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = dp12 }
                )
            }

            val card = UiStyle.card(this, p.surfaceContainer, radiusDp = 24f, paddingDp = 18f, strokeColor = p.outline).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(badge, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
                addView(title)
                addView(sub)
                addView(btnRow)
            }

            @SuppressLint("RtlHardcoded")
            val topLeftGravity = Gravity.TOP or Gravity.LEFT
            val lp = WindowManager.LayoutParams().apply {
                type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                format = PixelFormat.TRANSLUCENT
                flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                if (validCard) {
                    gravity = topLeftGravity
                    x = bounds.left.coerceAtLeast(0)
                    y = bounds.top.coerceAtLeast(0)
                    width = bounds.width().coerceAtLeast(UiStyle.dp(this@BlockerAccessibilityService, 220f))
                    height = bounds.height().coerceAtLeast(UiStyle.dp(this@BlockerAccessibilityService, 170f))
                } else {
                    gravity = Gravity.CENTER
                    val dm = resources.displayMetrics
                    width = (dm.widthPixels - 2 * dp16).coerceAtLeast(UiStyle.dp(this@BlockerAccessibilityService, 260f))
                    height = WindowManager.LayoutParams.WRAP_CONTENT
                }
            }

            val container = LinearLayout(this).apply {
                setBackgroundColor(0x00000000)
                gravity = Gravity.CENTER
                addView(
                    card,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        if (validCard) LinearLayout.LayoutParams.MATCH_PARENT else LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }

            try {
                windowManager.addView(container, lp)
                overlayView = container
                lastOverlayRect = Rect(bounds)
                lastOverlayReason = reason
            } catch (_: Exception) {
                overlayView = null
            }
        }
    }

    private fun removeOverlay() {
        mainHandler.post { removeOverlayImmediate() }
    }

    private fun removeOverlayImmediate() {
        val current = overlayView ?: return
        overlayView = null
        lastOverlayRect = null
        lastOverlayReason = ""
        try {
            wm?.removeView(current)
        } catch (_: Exception) {
        }
    }

    override fun onInterrupt() {
        removeOverlay()
    }

    override fun onDestroy() {
        removeOverlayImmediate()
        super.onDestroy()
    }
}
