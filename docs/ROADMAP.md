# Meross Local Pairer — Roadmap

**Last verified:** 2026-12-30

**Current version:** 2.6.0

## Déjà livré

Cette section est une synthèse. L’historique exhaustif reste dans le changelog et les releases GitHub.

- appairage Wi-Fi classique et AP ;
- appairage assisté BLE pour les appareils `MRBL_…` ;
- HTTPS 2004 uniquement et épinglage du certificat broker ;
- verrouillage biométrique et stockage des secrets via Android Keystore ;
- durcissement du cycle de vie BLE et des callbacks asynchrones ;
- validation Wi-Fi multi-BSSID et refus du fail-open ;
- CI Android, tests unitaires et couverture JaCoCo ;
- releases jusqu’à **2.6.0**.

Voir [le changelog](../CHANGELOG.md) et les [releases](https://github.com/mazkagaz/meross-local-pairer/releases).

Status values: `done`, `in-progress`, `planned`, `blocked`, `deferred`.

| Phase | Status | Scope | Validation / notes |
|---|---|---|---|
| AP pairing | done | Local AP setup and response validation | Tested on real hardware |
| BLE-assisted pairing | done | `MRBL_…` devices, including recent MRS100 | Tested on real hardware |
| HTTPS and certificate pinning | done | HTTPS 2004 only, broker certificate pinning | Required for broker 1.2.1+ |
| Biometric lock and secure storage | done | Android Keystore, CryptoObject flow | Tested on a real phone |
| BLE lifecycle hardening | done | Callback/lifecycle cleanup and reconnection | Covered by Android tests |
| F-Droid distribution | deferred | Resubmit the pairer recipe after 2027-02-15 with the latest-only recipe | Previous MR closed |
| Device-family validation | in-progress | MRS100 is the reference; MSS510XR validated; MSS510X and MSG100 reported working; other families need testers | Open an issue with model/firmware |
| Broker 2.5 / integration 5.5 compatibility | in-progress | Validate pairing and certificate pinning against broker 2.5.0 and integration 5.5.2 | Broker 2.5.0 and integration 5.5.2 are released; no pairing protocol change expected; validation remains, with the real-device matrix tracked in T-P4 |
| Pairing log obfuscation | done | Complete redaction of copied pairing logs before tester collection | Structured events and per-session HMAC tokens; copied logs always sanitized; debug/release logcat sanitized; raw identifiers only in the local `dev` build (`org.localpairer.dev`, never distributed). Validation: [#56](https://github.com/mazkagaz/meross-local-pairer/pull/56), unit and instrumented tests, `assembleDev` |
| Test suite review | done | Complete audit of unit, functional, E2E and CI gates | [Report](https://github.com/mazkagaz/meross-local-broker/blob/main/docs/testing/TEST-REVIEW.md) |

## Test review actions

| ID | Priority | Status | Scope | Validation / notes |
|---|---|---|---|---|
| T-P1 | P0 | done | Raise the JaCoCo floor progressively | Historical step (2026-12-04): floors raised to 23 % lines and 17 % branches; measured 23.3 % / 18.5 %. Current gate: 24 % lines / 19 % branches (T-P3, 2026-12-04) |
| T-P2 | P0 | done | Strengthen the feature-test gate | Module-to-test table enforced for app and merosslib sources; path-only test-file check removed |
| T-P3 | P1 | done | Cover pairing, BLE, TLS and secure storage | TLS pin store, BLE framing/error paths and secure-storage error paths covered; floors raised to 24 % lines / 19 % branches |
| T-P4 | P1 | planned | Define a real-device validation matrix | Instrumented tests run on an emulator only; see the emulator limits in `docs/TESTING.md` |
| T-P5 | P1 | done | Run tests after merge on `main`, or add a merge queue | Covered by PR/schedule checks plus `main` protection (`strict`, admins enforced, no force push); no post-merge duplicate |
| T-P6 | P2 | done | Document emulator limits and brittle tests | Added the emulator, brittle-test and T-P4 coverage sections to `docs/TESTING.md`; real-device pairing remains manual |

## Coverage strategy

Décision validée le **2026-12-04** après un spike local de couverture
instrumentée :

- le gate des PR reste la couverture **unitaire** JaCoCo : **24 % lignes /
  19 % branches** ;
- la couverture instrumentée utilise `enableAndroidTestCoverage` et
  `createDebugAndroidTestCoverageReport` d’AGP ;
- le rapport fusionné unitaire + instrumenté est produit par le workflow
  **Merged coverage** (`coverage.yaml`), nightly et manuel, hors gate PR ;
- aucun seuil fusionné bloquant n’est imposé pour l’instant ;
- ajouter de vrais scénarios instrumentés avant de relever un seuil fusionné ;
  la validation sur appareil réel reste suivie dans T-P4 ;
- job implémenté dans `.github/workflows/coverage.yaml` (nightly + manuel),
  rapport XML/HTML et résumé sans seuil bloquant.

Mesures du spike, émulateur logiciel sans KVM :

| Périmètre | Lignes | Branches |
| --- | ---: | ---: |
| Unitaire | 24,8 % | 19,7 % |
| Instrumenté seul | 10,3 % | 7,3 % |
| Fusion unitaire + instrumenté | 26,2 % | 21,3 % |

La suite instrumentée complète a pris environ 7 minutes en local. Le rapport
instrumenté seul ne suffit pas encore à représenter les parcours UI/BLE réels.

## Rules

- Every pull request that changes behaviour must update this file.
- A pull request with no roadmap impact must contain the exact line `Roadmap: none` in its description.
- Release versions and tags are authoritative; this file describes intent and status.
- Do not mark a phase `done` without a linked validation test or PR.
