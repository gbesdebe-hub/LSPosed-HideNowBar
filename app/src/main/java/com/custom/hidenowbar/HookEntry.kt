package com.custom.hidenowbar

import android.view.View
import android.view.ViewGroup
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class HookEntry : IXposedHookLoadPackage {

    companion object {
        private const val TAG = "HideNowBarS20"
        private const val TARGET_PKG = "com.android.systemui"
        private const val SELF_PKG = "com.custom.hidenowbar"

        // Identifiants XML et classes connues de la Now Bar sous One UI 7 (Samsung SystemUI)
        private val NOWBAR_VIEW_IDS = setOf(
            "keyguard_now_bar_container",
            "now_bar_container",
            "now_bar_root",
            "facewidget_now_bar_container",
            "keyguard_now_bar_view"
        )

        private val NOWBAR_CLASS_KEYWORDS = listOf(
            "NowBarView",
            "NowBarContainer",
            "KeyguardNowBar",
            "SubScreenNowBar"
        )
    }

    private fun shouldHideNowBar(): Boolean {
        val prefs = XSharedPreferences(SELF_PKG, PrefsManager.PREFS_NAME)
        prefs.reload()
        return prefs.getBoolean(PrefsManager.KEY_HIDE_NOWBAR, PrefsManager.DEFAULT_HIDE_NOWBAR)
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        // Auto-détection dans l'interface utilisateur du module
        if (lpparam.packageName == SELF_PKG) {
            try {
                XposedHelpers.findAndHookMethod(
                    "$SELF_PKG.MainActivity",
                    lpparam.classLoader,
                    "isXposedModuleActive",
                    XC_MethodReplacement.returnConstant(true)
                )
            } catch (t: Throwable) {
                XposedBridge.log("$TAG: Erreur hook self-check: ${t.message}")
            }
            return
        }

        if (lpparam.packageName != TARGET_PKG) return

        XposedBridge.log("$TAG: SystemUI détecté, initialisation des hooks One UI 7 Now Bar...")

        // 1. Interception générique de la visibilité sur les conteneurs Now Bar du Keyguard
        // N'affecte PAS la carte QSPanel / NotificationStackScrollLayout (lecteur média notifications)
        try {
            XposedHelpers.findAndHookMethod(
                View::class.java,
                "setVisibility",
                Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (param.args[0] == View.GONE) return
                        val view = param.thisObject as? View ?: return
                        if (isLockscreenNowBarView(view) && shouldHideNowBar()) {
                            param.args[0] = View.GONE
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("$TAG: Erreur hook View.setVisibility: ${t.message}")
        }

        // 2. Masquage dès l'attachement à la fenêtre de l'écran de verrouillage
        try {
            XposedHelpers.findAndHookMethod(
                View::class.java,
                "onAttachedToWindow",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val view = param.thisObject as? View ?: return
                        if (isLockscreenNowBarView(view) && shouldHideNowBar()) {
                            view.visibility = View.GONE
                            view.layoutParams?.let { lp ->
                                lp.height = 0
                                view.layoutParams = lp
                            }
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("$TAG: Erreur hook onAttachedToWindow: ${t.message}")
        }

        // 3. Hook ciblé sur les contrôleurs One UI 7 Known Classes (si présents sur le firmware S20 port/One UI 7)
        val candidateControllers = listOf(
            "com.android.systemui.facewidget.plugin.NowBarController",
            "com.android.systemui.keyguard.nowbar.KeyguardNowBarController",
            "com.android.systemui.statusbar.phone.NowBarManager"
        )

        for (className in candidateControllers) {
            val clazz = XposedHelpers.findClassIfExists(className, lpparam.classLoader) ?: continue
            XposedBridge.log("$TAG: Contrôleur trouvé : $className")
            XposedBridge.hookAllMethods(clazz, "updateVisibility", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (shouldHideNowBar() && param.args.isNotEmpty() && param.args[0] is Boolean) {
                        param.args[0] = false
                    }
                }
            })
        }
    }

    private fun isLockscreenNowBarView(view: View): Boolean {
        // Vérification par nom de classe exacte de la pilule Keyguard (excluant NotificationMedia / MediaCarousel)
        val className = view.javaClass.name
        if (className.contains("Media", ignoreCase = true) ||
            className.contains("Notification", ignoreCase = true)
        ) {
            return false
        }

        if (NOWBAR_CLASS_KEYWORDS.any { className.contains(it, ignoreCase = false) }) {
            return true
        }

        // Vérification par ID ressource Android / Samsung SystemUI
        if (view.id != View.NO_ID) {
            try {
                val resName = view.resources.getResourceEntryName(view.id)
                if (resName in NOWBAR_VIEW_IDS) {
                    return true
                }
            } catch (_: Exception) {
            }
        }

        return false
    }
}
