package com.example.blocker

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

data class M3Palette(
    val surface: Int,
    val surfaceContainer: Int,
    val surfaceContainerHigh: Int,
    val onSurface: Int,
    val onSurfaceVariant: Int,
    val outline: Int,
    val primary: Int,
    val onPrimary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val tertiaryContainer: Int,
    val onTertiaryContainer: Int,
    val error: Int = Color.parseColor("#FFB4AB"),
    val errorContainer: Int,
    val onErrorContainer: Int
)

object UiStyle {
    fun palette(context: Context): M3Palette {
        if (Build.VERSION.SDK_INT >= 31) {
            val baseSurface = Color.parseColor("#111318")
            val primary = context.getColor(android.R.color.system_accent1_200)
            val surface = blend(baseSurface, primary, 0.03f)
            val container = blend(surface, Color.WHITE, 0.06f)
            val containerHigh = blend(surface, Color.WHITE, 0.12f)
            return M3Palette(
                surface = surface,
                surfaceContainer = container,
                surfaceContainerHigh = containerHigh,
                onSurface = context.getColor(android.R.color.system_neutral1_50),
                onSurfaceVariant = context.getColor(android.R.color.system_neutral2_200),
                outline = blend(surface, Color.WHITE, 0.22f),
                primary = primary,
                onPrimary = context.getColor(android.R.color.system_accent1_900),
                primaryContainer = context.getColor(android.R.color.system_accent1_700),
                onPrimaryContainer = context.getColor(android.R.color.system_accent1_100),
                secondaryContainer = context.getColor(android.R.color.system_accent2_700),
                onSecondaryContainer = context.getColor(android.R.color.system_accent2_100),
                tertiaryContainer = context.getColor(android.R.color.system_accent3_700),
                onTertiaryContainer = context.getColor(android.R.color.system_accent3_100),
                error = Color.parseColor("#FFB4AB"),
                errorContainer = Color.parseColor("#6B1D1B"),
                onErrorContainer = Color.parseColor("#FFDAD6")
            )
        }
        return M3Palette(
            surface = Color.parseColor("#111318"),
            surfaceContainer = Color.parseColor("#1D2026"),
            surfaceContainerHigh = Color.parseColor("#282B32"),
            onSurface = Color.parseColor("#E3E2E6"),
            onSurfaceVariant = Color.parseColor("#C4C6D0"),
            outline = Color.parseColor("#44474F"),
            primary = Color.parseColor("#A8C7FA"),
            onPrimary = Color.parseColor("#062E6F"),
            primaryContainer = Color.parseColor("#284777"),
            onPrimaryContainer = Color.parseColor("#D6E3FF"),
            secondaryContainer = Color.parseColor("#3B4758"),
            onSecondaryContainer = Color.parseColor("#DAE2F9"),
            tertiaryContainer = Color.parseColor("#573E5C"),
            onTertiaryContainer = Color.parseColor("#FAD8FD"),
            error = Color.parseColor("#FFB4AB"),
            errorContainer = Color.parseColor("#6B1D1B"),
            onErrorContainer = Color.parseColor("#FFDAD6")
        )
    }

    fun dp(context: Context, value: Float): Int =
        (value * context.resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    fun applyWindowChrome(activity: Activity, p: M3Palette) {
        activity.window.statusBarColor = p.surface
        activity.window.navigationBarColor = p.surface
        activity.window.decorView.setBackgroundColor(p.surface)
    }

    fun applyEdgeToEdgeInsets(
        target: View,
        leftDp: Float = 20f,
        topDp: Float = 20f,
        rightDp: Float = 20f,
        bottomDp: Float = 28f
    ) {
        val baseLeft = dp(target.context, leftDp)
        val baseTop = dp(target.context, topDp)
        val baseRight = dp(target.context, rightDp)
        val baseBottom = dp(target.context, bottomDp)
        target.setPaddingRelative(baseLeft, baseTop, baseRight, baseBottom)
        target.setOnApplyWindowInsetsListener { view, insets ->
            val (leftInset, topInset, rightInset, bottomInset) = if (Build.VERSION.SDK_INT >= 30) {
                val sys = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                intArrayOf(sys.left, sys.top, sys.right, sys.bottom)
            } else {
                @Suppress("DEPRECATION")
                intArrayOf(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom
                )
            }
            view.setPadding(
                baseLeft + leftInset,
                baseTop + topInset,
                baseRight + rightInset,
                baseBottom + bottomInset
            )
            insets
        }
        target.requestApplyInsets()
    }

    fun applyHeaderInsets(
        target: View,
        leftDp: Float = 20f,
        topDp: Float = 16f,
        rightDp: Float = 20f,
        bottomDp: Float = 10f
    ) {
        val baseLeft = dp(target.context, leftDp)
        val baseTop = dp(target.context, topDp)
        val baseRight = dp(target.context, rightDp)
        val baseBottom = dp(target.context, bottomDp)
        target.setPadding(baseLeft, baseTop, baseRight, baseBottom)
        target.setOnApplyWindowInsetsListener { view, insets ->
            val (leftInset, topInset, rightInset) = if (Build.VERSION.SDK_INT >= 30) {
                val sys = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                intArrayOf(sys.left, sys.top, sys.right)
            } else {
                @Suppress("DEPRECATION")
                intArrayOf(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight
                )
            }
            view.setPadding(
                baseLeft + leftInset,
                baseTop + topInset,
                baseRight + rightInset,
                baseBottom
            )
            insets
        }
        target.requestApplyInsets()
    }

    fun applyBottomNavInsets(
        target: View,
        leftDp: Float = 12f,
        topDp: Float = 8f,
        rightDp: Float = 12f,
        bottomDp: Float = 10f
    ) {
        val baseLeft = dp(target.context, leftDp)
        val baseTop = dp(target.context, topDp)
        val baseRight = dp(target.context, rightDp)
        val baseBottom = dp(target.context, bottomDp)
        target.setPadding(baseLeft, baseTop, baseRight, baseBottom)
        target.setOnApplyWindowInsetsListener { view, insets ->
            val (leftInset, rightInset, bottomInset) = if (Build.VERSION.SDK_INT >= 30) {
                val sys = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                intArrayOf(sys.left, sys.right, sys.bottom)
            } else {
                @Suppress("DEPRECATION")
                intArrayOf(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom
                )
            }
            view.setPadding(
                baseLeft + leftInset,
                baseTop,
                baseRight + rightInset,
                baseBottom + bottomInset
            )
            insets
        }
        target.requestApplyInsets()
    }

    fun roundedBg(
        fillColor: Int,
        radiusDp: Float,
        context: Context,
        strokeColor: Int? = null,
        strokeWidthDp: Float = 1f
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusDp * context.resources.displayMetrics.density
        setColor(fillColor)
        if (strokeColor != null) {
            setStroke(dp(context, strokeWidthDp), strokeColor)
        }
    }

    fun rippleBg(
        fillColor: Int,
        rippleColor: Int,
        radiusDp: Float,
        context: Context,
        strokeColor: Int? = null
    ): RippleDrawable {
        val content = roundedBg(fillColor, radiusDp, context, strokeColor)
        val mask = roundedBg(Color.WHITE, radiusDp, context)
        return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
    }

    fun card(
        context: Context,
        fillColor: Int,
        radiusDp: Float = 24f,
        paddingDp: Float = 20f,
        strokeColor: Int? = null
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = roundedBg(fillColor, radiusDp, context, strokeColor)
        val pad = dp(context, paddingDp)
        setPadding(pad, pad, pad, pad)
    }

    fun button(
        context: Context,
        label: String,
        fillColor: Int,
        textColor: Int,
        radiusDp: Float = 26f,
        strokeColor: Int? = null,
        heightDp: Float = 50f
    ): Button = Button(context).apply {
        text = label
        setAllCaps(false)
        setTextColor(textColor)
        textSize = 15f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        stateListAnimator = null
        elevation = 0f
        minHeight = dp(context, heightDp)
        minimumHeight = dp(context, heightDp)
        val hPad = dp(context, 20f)
        val vPad = dp(context, 10f)
        setPadding(hPad, vPad, hPad, vPad)
        val ripple = blend(textColor, Color.WHITE, 0.25f) and 0x33FFFFFF
        background = rippleBg(fillColor, ripple, radiusDp, context, strokeColor)
    }

    fun chipButton(
        context: Context,
        label: String,
        fillColor: Int,
        textColor: Int,
        strokeColor: Int? = null
    ): Button = button(
        context = context,
        label = label,
        fillColor = fillColor,
        textColor = textColor,
        radiusDp = 18f,
        strokeColor = strokeColor,
        heightDp = 40f
    ).apply {
        textSize = 13f
        val hPad = dp(context, 14f)
        val vPad = dp(context, 6f)
        setPadding(hPad, vPad, hPad, vPad)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

    fun iconView(
        context: Context,
        resId: Int,
        tintColor: Int,
        sizeDp: Float = 20f
    ): ImageView = ImageView(context).apply {
        setImageResource(resId)
        imageTintList = ColorStateList.valueOf(tintColor)
        val sz = dp(context, sizeDp)
        layoutParams = LinearLayout.LayoutParams(sz, sz)
        scaleType = ImageView.ScaleType.FIT_CENTER
    }

    fun iconButton(
        context: Context,
        resId: Int,
        fillColor: Int,
        iconTint: Int,
        contentDesc: String,
        sizeDp: Float = 42f,
        strokeColor: Int? = null
    ): ImageButton = ImageButton(context).apply {
        setImageResource(resId)
        imageTintList = ColorStateList.valueOf(iconTint)
        contentDescription = contentDesc
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        val sz = dp(context, sizeDp)
        val pad = dp(context, 10f)
        setPadding(pad, pad, pad, pad)
        layoutParams = LinearLayout.LayoutParams(sz, sz)
        val ripple = blend(iconTint, Color.WHITE, 0.25f) and 0x33FFFFFF
        background = rippleBg(fillColor, ripple, sizeDp / 2f, context, strokeColor)
    }

    fun textField(context: Context, hintText: String, p: M3Palette): EditText = EditText(context).apply {
        hint = hintText
        setHintTextColor(p.onSurfaceVariant and 0x99FFFFFF.toInt())
        setTextColor(p.onSurface)
        textSize = 15f
        minHeight = dp(context, 52f)
        val hPad = dp(context, 16f)
        val vPad = dp(context, 12f)
        setPadding(hPad, vPad, hPad, vPad)
        background = roundedBg(p.surfaceContainerHigh, 16f, context, p.outline)
    }

    fun statusBadge(context: Context, label: String, fillColor: Int, textColor: Int): TextView =
        TextView(context).apply {
            text = label
            setTextColor(textColor)
            textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            val hPad = dp(context, 12f)
            val vPad = dp(context, 6f)
            setPadding(hPad, vPad, hPad, vPad)
            background = roundedBg(fillColor, 16f, context)
        }

    fun renderPassage(
        p: M3Palette,
        primaryView: TextView,
        translationView: TextView,
        sourceView: TextView,
        item: Passage
    ) {
        primaryView.text = item.text
        primaryView.textSize = if (item.language == "ar") 22f else 20f
        primaryView.textDirection = if (SetupPrefs.isRtlLanguage(item.language)) {
            View.TEXT_DIRECTION_RTL
        } else {
            View.TEXT_DIRECTION_LTR
        }
        primaryView.textAlignment = View.TEXT_ALIGNMENT_VIEW_START

        if (item.translation.isNotEmpty()) {
            translationView.visibility = View.VISIBLE
            translationView.text = item.translation
            translationView.textSize = 14f
            translationView.setTextColor(blend(p.onSurfaceVariant, p.surface, 0.35f))
            translationView.textDirection = if (SetupPrefs.isRtlLanguage(item.translationLanguage)) {
                View.TEXT_DIRECTION_RTL
            } else {
                View.TEXT_DIRECTION_LTR
            }
            translationView.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        } else {
            translationView.visibility = View.GONE
        }

        sourceView.text = "${item.source} · ${SetupPrefs.labelForTopic(item.topic)}"
        sourceView.textDirection = View.TEXT_DIRECTION_ANY_RTL
        sourceView.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
    }

    fun blend(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
