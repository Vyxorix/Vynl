# Contributing to Vynl

Thank you for contributing to Vynl! Every contribution must preserve Vynl's
adless, tracker-free, open-source (GPL-3.0) values.

## Developer Certificate of Origin (DCO)
All commits and pull requests **must** include a DCO `Signed-off-by` trailer:

```bash
git commit -s -m "feat(designsystem): refine palette contrast tokens"
```

This adds:
```text
Signed-off-by: Your Name <your.email@example.com>
```

By signing off, you certify the Developer Certificate of Origin v1.1
(<https://developercertificate.org/>).

## Code Quality & Licensing
- Every new `.kt` / `.kts` source file must carry the Vyxorix GPL-3.0 license header.
- Zero warnings from `ktlint` and `detekt`.
- Unit and Robolectric/Compose UI tests must pass locally (`gradle testDebugUnitTest`).
- Never introduce ads, analytics, telemetry, crash-reporting SDKs, or hardcoded secrets.
