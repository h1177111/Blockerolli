package com.example.blocker

import android.content.Context
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView

class SimpleGameView(context: Context) : LinearLayout(context) {
    private val p = UiStyle.palette(context)
    private val words = listOf("Oak", "River", "Dawn", "Cedar", "Stone", "Wind", "Rain", "Star")
    private val status = TextView(context).apply {
        textSize = 14f
        setTextColor(p.onSurfaceVariant)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(0, 0, 0, UiStyle.dp(context, 12f))
    }
    private val grid = GridLayout(context).apply {
        columnCount = 4
        rowCount = 4
    }
    private val resetButton = UiStyle.button(
        context = context,
        label = "New game",
        fillColor = p.secondaryContainer,
        textColor = p.onSecondaryContainer,
        radiusDp = 22f,
        heightDp = 44f
    ).apply {
        setOnClickListener { newGame() }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var cards = listOf<String>()
    private var revealed = BooleanArray(16)
    private var matched = BooleanArray(16)
    private var buttons = mutableListOf<Button>()
    private var firstIndex = -1
    private var locked = false
    private var moves = 0

    init {
        orientation = VERTICAL
        background = UiStyle.roundedBg(p.surfaceContainer, 24f, context, p.outline)
        val pad = UiStyle.dp(context, 16f)
        setPadding(pad, pad, pad, pad)
        addView(status)
        addView(grid)
        addView(resetButton, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = UiStyle.dp(context, 14f)
        })
        newGame()
    }

    fun newGame() {
        handler.removeCallbacksAndMessages(null)
        cards = (words + words).shuffled()
        revealed = BooleanArray(16)
        matched = BooleanArray(16)
        firstIndex = -1
        locked = false
        moves = 0
        grid.removeAllViews()
        buttons.clear()

        val tileHeight = UiStyle.dp(context, 54f)
        val margin = UiStyle.dp(context, 4f)
        for (i in 0 until 16) {
            val btn = Button(context).apply {
                textSize = 13f
                setAllCaps(false)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                stateListAnimator = null
                elevation = 0f
                setPadding(0, 0, 0, 0)
                setOnClickListener { tap(i) }
            }
            val params = GridLayout.LayoutParams(
                GridLayout.spec(i / 4, 1f),
                GridLayout.spec(i % 4, 1f)
            ).apply {
                width = 0
                height = tileHeight
                setMargins(margin, margin, margin, margin)
            }
            grid.addView(btn, params)
            buttons.add(btn)
        }
        render()
    }

    private fun tap(index: Int) {
        if (locked || revealed[index] || matched[index]) return
        revealed[index] = true
        if (firstIndex == -1) {
            firstIndex = index
            render()
            return
        }

        moves++
        val prev = firstIndex
        firstIndex = -1
        if (cards[prev] == cards[index]) {
            matched[prev] = true
            matched[index] = true
            render()
        } else {
            locked = true
            render()
            handler.postDelayed({
                revealed[prev] = false
                revealed[index] = false
                locked = false
                render()
            }, 650L)
        }
    }

    private fun render() {
        val pairsFound = matched.count { it } / 2
        status.text = if (pairsFound == 8) {
            "Solved in $moves moves"
        } else {
            "Memory match · $pairsFound / 8 pairs · $moves moves"
        }
        for (i in 0 until 16) {
            val isMatched = matched[i]
            val isOpen = revealed[i] || isMatched
            val btn = buttons[i]
            btn.text = if (isOpen) cards[i] else "?"
            btn.isEnabled = !isMatched
            val fill = when {
                isMatched -> p.primaryContainer
                isOpen -> p.primary
                else -> p.surfaceContainerHigh
            }
            val fg = when {
                isMatched -> p.onPrimaryContainer
                isOpen -> p.onPrimary
                else -> p.onSurfaceVariant
            }
            btn.setTextColor(fg)
            btn.background = UiStyle.rippleBg(fill, (fg and 0x33FFFFFF), 16f, context)
        }
    }
}
