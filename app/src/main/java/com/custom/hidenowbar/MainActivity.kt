package com.custom.hidenowbar

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {

    private lateinit var switchHideNowBar: MaterialSwitch
    private lateinit var btnReset: Button
    private lateinit var btnRestartUi: Button
    private lateinit var tvStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        switchHideNowBar = findViewById(R.id.switch_hide_nowbar)
        btnReset = findViewById(R.id.btn_reset)
        btnRestartUi = findViewById(R.id.btn_restart_ui)
        tvStatus = findViewById(R.id.tv_status)

        val prefs = PrefsManager.getPrefs(this)
        val isModuleActive = isXposedModuleActive()

        switchHideNowBar.isChecked = prefs.getBoolean(
            PrefsManager.KEY_HIDE_NOWBAR,
            PrefsManager.DEFAULT_HIDE_NOWBAR
        )
        updateStatusText(isModuleActive, switchHideNowBar.isChecked)

        switchHideNowBar.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(PrefsManager.KEY_HIDE_NOWBAR, isChecked).apply()
            updateStatusText(isModuleActive, isChecked)
            Toast.makeText(
                this,
                if (isChecked) "Pilule Now Bar masquée" else "Pilule Now Bar restaurée",
                Toast.LENGTH_SHORT
            ).show()
        }

        btnReset.setOnClickListener {
            prefs.edit().clear().apply()
            prefs.edit().putBoolean(
                PrefsManager.KEY_HIDE_NOWBAR,
                PrefsManager.DEFAULT_HIDE_NOWBAR
            ).apply()
            switchHideNowBar.isChecked = PrefsManager.DEFAULT_HIDE_NOWBAR
            updateStatusText(isModuleActive, PrefsManager.DEFAULT_HIDE_NOWBAR)
            Toast.makeText(this, "Paramètres remis à zéro (ON par défaut)", Toast.LENGTH_SHORT).show()
        }

        btnRestartUi.setOnClickListener {
            try {
                Runtime.getRuntime().exec(arrayOf("su", "-c", "killall com.android.systemui"))
                Toast.makeText(this, "Redémarrage de SystemUI...", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Échec root : redémarrez SystemUI manuellement", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun updateStatusText(moduleActive: Boolean, enabled: Boolean) {
        val stateHook = if (moduleActive) "Actif dans LSPosed/Vector" else "Non détecté (vérifiez le scope SystemUI)"
        val stateToggle = if (enabled) "ON (Pilule masquée)" else "OFF (Pilule visible)"
        tvStatus.text = "Module : $stateHook\nRéglage : $stateToggle\nNote : Redémarrez SystemUI après modification."
    }

    private fun isXposedModuleActive(): Boolean {
        return false // Hooké dynamiquement par HookEntry pour retourner true
    }
}
