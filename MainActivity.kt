package com.example.colorbot

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        status = TextView(this).apply { textSize = 18f; setPadding(0, 0, 0, 32) }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(status)
            addView(Button(this@MainActivity).apply {
                text = "1. Activar servicio de accesibilidad"
                setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            })
            addView(Button(this@MainActivity).apply {
                text = "2. Iniciar bot"
                setOnClickListener {
                    val s = BotService.instance
                    if (s == null) status.text = "Activa primero el servicio"
                    else { s.startBot(); status.text = "Bot en marcha (60 s)" }
                }
            })
            addView(Button(this@MainActivity).apply {
                text = "3. Parar bot"
                setOnClickListener { BotService.instance?.stopBot(); status.text = "Parado" }
            })
        }
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        status.text = if (BotService.instance == null) "Servicio desactivado" else "Servicio activo"
    }
}
