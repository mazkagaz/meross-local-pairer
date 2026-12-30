# Maintenance — Meross Local Pairer

Dernière revue : **2026-12-30**

## Politique de support

- **Android** : `compileSdk`/`targetSdk` 37, `minSdk` 24.
- **JDK CI** : 17 ; source/toolchain Java 17.
- **Gradle / AGP** : versions épinglées dans le wrapper et `build.gradle`.
- **F-Droid** : recette locale alignée sur les releases ; nouvelle soumission
  différée après le 2027-02-15.
- **Play Store** : décision séparée ; aucun build Play automatique.

## Rythme

| Fréquence | Action |
|---|---|
| PR avec changements de code | build, lint Android, tests unitaires ; budget lint de 0 warnings maximum |
| PR avec changements documentaires | job Docs (contrôle des traductions du manifeste) |
| Toute PR | Feature tests et agrégat Quality |
| Hebdomadaire | rebuild planifié pour détecter les changements d’environnement |
| Mensuel | revue des PR Dependabot Gradle et GitHub Actions |
| Trimestriel | revue SDK Android, AGP, Gradle, JDK |
| Annuel | revue sécurité et politique de signature |

## Automatisations

- `Dependabot` : dépendances Gradle et GitHub Actions.
- Build planifié hebdomadaire.
- Workflow `CI` : contrôle des traductions et budget lint.
- `release.yaml` : signature et publication APK.

## Checklist de release

- [ ] `versionCode` et `versionName` sont cohérents.
- [ ] Le tag et la version de l’application correspondent.
- [ ] `CHANGELOG.md` contient l’entrée de version.
- [ ] Les traductions sont synchronisées.
- [ ] Le build release est signé avec les secrets de release.
- [ ] L’APK est testé sur au moins une version Android récente.
- [ ] La recette F-Droid locale est alignée sur le tag de la release ; sa soumission à F-Droid reste une étape séparée et planifiée dans la roadmap.

## Règles de conception

- Les tests de régression standard et dégradés sont ajoutés avec chaque
  fonctionnalité.
- Les erreurs de permissions, TLS, BLE et stockage doivent être testées.
- Un changement de SDK ou d’AGP est une PR dédiée, jamais mélangée à une
  évolution fonctionnelle.
- La politique de signature reste stable : les APK de GitHub Releases, également
  distribués par Obtainium, utilisent la clé du projet ; F-Droid utilise sa propre
  clé. L’application n’est pas publiée sur le Play Store.
