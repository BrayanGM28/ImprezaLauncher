package com.bguerrero.imprezalauncher

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Pantalla de diagnóstico de fallos sin Compose para mostrar cualquier excepción
 * fatal en el radio TS10 en lugar de cerrarse en silencio.
 */
class CrashReportActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val trace = intent.getStringExtra(EXTRA_TRACE) ?: "Error desconocido"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#04091A"))
            setPadding(36, 36, 36, 36)
        }

        val title = TextView(this).apply {
            text = "ImprezaLauncher detectó un error al iniciar"
            setTextColor(Color.parseColor("#FF5252"))
            textSize = 20f
        }
        root.addView(title)

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 16, 0, 16)
        }
        val copyBtn = Button(this).apply {
            text = "Copiar error"
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("ImprezaLauncher Crash", trace))
                Toast.makeText(this@CrashReportActivity, "Error copiado", Toast.LENGTH_SHORT).show()
            }
        }
        val retryBtn = Button(this).apply {
            text = "Reintentar"
            setOnClickListener {
                startActivity(
                    Intent(this@CrashReportActivity, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    },
                )
                finish()
            }
        }
        actions.addView(copyBtn)
        actions.addView(retryBtn)
        root.addView(actions)

        val scroll = ScrollView(this)
        val body = TextView(this).apply {
            text = trace
            setTextColor(Color.parseColor("#EAF1FB"))
            textSize = 13f
            setTextIsSelectable(true)
        }
        scroll.addView(body)
        root.addView(scroll)

        setContentView(root)
    }

    companion object {
        const val EXTRA_TRACE = "crash_trace"
    }
}
