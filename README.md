# Now Bar Lockscreen Hider (One UI 7 - Galaxy S20)

Module LSPosed / Vector permettant de masquer uniquement la pilule **Now Bar** sur l'écran de verrouillage (`Keyguard`) sous One UI 7, tout en conservant intacte la carte multimédia dans le panneau des notifications.

## Fonctionnalités
- **Compatibilité Vector / LSPosed** : Déclaration `xposedsharedprefs` (`MODE_WORLD_READABLE` géré automatiquement par LSPosed) et portée préconfigurée sur `com.android.systemui`.
- **Filtrage chirurgical** : Cible uniquement les vues et contrôleurs de la pilule `NowBar` de l'écran de verrouillage et exclut explicitement les classes liées aux notifications et au carrousel multimédia (`MediaCarousel`).
- **Interface ON / OFF et RAZ** : Interrupteur principal, bouton de remise à zéro (RAZ) et bouton de redémarrage rapide de `SystemUI` (root).

## Compilation en APK
1. Ouvrez le dossier `HideNowBarS20` dans **Android Studio** (ou exécutez `./gradlew assembleRelease` avec le SDK Android 35 installé).
2. Installez l'APK généré (`app/build/outputs/apk/release/app-release-unsigned.apk` après signature ou `assembleDebug`).
3. Activez le module dans **LSPosed / Vector** en vérifiant que **System UI (`com.android.systemui`)** est coché.
4. Ouvrez l'application **Now Bar Lockscreen Hider**, réglez votre choix (ON par défaut) et appuyez sur **Redémarrer SystemUI**.
