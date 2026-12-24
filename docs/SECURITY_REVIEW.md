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

## Accepted risks

- Whoever gets the link can watch, for example if a contact forwards it. The app says so before sharing. Stopping ends it for all.
- "I have seen this" shows that someone used that contact's link, not who held the phone.
- The page that decrypts comes from our own hosting. Someone who takes over the Firebase account could change it. Use two-step login.
- OpenStreetMap sees the viewer's IP address and roughly which area is shown.
- SMS is not encrypted.

## Open

- [ ] Deploy the rules. **Until then the live database uses unknown rules.**
- [ ] Turn on email enumeration protection and App Check. Rules alone cannot limit how many links one account makes.
- [ ] Encrypt the medical notes in the account document. Today they are protected by the rules and Firebase's own storage encryption.
- [ ] Check dependencies for known problems before release.
