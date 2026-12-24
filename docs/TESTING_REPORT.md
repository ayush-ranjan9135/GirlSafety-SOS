# Test report

24 December 2026, Windows PC. **No real phone, SMS, GPS or live Firebase project was involved.**

| Check | Result |
|---|---|
| App tests, lint, debug build, shrunk release build | 112 tests: 111 passed, 1 skipped (next row). Lint: 0 errors, 140 warnings. Both builds succeed; the release build is unsigned |
| App's live map upload against local Firebase and the real rules | Passed: sign up, upload, "I have seen this", delete |
| Database rules and reset code against local Firebase | 7 of 7 passed |
| Live map page in headless Chrome against local Firebase | Passed, see below. This script is not in the repo |

Checked on the live page: incomplete link, link before the first upload, no position yet, movement without a reload, zoom,
"I have seen this", an old position marked as old, position removed when sharing stops, secret never sent anywhere.

Covered by app tests: five presses, both triggers, no second SOS, failed text retried, no location, location switched off,
personal greeting, live link per contact, SOS without an account, share with chosen people only, fallback to texts when
the map cannot start, missed check-in, account separation. For journeys and timers: unconfirmed arrival sent once and not as
an SOS, more time, 3-hour end, unanswered question, optional SOS, chosen people only, cancel, forgotten pause, and the backup
alarm when Android refuses to start the service. The two rows that use local Firebase were not repeated for Milestone 3.

## Still to test on real phones

After the Firebase deployment. Use friends who know that it is a test.

- [ ] Five presses in another app and on the lock screen; real SMS on two operators
- [ ] Live map while walking for 30 minutes with the screen off, on a Xiaomi or similar with battery saver on
- [ ] Battery used by a live map in one hour
- [ ] Airplane mode for two minutes during a live map, then back
- [ ] Stop sharing without internet, close the app, go online: the link must end
- [ ] Force stop during a live map: the page must show the position as old, and end on time
- [ ] The live page in Safari on an iPhone and in WhatsApp's built-in browser
- [ ] Miss a check-in with the live map on
- [ ] A one-hour journey with questions every 10 minutes, screen off, battery saver on; ignore the last one
- [ ] Restart the phone during a journey
- [ ] Sign out, sign in with a second account, restart the phone
- [ ] A fluent Hindi speaker reads the new texts
