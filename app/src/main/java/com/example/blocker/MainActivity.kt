package com.example.blocker

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.widget.*

class MainActivity : Activity() {
    // Add more only from trusted sources. Never type scripture from memory.
    private val passages = listOf(
        "Keep thy heart with all diligence; for out of it are the issues of life.\n\nProverbs 4:23 (KJV)"
    )
    private lateinit var passage: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 2)
        passage = TextView(this).apply { textSize = 22f; setPadding(0, 0, 0, 64) }
        val on = Button(this).apply { text = "Turn protection on"; setOnClickListener { start() } }
        val off = Button(this).apply { text = "Turn protection off"; setOnClickListener { confirmStop() } }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 160, 48, 48)
            addView(passage); addView(on); addView(off)
        })
    }

    override fun onResume() { super.onResume(); passage.text = passages.random() }

    private fun start() {
        val ask = VpnService.prepare(this)
        if (ask != null) startActivityForResult(ask, 1) else startService(Intent(this, BlockVpnService::class.java))
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK) start()
    }

    private fun confirmStop() {
        val chars = "abcdefghjkmnpqrstuvwxyz23456789"
        val code = (1..50).map { chars.random() }.joinToString("")
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            isLongClickable = false // no paste menu
            setTextIsSelectable(false)
        }
        AlertDialog.Builder(this)
            .setTitle("Is this just an impulse?")
            .setMessage("Type this to turn off:\n\n$code")
            .setView(input)
            .setPositiveButton("Turn off") { _, _ ->
                if (input.text.toString() == code)
                    startService(Intent(this, BlockVpnService::class.java).setAction("STOP"))
                else Toast.makeText(this, "Doesn't match. Still on.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Keep it on", null)
            .show()
    }
}
