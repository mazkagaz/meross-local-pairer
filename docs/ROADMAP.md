# Meross Local Pairer — Roadmap

**Last verified:** 2026-12-01  
**Current version:** 2.5.0

## Déjà livré

Cette section est une synthèse. L’historique exhaustif reste dans le changelog et les releases GitHub.

- appairage Wi-Fi classique et AP ;
- appairage assisté BLE pour les appareils `MRBL_…` ;
- HTTPS 2004 uniquement et épinglage du certificat broker ;
- verrouillage biométrique et stockage des secrets via Android Keystore ;
- durcissement du cycle de vie BLE et des callbacks asynchrones ;
- validation Wi-Fi multi-BSSID et refus du fail-open ;
- CI Android, tests unitaires et couverture JaCoCo ;
- releases jusqu’à **2.5.0**.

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
| Device-family validation | in-progress | MRS100 is the reference; other families need testers | Open an issue with model/firmware |

## Rules

- Every pull request that changes behaviour must update this file.
- A pull request with no roadmap impact must contain the exact line `Roadmap: none` in its description.
- Release versions and tags are authoritative; this file describes intent and status.
- Do not mark a phase `done` without a linked validation test or PR.
