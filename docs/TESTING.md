# Test strategy

The pairer keeps the expensive Gradle and emulator jobs on pull requests and
scheduled runs. It does not repeat them on every `main` merge.

`main` is protected by `strict`, `enforce_admins`, disabled force pushes and
the required `CI` aggregate check. A pull request must therefore be up to date
with `main`; the tree tested by the PR is the tree that lands in `main`.

This remains valid while:

- every change goes through a pull request;
- `strict` and `enforce_admins` remain enabled;
- merges are not batched outside pull requests;
- the required check remains the `CI` aggregate.

If one of these guarantees changes, reconsider a post-merge smoke run or a
merge queue. Standard coverage is described in the broker and integration
strategy documents:

- https://github.com/mazkagaz/meross-local-broker/blob/main/docs/testing/TESTING.md
- https://github.com/mazkagaz/meross-local-cloud/blob/main/docs/testing/STRATEGY.md

## Broker/integration compatibility

Profile schema 4 does not change the pairing protocol or certificate pinning.
Before recommending a broker/integration release, run the existing pairing
flows against it and verify HTTPS 2004, CA pinning and the local account
creation path. No schema-specific test is required in the pairer. Current
validation status is tracked in `docs/ROADMAP.md`; see the emulator limits
below before treating a green run as real-device validation.

## Coverage floors

`jacocoTestCoverageVerification` now enforces:

- **24 %** line coverage;
- **19 %** branch coverage.

The measured baseline is **24.8 % lines / 19.7 % branches**. Raise the floors as
UI, storage and pairing tests grow.

## Merged coverage job

`.github/workflows/coverage.yaml` runs nightly and on manual dispatch:

1. unit tests with `testDebugUnitTest` + JaCoCo;
2. instrumented tests on an API 35 emulator with
   `-PinstrumentedCoverage=true`;
3. the `jacocoMergedCoverageReport` task, merging
   `testDebugUnitTest.exec` and the instrumented `coverage.ec` files;
4. XML/HTML reports and the step-summary percentages.

It is **informational only**: no merged threshold is enforced. The blocking PR
gate remains the unit coverage floors above. The report is uploaded as
`merged-coverage-reports` and also drives the nightly coverage trend.

## Emulator limits

The instrumented suite runs on a software Android emulator (without KVM in
CI). A green run is useful, but it is **not** a real pairing validation.

What the emulator does not reproduce:

- a real Wi-Fi AP / provisioning mode, the device joining the network, and
  multi-BSSID or fail-open behaviour;
- a real Bluetooth LE peripheral, GATT notifications, encryption timing and
  reconnection after the device disappears;
- a hardware-backed Android Keystore (TEE/StrongBox) and a real biometric
  prompt;
- the broker's real CA and certificate-pin mismatch/reset flow;
- OEM background restrictions, rotation, process death and lifecycle timing;
- real Meross firmware quirks and network latency.

Consequences:

- `HttpClientInstrumentedTest` uses `MockWebServer` and a permissive hostname
  verifier: it validates request parsing and TLS-policy wiring, not the real
  broker pin;
- `SecureStore*Test` and `BiometricLock*Test` validate the application API and
  failure paths, but the emulator Keystore is software-backed and biometric
  unlock is simulated;
- BLE tests use frames and fakes; they do not prove discovery or provisioning
  against a real `MRBL_…` device;
- Activity/Robolectric tests prove launch and lifecycle wiring, not a complete
  pairing flow.

The real-device matrix remains **T-P4** and is manual. At minimum it must cover
AP pairing, BLE pairing, TLS pin mismatch/reset, lock/unlock and secure-store
persistence across process death, multi-BSSID Wi-Fi, and a broker restart.

## Brittle or environment-dependent tests

These tests are intentionally kept, but they are change detectors rather than
behavioural proof:

- Robolectric/activity tests (`AppLaunchTest`, `PairActivityTest`,
  `UiLifecycleTest`, `AppLaunchInstrumentedTest`): launch/lifecycle wiring;
- `HttpClientInstrumentedTest`: `MockWebServer`, not a real broker;
- `SecureStore*Test`, `BiometricLock*Test`: software Keystore and simulated
  biometric;
- BLE frame/protocol tests: fixture-driven, no real GATT timing;
- redaction tests: exact structured tokens and formatting are asserted, so an
  intentional format change requires updating the expected strings.

Tests that branch on `Build.VERSION.SDK_INT` only cover the emulator's API
level. API-specific Wi-Fi and permission branches must be checked on the
supported real-device matrix.

When one of these tests fails, first determine whether it is a real regression
or an emulator/environment assumption before changing production code.
