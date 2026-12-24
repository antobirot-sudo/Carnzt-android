# Lock-in

Application Android personnelle, hors ligne, écrite en Kotlin et Jetpack Compose pour le Samsung Galaxy A36.

## Installer

1. Ouvre l'onglet **Releases** de ce dépôt depuis le téléphone, cherche « Lock-in » et télécharge `Lock-in.apk`.
2. Ouvre le fichier. Android demande une fois l'autorisation d'installer depuis ton navigateur.
3. Conseillé sur Samsung : Paramètres > Batterie > Limites d'utilisation en arrière-plan > Applis jamais en veille > ajoute Lock-in. La fin de séance sonne alors toujours à l'heure.

Les versions suivantes s'installent par-dessus : tes données restent.

## Compiler

`./gradlew assembleRelease` avec un JDK 17 et le SDK Android 35. Chaque envoi sur la branche `lock-in` compile, teste, publie l'APK dans Releases, puis rejoue tout le parcours sur émulateur (captures sur la branche `lock-in-ecrans`).

## Où trouver quoi

| Dossier | Rôle |
|---|---|
| `data/` | Room, DataStore, règles du planning (`Planner.kt`), photos, sauvegarde |
| `timer/` | Minuteur sans service permanent, alarmes, notifications, rappels |
| `widget/` | Widget d'écran d'accueil : l'horloge, le lancement et le décompte |
| `ui/theme/` | Couleurs et typographies |
| `ui/kit/` | Matières GPU (`Shaders.kt`), barre liquide, appui prolongé, molettes, haptique |
| `ui/screens/` | Un fichier par écran |

Polices : Newsreader, Manrope et Inter, sous licence SIL OFL (`docs/OFL.txt`).

Aucune clé de signature n'est dans le code : elle passe par les variables `LOCKIN_*` au moment de compiler.
