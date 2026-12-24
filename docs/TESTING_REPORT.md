# Test report

24 December 2026, Windows PC. **No real phone, SMS, GPS or live Firebase project was involved.**

| Check | Result |
|---|---|
| App tests, lint, debug build, shrunk release build | 146 tests: 145 passed, 1 skipped (next row). Lint: 0 errors, 142 warnings. Both builds succeed; the release build is unsigned |
| App's live map upload against local Firebase and the real rules | Passed: sign up, upload, "I have seen this", delete |
| Database rules and reset code against local Firebase | 7 of 7 passed |
| Live map page in headless Chrome against local Firebase | Passed, see below. This script is not in the repo |

Checked on the live page: incomplete link, link before the first upload, no position yet, movement without a reload, zoom,
"I have seen this", an old position marked as old, position removed when sharing stops, secret never sent anywhere.

Covered by app tests: five presses, both triggers, no second SOS, failed text retried, no location, location switched off,
personal greeting, live link per contact, SOS without an account, share with chosen people only, fallback to texts when
the map cannot start, missed check-in, account separation. For journeys and timers: unconfirmed arrival sent once and not as
an SOS, more time, 3-hour end, unanswered question, optional SOS, chosen people only, cancel, forgotten pause, and the backup
alarm when Android refuses to start the service. The two rows that use local Firebase were not repeated for Milestones 3 to 5.

Voice SOS was tested with a stand-in for the recognition: when it listens, when it must not, time to cancel, practice, missing
language. **How well a real phone hears the phrase is not known yet.**

For Milestone 5: encryption of recordings (unchanged after reading, cut-off file, changed file, wrong key), recordings separated by
account, nothing recorded before consent, a failed recording, medical details only for chosen people, reading the list of places, the
widget's states and time to cancel, all screens in Hinglish. The five kinds of nearby search were also sent to the real service
from the PC, for central Delhi, and answered. **A real recording has never been made or played**: the test environment has no
microphone and no Android key store.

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
- [ ] Voice SOS on at least three phones: practice screen, quiet room, street, phone in a pocket, screen off during a timer
- [ ] Voice SOS: does the phone beep each time listening starts? How often does TV or talk start it by mistake?
- [ ] Battery used by Voice SOS in a one-hour journey
- [ ] Record during an SOS and alone, screen off, 10 minutes; play it, save a copy, delete it; start a call while recording
- [ ] Record with Voice SOS on: it must let go of the microphone and listen again afterwards
- [ ] Widget on two launchers, after a restart, after changing the language, during a journey
- [ ] Nearby list outdoors, without internet, and calling a number from it
- [ ] Low battery text while the battery really runs down
- [ ] Fake call with a sideways camera photo and with a chosen ringtone
- [ ] Sign out, sign in with a second account, restart the phone
- [ ] A fluent Hindi speaker reads the new texts and all of Hinglish
