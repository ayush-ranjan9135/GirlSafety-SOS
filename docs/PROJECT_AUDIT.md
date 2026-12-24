# Project audit

24 December 2026, from reading the source code.

| Area | What is there |
|---|---|
| Language and UI | Java 11, XML layouts, Material 3, own design system ([DESIGN.md](DESIGN.md)) |
| Android | minSdk 26, target 36, no Kotlin or Compose |
| Navigation | One `MainActivity` with four tabs; other screens are activities |
| Sign-in | Firebase Authentication, email and password. Optional |
| Database | Cloud Firestore. `SafetyStore` on the phone is the copy that alerts use |
| Sync | `AccountSync`, `AccountMerge` (three-way merge), `SyncJob` for retries |
| SOS | `GuardService` handles every trigger: button, five volume presses, tile, missed check-in |
| SMS | `SmsSender` with per-person status, retries, pacing and number deduplication |
| Location | `Locator`: Play services first, platform provider as fallback |
| Background | Location foreground service, wake lock, backup alarm, resume after the process was killed |
| Languages | English and Hindi |

## Worked before this round

Account and reset flow, named contacts, five-press SOS, personal messages, SOS history, check-in timer, SMS location sharing,
fake call, siren, flashlight, helplines, nearby search in the maps app, medical details, themes, Quick Settings tile.

## Gaps found

- No live map, no way for a contact to answer an alert, no choice of recipients or own end time for a share. **Done now.**
- No server code: Firestore rules are the only backend logic. Push messages between users need Cloud Functions.
- The rules, reset page and live map page are live since 24 December 2026, in a new Firebase project. The reset email text is still open.
- `com.example.girlssafety` cannot be published on Google Play.
- Tests run on the computer. Real SMS, GPS and phone makers' battery savers are untested with the current version.
- Build caches (`.gradle/`, `.idea/`) are committed to Git.
