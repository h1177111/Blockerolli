package com.example.blocker

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView

class SimpleGameView(context: Context) : LinearLayout(context) {
    private val words = listOf("Oak", "River", "Dawn", "Cedar", "Stone", "Wind", "Rain", "Star")
    private val status = TextView(context).apply {
        textSize = 15f
        setPadding(0, 0, 0, 20)
    }
    private val grid = GridLayout(context).apply {
        columnCount = 4
        rowCount = 4
    }
    private val resetButton = Button(context).apply {
        text = "New game"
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
        setPadding(0, 24, 0, 24)
        addView(status)
        addView(grid)
        addView(resetButton)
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

        for (i in 0 until 16) {
            val btn = Button(context).apply {
                textSize = 12f
                setAllCaps(false)
                setOnClickListener { tap(i) }
            }
            val params = GridLayout.LayoutParams(
                GridLayout.spec(i / 4, 1f),
                GridLayout.spec(i % 4, 1f)
            ).apply {
                width = 0
                height = 140
                setMargins(6, 6, 6, 6)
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
            "Solved in $moves moves."
        } else {
            "Memory match · $pairsFound / 8 pairs · $moves moves"
        }
        for (i in 0 until 16) {
            val open = revealed[i] || matched[i]
            buttons[i].text = if (open) cards[i] else "?"
            buttons[i].isEnabled = !matched[i]
        }
    }
}
