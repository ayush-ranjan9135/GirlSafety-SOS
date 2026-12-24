# Security review

24 December 2026. Own review of the code, not an outside audit.

| Topic | State |
|---|---|
| Account isolation | By the database rules, tested with two accounts. On the phone, data of another account is removed at sign-in |
| Passwords and reset codes | Handled only by Firebase. Codes work once, for one hour |
| Live links | 131-bit secret, end-to-end encrypted, cannot be listed, end by themselves, can be ended at once |
| Live page | Strict content policy, no outside scripts, contact names inserted as text only |
| Secrets in the code | None found. `google-services.json` holds public identifiers; restrict its key in the Google Cloud console |
| Transport | HTTPS only; plain HTTP is off except in local test builds |

## Second pass for Milestone 6

Read again: service, alarms, SMS, account, live links, recordings, nearby search, manifest, backup rules.

- No other app can start or cancel an SOS. Exported are only the launcher screen and the tile, which Android protects.
- Logs contain error names only, never names, numbers or places.
- New web page for account deletion: gives the same answer for a wrong password and an unknown address, stores nothing, deletes
  the data before the account.
- Accepted: contacts and medical details lie unencrypted in the app's private storage, protected by Android's own encryption.

## Accepted risks

- Whoever gets the link can watch, for example if a contact forwards it. The app says so before sharing. Stopping ends it for all.
- "I have seen this" shows that someone used that contact's link, not who held the phone.
- The page that decrypts comes from our own hosting. Someone who takes over the Firebase account could change it. Use two-step login.
- OpenStreetMap sees the viewer's IP address and roughly which area is shown.
- SMS is not encrypted.

## Open

- [x] Rules deployed on 24 December 2026. Checked from outside without an account: reading, listing and writing are refused, and asking
      for a reset email does not tell whether an address has an account.
- [ ] The old project `girls-safety-1ca35` cannot be opened, so its data and rules could not be checked or deleted.
- [ ] Turn on email enumeration protection and App Check. Rules alone cannot limit how many links one account makes.
- [ ] Encrypt the medical notes in the account document. Today they are protected by the rules and Firebase's own storage encryption.
- [x] Dependencies checked on 24 December 2026: 141 libraries against osv.dev. One hit, `guava` 32.1.3 (GHSA-xxph-c9ww-hj94).
      The app never uses the affected function; the fixed version 33.7.2 is now forced anyway. Repeat before each release.
