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
    private val handler = Handler(Looper.getMainLooper())

    private var activeGame = 0 // 0 = Memory Match, 1 = Tic-Tac-Toe
    private val tabMemory: Button
    private val tabTic: Button
    private val status = TextView(context).apply {
        textSize = 14f
        setTextColor(p.onSurfaceVariant)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(0, UiStyle.dp(context, 12f), 0, UiStyle.dp(context, 12f))
    }
    private val grid = GridLayout(context)
    private val resetButton = UiStyle.button(
        context = context,
        label = context.getString(R.string.game_new),
        fillColor = p.secondaryContainer,
        textColor = p.onSecondaryContainer,
        radiusDp = 22f,
        heightDp = 44f
    ).apply {
        setOnClickListener { startActiveGame() }
    }

    // Memory Match state
    private val words = listOf("Oak", "River", "Dawn", "Cedar", "Stone", "Wind", "Rain", "Star")
    private var cards = listOf<String>()
    private var revealed = BooleanArray(16)
    private var matched = BooleanArray(16)
    private var memoryButtons = mutableListOf<Button>()
    private var firstIndex = -1
    private var locked = false
    private var moves = 0

    // Tic-Tac-Toe state
    private var board = IntArray(9) // 0 = empty, 1 = X (player), 2 = O (CPU)
    private var ticButtons = mutableListOf<Button>()
    private var ticOver = false
    private var ticStatusText = context.getString(R.string.game_tic_turn)

    init {
        orientation = VERTICAL
        background = UiStyle.roundedBg(p.surfaceContainer, 24f, context, p.outline)
        val pad = UiStyle.dp(context, 16f)
        setPadding(pad, pad, pad, pad)

        tabMemory = UiStyle.chipButton(context, context.getString(R.string.game_memory), p.primaryContainer, p.onPrimaryContainer).apply {
            setOnClickListener { switchGame(0) }
        }
        tabTic = UiStyle.chipButton(context, context.getString(R.string.game_tic), p.surfaceContainerHigh, p.onSurfaceVariant, p.outline).apply {
            setOnClickListener { switchGame(1) }
        }
        val tabs = LinearLayout(context).apply {
            orientation = HORIZONTAL
            addView(tabMemory, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = UiStyle.dp(context, 6f)
            })
            addView(tabTic, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = UiStyle.dp(context, 6f)
            })
        }

        addView(tabs)
        addView(status)
        addView(grid)
        addView(resetButton, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = UiStyle.dp(context, 14f)
        })
        switchGame(0)
    }

    private fun switchGame(mode: Int) {
        activeGame = mode
        if (mode == 0) {
            tabMemory.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 18f, context)
            tabMemory.setTextColor(p.onPrimaryContainer)
            tabTic.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurfaceVariant and 0x33FFFFFF), 18f, context, p.outline)
            tabTic.setTextColor(p.onSurfaceVariant)
        } else {
            tabTic.background = UiStyle.rippleBg(p.primaryContainer, (p.onPrimaryContainer and 0x33FFFFFF), 18f, context)
            tabTic.setTextColor(p.onPrimaryContainer)
            tabMemory.background = UiStyle.rippleBg(p.surfaceContainerHigh, (p.onSurfaceVariant and 0x33FFFFFF), 18f, context, p.outline)
            tabMemory.setTextColor(p.onSurfaceVariant)
        }
        startActiveGame()
    }

    fun newGame() {
        startActiveGame()
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }

    private fun startActiveGame() {
        handler.removeCallbacksAndMessages(null)
        if (activeGame == 0) startMemoryGame() else startTicTacToe()
    }

    // --- Memory Match ---
    private fun startMemoryGame() {
        cards = (words + words).shuffled()
        revealed = BooleanArray(16)
        matched = BooleanArray(16)
        firstIndex = -1
        locked = false
        moves = 0
        grid.removeAllViews()
        grid.columnCount = 4
        grid.rowCount = 4
        memoryButtons.clear()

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
                setOnClickListener { tapMemory(i) }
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
            memoryButtons.add(btn)
        }
        renderMemory()
    }

    private fun tapMemory(index: Int) {
        if (locked || revealed[index] || matched[index]) return
        revealed[index] = true
        if (firstIndex == -1) {
            firstIndex = index
            renderMemory()
            return
        }

        moves++
        val prev = firstIndex
        firstIndex = -1
        if (cards[prev] == cards[index]) {
            matched[prev] = true
            matched[index] = true
            renderMemory()
        } else {
            locked = true
            renderMemory()
            handler.postDelayed({
                revealed[prev] = false
                revealed[index] = false
                locked = false
                renderMemory()
            }, 650L)
        }
    }

    private fun renderMemory() {
        val pairsFound = matched.count { it } / 2
        status.text = if (pairsFound == 8) {
            context.getString(R.string.game_memory_solved, moves)
        } else {
            context.getString(R.string.game_memory_status, pairsFound, moves)
        }
        for (i in 0 until 16) {
            val isMatched = matched[i]
            val isOpen = revealed[i] || isMatched
            val btn = memoryButtons[i]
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

    // --- Tic-Tac-Toe ---
    private fun startTicTacToe() {
        board = IntArray(9)
        ticOver = false
        ticStatusText = context.getString(R.string.game_tic_turn)
        grid.removeAllViews()
        grid.columnCount = 3
        grid.rowCount = 3
        ticButtons.clear()

        val tileHeight = UiStyle.dp(context, 70f)
        val margin = UiStyle.dp(context, 5f)
        for (i in 0 until 9) {
            val btn = Button(context).apply {
                textSize = 22f
                setAllCaps(false)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                stateListAnimator = null
                elevation = 0f
                setPadding(0, 0, 0, 0)
                setOnClickListener { tapTic(i) }
            }
            val params = GridLayout.LayoutParams(
                GridLayout.spec(i / 3, 1f),
                GridLayout.spec(i % 3, 1f)
            ).apply {
                width = 0
                height = tileHeight
                setMargins(margin, margin, margin, margin)
            }
            grid.addView(btn, params)
            ticButtons.add(btn)
        }
        renderTic()
    }

    private fun tapTic(index: Int) {
        if (ticOver || board[index] != 0) return
        board[index] = 1
        val winner = checkWinner()
        if (winner == 1) {
            ticOver = true
            ticStatusText = context.getString(R.string.game_tic_won)
            renderTic()
            return
        }
        if (board.none { it == 0 }) {
            ticOver = true
            ticStatusText = context.getString(R.string.game_tic_draw)
            renderTic()
            return
        }

        // Simple CPU move: win if possible, block X if needed, else center/random
        val move = findBestMove()
        if (move >= 0) board[move] = 2
        when {
            checkWinner() == 2 -> {
                ticOver = true
                ticStatusText = context.getString(R.string.game_tic_cpu_won)
            }
            board.none { it == 0 } -> {
                ticOver = true
                ticStatusText = context.getString(R.string.game_tic_draw)
            }
            else -> ticStatusText = context.getString(R.string.game_tic_turn)
        }
        renderTic()
    }

    private fun findBestMove(): Int {
        for (target in listOf(2, 1)) {
            for (i in 0 until 9) {
                if (board[i] == 0) {
                    board[i] = target
                    val wins = checkWinner() == target
                    board[i] = 0
                    if (wins) return i
                }
            }
        }
        if (board[4] == 0) return 4
        return (0 until 9).filter { board[it] == 0 }.randomOrNull() ?: -1
    }

    private fun checkWinner(): Int {
        val lines = arrayOf(
            intArrayOf(0, 1, 2), intArrayOf(3, 4, 5), intArrayOf(6, 7, 8),
            intArrayOf(0, 3, 6), intArrayOf(1, 4, 7), intArrayOf(2, 5, 8),
            intArrayOf(0, 4, 8), intArrayOf(2, 4, 6)
        )
        for (line in lines) {
            val a = board[line[0]]
            if (a != 0 && a == board[line[1]] && a == board[line[2]]) return a
        }
        return 0
    }

    private fun renderTic() {
        status.text = ticStatusText
        for (i in 0 until 9) {
            val v = board[i]
            val btn = ticButtons[i]
            btn.text = when (v) {
                1 -> "X"
                2 -> "O"
                else -> ""
            }
            btn.isEnabled = !ticOver && v == 0
            val fill = when (v) {
                1 -> p.primaryContainer
                2 -> p.tertiaryContainer
                else -> p.surfaceContainerHigh
            }
            val fg = when (v) {
                1 -> p.onPrimaryContainer
                2 -> p.onTertiaryContainer
                else -> p.onSurfaceVariant
            }
            btn.setTextColor(fg)
            btn.background = UiStyle.rippleBg(fill, (fg and 0x33FFFFFF), 16f, context)
        }
    }
}
