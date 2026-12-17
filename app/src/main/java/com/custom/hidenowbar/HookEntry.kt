package com.custom.hidenowbar

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.IXposedHookZygoteInit
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class HookEntry : IXposedHookZygoteInit, IXposedHookLoadPackage {

    companion object {
        private const val TAG = "HideNowBarS20"
        private const val MODULE_PKG = "com.custom.hidenowbar"
        private const val SYSTEMUI_PKG = "com.android.systemui"
        private var prefs: XSharedPreferences? = null
        private val loggedMatches = HashSet<String>()
        private var dumpCount = 0

        // Mots-clés internes One UI 7 (S24/S25 / ExtremeROM) pour la pilule Now Bar sur le Lockscreen
        private val TARGET_KEYWORDS = listOf(
            "nowbar",
            "now_bar",
            "nowbrief",
            "now_brief",
            "ongoingactivity",
            "ongoing_activity",
            "ongoingcapsule",
            "ongoing_capsule",
            "ongoingchip",
            "ongoing_chip",
            "keyguardongoing",
            "keyguard_ongoing",
            "lockscreenongoing",
            "lockscreen_ongoing",
            "facewidget_now",
            "sec_now_bar",
            "subscreen_ongoing"
        )

        // Exclusions strictes pour préserver la carte multimédia et les notifications
        private val EXCLUDE_KEYWORDS = listOf(
            "notification_stack",
            "notification_panel",
            "qs_media",
            "media_carousel",
            "media_player",
            "media_host",
            "media_control",
            "media_view",
            "media_container",
            "expanded",
            "shade",
            "status_bar_window",
            "status_bar_contents",
            "status_bar_ongoing",
            "statusbar_ongoing",
            "operator_name",
            "battery",
            "clock"
        )
    }

    override fun initZygote(startupParam: IXposedHookZygoteInit.StartupParam?) {
        prefs = XSharedPreferences(MODULE_PKG, MainActivity.PREFS_NAME).apply {
            makeWorldReadable()
        }
    }

    private fun isEnabled(): Boolean {
        prefs?.reload()
        return prefs?.getBoolean(MainActivity.KEY_ENABLED, true) ?: true
    }

    private fun isDebug(): Boolean {
        return prefs?.getBoolean(MainActivity.KEY_DEBUG, true) ?: true
    }

    private fun logOnce(key: String, msg: String) {
        if (isDebug() && loggedMatches.add(key)) {
            XposedBridge.log("$TAG: $msg")
        }
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName == MODULE_PKG) {
            try {
                XposedHelpers.findAndHookMethod(
                    "$MODULE_PKG.MainActivity",
                    lpparam.classLoader,
                    "isXposedActive",
                    XC_MethodReplacement.returnConstant(true)
                )
            } catch (_: Throwable) {
            }
            return
        }

        if (lpparam.packageName != SYSTEMUI_PKG) return

        XposedBridge.log("$TAG [v2]: SystemUI détecté sur ExtremeROM, activation des hooks One UI 7...")

        hookViewVisibility(lpparam.classLoader)
        hookViewAttachment(lpparam.classLoader)
        hookSamsungControllers(lpparam.classLoader)
    }

    private fun isTargetLockscreenNowBar(view: View): Boolean {
        val className = view.javaClass.name.lowercase()
        val resName = getResourceNameSafe(view).lowercase()
        val combined = "$className|$resName"

        if (EXCLUDE_KEYWORDS.any { combined.contains(it) }) {
            return false
        }

        val matchesKeyword = TARGET_KEYWORDS.any { combined.contains(it) }
        if (!matchesKeyword) return false

        // S'assurer que la vue appartient au Keyguard / Lockscreen ou porte explicitement "nowbar" / "keyguard"
        val isExplicitLockscreen = combined.contains("keyguard") ||
                combined.contains("lockscreen") ||
                combined.contains("nowbar") ||
                combined.contains("now_bar") ||
                combined.contains("nowbrief") ||
                hasKeyguardAncestor(view)

        return isExplicitLockscreen
    }

        private fun hasKeyguardAncestor(view: View): Boolean {
        var current: android.view.ViewParent? = view.parent
        var depth = 0
        while (current is View && depth < 14) {
            val v = current as View
            val pClass = v.javaClass.name.lowercase()
            val pRes = getResourceNameSafe(v).lowercase()
            val pCombined = "$pClass|$pRes"

            if (pCombined.contains("notification_stack") ||
                pCombined.contains("qs_panel") ||
                pCombined.contains("quick_settings") ||
                pCombined.contains("status_bar_contents")
            ) {
                return false
            }

            if (pCombined.contains("keyguard") ||
                pCombined.contains("lockscreen") ||
                pCombined.contains("notification_panel") ||
                pCombined.contains("bottom_area")
            ) {
                return true
            }
            current = v.parent
            depth++
        }
        return false
    }

    private fun getResourceNameSafe(view: View): String {
        val id = view.id
        if (id == View.NO_ID || id == 0) return ""
        return try {
            view.resources.getResourceEntryName(id)
        } catch (_: Throwable) {
            ""
        }
    }

    private fun hideView(view: View, reason: String) {
        logOnce(
            "${view.javaClass.name}:${getResourceNameSafe(view)}",
            "MASQUÉ ($reason) -> class=${view.javaClass.name}, id=${getResourceNameSafe(view)}"
        )
        view.visibility = View.GONE
        view.alpha = 0f
        view.scaleX = 0f
        view.scaleY = 0f
    }

    private fun hookViewVisibility(classLoader: ClassLoader) {
        try {
            XposedHelpers.findAndHookMethod(
                View::class.java,
                "setVisibility",
                Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!isEnabled()) return
                        val visibility = param.args[0] as Int
                        if (visibility == View.GONE) return

                        val view = param.thisObject as View
                        if (isTargetLockscreenNowBar(view)) {
                            param.args[0] = View.GONE
                            view.alpha = 0f
                            logOnce(
                                "vis:${view.javaClass.name}:${getResourceNameSafe(view)}",
                                "setVisibility(GONE) -> class=${view.javaClass.name}, id=${getResourceNameSafe(view)}"
                            )
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("$TAG: Erreur hook setVisibility: ${t.message}")
        }
    }

    private fun hookViewAttachment(classLoader: ClassLoader) {
        try {
            XposedHelpers.findAndHookMethod(
                View::class.java,
                "onAttachedToWindow",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!isEnabled()) return
                        val view = param.thisObject as View

                        if (isTargetLockscreenNowBar(view)) {
                            hideView(view, "onAttachedToWindow")
                            return
                        }

                        // Diagnostic ciblé sur la zone basse de l'écran de verrouillage (KeyguardBottomArea)
                        val resName = getResourceNameSafe(view).lowercase()
                        val clsName = view.javaClass.name.lowercase()
                        if (isDebug() && dumpCount < 40 &&
                            (resName.contains("keyguard_bottom") || clsName.contains("keyguardbottomarea"))
                        ) {
                            dumpCount++
                            dumpViewTree(view, 0)
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("$TAG: Erreur hook onAttachedToWindow: ${t.message}")
        }
    }

    private fun dumpViewTree(view: View, depth: Int) {
        if (depth > 5) return
        val indent = "  ".repeat(depth)
        val idName = getResourceNameSafe(view)
        XposedBridge.log("$TAG [TREE]: $indent${view.javaClass.name} (id=$idName, vis=${view.visibility})")
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                dumpViewTree(view.getChildAt(i), depth + 1)
            }
        }
    }

    private fun hookSamsungControllers(classLoader: ClassLoader) {
        val candidateClasses = listOf(
            // Classes Now Bar / Ongoing Activity One UI 7 (S24/S25 / ExtremeROM)
            "com.android.systemui.nowbar.NowBarController",
            "com.android.systemui.nowbar.KeyguardNowBarController",
            "com.android.systemui.nowbar.NowBarViewController",
            "com.android.systemui.statusbar.phone.ongoingactivity.OngoingActivityController",
            "com.android.systemui.statusbar.phone.ongoingactivity.KeyguardOngoingActivityController",
            "com.android.systemui.statusbar.phone.ongoingactivity.OngoingCardController",
            "com.android.systemui.keyguard.KeyguardOngoingActivityController",
            "com.android.systemui.facewidget.plugin.FaceWidgetNowBarController"
        )

        val candidateMethods = listOf(
            "showNowBar",
            "updateNowBar",
            "onNowBarUpdated",
            "updateVisibility",
            "setNowBarVisibility",
            "showKeyguardOngoing",
            "updateKeyguardOngoing",
            "addOngoingActivity",
            "updateOngoingActivity",
            "showOngoingCard"
        )

        for (clsName in candidateClasses) {
            val clazz = XposedHelpers.findClassIfExists(clsName, classLoader) ?: continue
            XposedBridge.log("$TAG [v2]: Contrôleur Samsung trouvé -> $clsName")
            for (method in clazz.declaredMethods) {
                if (candidateMethods.any { method.name.contains(it, ignoreCase = true) }) {
                    try {
                        XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun beforeHookedMethod(param: MethodHookParam) {
                                if (!isEnabled()) return
                                logOnce("ctrl:$clsName.${method.name}", "Blocage méthode $clsName.${method.name}")
                                if (method.returnType == Void.TYPE) {
                                    param.result = null
                                } else if (method.returnType == Boolean::class.javaPrimitiveType) {
                                    param.result = false
                                }
                            }
                        })
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }
}
