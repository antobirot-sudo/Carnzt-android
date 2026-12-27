# NIVAL

Sport, sommeil et eau, pour un usage personnel. Application Android native (Kotlin, Compose), pensée pour le Galaxy A36.
Tout reste sur le téléphone : ni compte, ni serveur, ni publicité, ni mesure d'audience.

## Installer

1. Sur le téléphone, ouvre la page **Releases** du dépôt et choisis la version `nival-…` la plus récente.
2. Télécharge **NIVAL.apk**, puis ouvre-le. Android demande une fois d'autoriser l'installation depuis ton navigateur.
3. Pour mettre à jour, recommence avec la version suivante : elle s'installe par-dessus et garde les données.
4. Widgets : appui long sur l'écran d'accueil, **Widgets**, **NIVAL**.

Compatible Android 10 et plus. La réfraction du verre demande Android 13 ; en dessous, un verre peint la remplace.

## État réel

**Vérifié automatiquement à chaque version** : 34 tests de calcul (allure, nuits à cheval sur minuit, totaux, comparaison à 14 jours, chrono,
commandes de l'assistant) et 13 parcours rejoués sur un émulateur Android 15 au format du Galaxy A36 (accueil, cinq onglets, eau et annulation, glisser complet
et incomplet, chrono, pause, reprise, fermeture et réouverture, tours, GPS simulé, séries et repos, minuteur, nuit, bilan, assistant,
sauvegarde puis restauration, animations réduites, six widgets). L'APK de production est lancé quatre fois de suite.

**Fait, jamais essayé sur un vrai téléphone** : fluidité, vibrations, GPS en extérieur, reconnaissance vocale, lecture de Health Connect,
minuteur pendant une longue veille avec l'économie de batterie Samsung, pose des widgets sur l'écran d'accueil One UI, mise à jour par-dessus une version précédente.

**À brancher** : une IA distante (relais décrit plus bas). **Absent** : fond de carte sous le tracé GPS, version ordinateur.

## Compiler

```
./gradlew testDebugUnitTest assembleRelease
```

Il faut un JDK 17 et le SDK Android 35. Chaque envoi sur la branche `nival` lance les tests, compile, rejoue les parcours sur émulateur,
puis publie l'APK si tout passe. La clé de signature arrive par variables d'environnement (`NIVAL_KEYSTORE`…), jamais dans le code de cette branche.

## Le code

| Dossier (`app/src/main/java/app/nival`) | Rôle |
|---|---|
| `data` | Base Room, préférences DataStore, calculs, formats français, sauvegarde JSON et CSV |
| `engine` | Horloge de séance, service écran verrouillé, GPS, alarmes, rappels, Health Connect |
| `assist` | Compréhension locale des demandes, exécution réversible, relais IA facultatif |
| `ui/kit` | Verre liquide, menu, glisser, cadrans, eau, lac, piste, graphiques, vibrations, icônes |
| `ui/screens` | Jour, Sport, Sommeil, Eau, Bilan, séance, panneaux, accueil |
| `widget` | Six widgets d'écran d'accueil |

`data`, `assist` et l'horloge (`engine/Live.kt`) ne dépendent pas de l'interface : une version ordinateur peut les reprendre et relire la sauvegarde JSON.

## Remplacer un visuel

Dépose un fichier du même nom dans `app/src/main/res/drawable-nodpi`, sans toucher au code.

| Fichiers | Contenu | Format |
|---|---|---|
| `bg_*.webp` | Paysages plein écran | 1080 × 2200 environ |
| `obj_*.webp` | Objets de sport détourés, avec transparence | 1 000 px de large au plus |
| `eau_ruban.webp`, `lune.webp`, `cadran.webp`, `bille.webp` | Eau, lune, cadran du minuteur, bille du chrono | Transparence |
| `w_*.webp`, `p_*.webp` | Fonds et aperçus des widgets | 560 à 1 000 px |

## Brancher une vraie IA

L'assistant reconnaît des commandes sur le téléphone, sans Internet. Pour des réponses libres, il lui faut un **relais** : un petit serveur à toi qui garde la clé.
Son adresse se saisit dans Réglages › Données et confidentialité. Contrat :

```
POST https://ton-relais          {"question": "…", "contexte": {"sommeil_moyen_min": "504", …}}
200                              {"reponse": "…"}
```

Le contexte contient des moyennes sur 30 jours, uniquement pour les domaines cochés. Aucune clé ne doit être placée dans l'application.

## Repères de santé

Sommeil : American Academy of Sleep Medicine, 8 à 10 h par 24 heures de 13 à 18 ans. Activité : OMS, 60 minutes par jour en moyenne de 5 à 17 ans.
NIVAL ne pose aucun diagnostic, ne conseille jamais d'augmenter une charge et ne fixe aucun objectif d'eau.

## Licences

Polices Newsreader et Manrope : SIL Open Font License, voir `docs/OFL.txt`.
