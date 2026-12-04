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

## Coverage floors

`jacocoTestCoverageVerification` now enforces:

- **24 %** line coverage;
- **19 %** branch coverage.

The measured baseline is **24.8 % lines / 19.7 % branches**. Raise the floors as
UI, storage and pairing tests grow.
