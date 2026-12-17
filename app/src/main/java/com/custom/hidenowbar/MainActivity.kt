package com.custom.hidenowbar

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var switchEnable: MaterialSwitch
    private lateinit var switchDebug: MaterialSwitch
    private lateinit var tvStatus: TextView
    private lateinit var tvModuleInfo: TextView

    companion object {
        const val PREFS_NAME = "xposed_prefs"
        const val KEY_ENABLED = "hide_now_bar_enabled"
        const val KEY_DEBUG = "debug_log_enabled"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        switchEnable = findViewById(R.id.switchEnable)
        switchDebug = findViewById(R.id.switchDebug)
        tvStatus = findViewById(R.id.tvStatus)
        tvModuleInfo = findViewById(R.id.tvModuleInfo)
        val btnReset = findViewById<MaterialButton>(R.id.btnReset)
        val btnRestartUi = findViewById<MaterialButton>(R.id.btnRestartUi)

        @Suppress("DEPRECATION")
        prefs = try {
            getSharedPreferences(PREFS_NAME, Context.MODE_WORLD_READABLE)
        } catch (_: SecurityException) {
            getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }

        val isModuleActive = isXposedActive()
        tvModuleInfo.text = if (isModuleActive) {
            "Statut module : Actif dans LSPosed / Vector (v2)"
        } else {
            "Statut module : Non actif (activez-le dans Vector + cochez System UI)"
        }

        syncUiFromPrefs()

        switchEnable.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_ENABLED, isChecked).apply()
            updateStatusText(isChecked)
        }

        switchDebug.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_DEBUG, isChecked).apply()
        }

        btnReset.setOnClickListener {
            prefs.edit()
                .putBoolean(KEY_ENABLED, true)
                .putBoolean(KEY_DEBUG, true)
                .apply()
            syncUiFromPrefs()
            Toast.makeText(this, "Paramètres remis à zéro (RAZ)", Toast.LENGTH_SHORT).show()
        }

        btnRestartUi.setOnClickListener {
            try {
                Runtime.getRuntime().exec(arrayOf("su", "-c", "killall com.android.systemui"))
                Toast.makeText(this, "Redémarrage de SystemUI...", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Root non accordé : redémarrez le téléphone manuellement", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun syncUiFromPrefs() {
        val enabled = prefs.getBoolean(KEY_ENABLED, true)
        val debug = prefs.getBoolean(KEY_DEBUG, true)
        switchEnable.isChecked = enabled
        switchDebug.isChecked = debug
        updateStatusText(enabled)
    }

    private fun updateStatusText(enabled: Boolean) {
        tvStatus.text = if (enabled) {
            "État : ON — Pilule Now Bar masquée sur l'écran de verrouillage"
        } else {
            "État : OFF — Pilule Now Bar visible normalement"
        }
    }

    private fun isXposedActive(): Boolean {
        return false
    }
}
