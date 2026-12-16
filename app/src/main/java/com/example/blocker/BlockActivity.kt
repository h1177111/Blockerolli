package com.example.blocker

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class BlockActivity : Activity() {
    companion object {
        const val EXTRA_HOST = "blocked_host"
        const val EXTRA_PACKAGE = "blocked_package"
        const val EXTRA_DELAY_MODE = "delay_mode"
    }

    private lateinit var heading: TextView
    private lateinit var passage: TextView
    private lateinit var delayButton: Button
    private lateinit var gameToggle: Button
    private lateinit var gameView: SimpleGameView

    private val handler = Handler(Looper.getMainLooper())
    private var delayedPackage: String = ""
    private var secondsLeft: Int = 0

    private val delayTick = object : Runnable {
        override fun run() {
            if (secondsLeft > 0) {
                delayButton.text = "Wait ${secondsLeft}s to continue"
                delayButton.isEnabled = false
                secondsLeft--
                handler.postDelayed(this, 1000L)
            } else {
                delayButton.text = "Continue for 10 minutes"
                delayButton.isEnabled = true
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        heading = TextView(this).apply {
            textSize = 14f
            setPadding(0, 0, 0, 32)
        }
        passage = TextView(this).apply {
            textSize = 22f
            setPadding(0, 0, 0, 48)
        }
        delayButton = Button(this).apply {
            visibility = View.GONE
            setOnClickListener { continueToDelayedApp() }
        }
        val another = Button(this).apply {
            text = "Another passage"
            setOnClickListener { passage.text = Passages.random(this@BlockActivity).format() }
        }
        gameView = SimpleGameView(this).apply {
            visibility = View.GONE
        }
        gameToggle = Button(this).apply {
            text = "Play a quick game"
            setOnClickListener {
                val show = gameView.visibility != View.VISIBLE
                gameView.visibility = if (show) View.VISIBLE else View.GONE
                text = if (show) "Hide game" else "Play a quick game"
            }
        }
        val openApp = Button(this).apply {
            text = "Open Blocker"
            setOnClickListener {
                startActivity(Intent(this@BlockActivity, MainActivity::class.java))
                finish()
            }
        }
        val close = Button(this).apply {
            text = "Go home"
            setOnClickListener {
                startActivity(
                    Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                finish()
            }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 140, 56, 56)
            addView(heading)
            addView(passage)
            addView(delayButton)
            addView(another)
            addView(gameToggle)
            addView(gameView)
            addView(openApp)
            addView(close)
        }
        setContentView(ScrollView(this).apply { addView(root) })
        bind(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        bind(intent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(delayTick)
        super.onDestroy()
    }

    private fun bind(intent: Intent?) {
        handler.removeCallbacks(delayTick)
        val host = intent?.getStringExtra(EXTRA_HOST).orEmpty().trim()
        val pkg = intent?.getStringExtra(EXTRA_PACKAGE).orEmpty().trim()
        val isDelay = intent?.getBooleanExtra(EXTRA_DELAY_MODE, false) == true

        heading.text = when {
            isDelay && pkg.isNotEmpty() -> "Pause before opening ${AppRules.labelForPackage(this, pkg)}"
            pkg.isNotEmpty() -> "Blocked: ${AppRules.labelForPackage(this, pkg)}"
            host.isNotEmpty() -> "Blocked: $host"
            else -> "Take a moment"
        }
        passage.text = Passages.random(this).format()

        if (isDelay && pkg.isNotEmpty()) {
            delayedPackage = pkg
            secondsLeft = AppRules.DELAY_SECONDS
            delayButton.visibility = View.VISIBLE
            handler.post(delayTick)
        } else {
            delayedPackage = ""
            delayButton.visibility = View.GONE
        }
    }

    private fun continueToDelayedApp() {
        if (delayedPackage.isEmpty()) return
        AppRules.grantTempAllow(this, delayedPackage)
        if (BlockVpnService.isRunning) {
            startService(Intent(this, BlockVpnService::class.java).setAction(BlockVpnService.ACTION_RELOAD))
        }
        val launch = packageManager.getLaunchIntentForPackage(delayedPackage)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launch)
        }
        finish()
    }
}
