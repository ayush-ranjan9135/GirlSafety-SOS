# Test report

24 December 2026, Windows PC. **No real phone, mobile operator, GPS or live Firebase project was involved.**

| Check | Result |
|---|---|
| App tests, lint, debug build, shrunk release build | 153 tests: 149 passed, 4 skipped (next row). Lint: 0 errors, 142 warnings. Both builds succeed; the release build is unsigned |
| App's own account and live map code against local Firebase and the real rules | 4 of 4 passed. Live map: upload, "I have seen this", delete. Account: two people on one phone, everything back after signing in again, a contact deleted on another phone, account deletion |
| Database rules, reset code and account deletion page against local Firebase | 8 of 8 passed |
| Libraries against the osv.dev list of known weaknesses | 141 checked, one replaced (guava) |
| Shrunk release build on an Android 16 emulator | Passed, see below. One test was not finished |
| Live map page in headless Chrome against local Firebase | Passed, see below. This script is not in the repo |

Checked on the live page: incomplete link, link before the first upload, no position yet, movement without a reload, zoom,
"I have seen this", an old position marked as old, position removed when sharing stops, secret never sent anywhere.

Covered by app tests: five presses, both triggers, no second SOS, failed text retried, no location, location switched off,
personal greeting, live link per contact, SOS without an account, share with chosen people only, fallback to texts when
the map cannot start, missed check-in, account separation. For journeys and timers: unconfirmed arrival sent once and not as
an SOS, more time, 3-hour end, unanswered question, optional SOS, chosen people only, cancel, forgotten pause, and the backup
alarm when Android refuses to start the service.

Voice SOS was tested with a stand-in for the recognition: when it listens, when it must not, time to cancel, practice, missing
language. **How well a real phone hears the phrase is not known yet.**

For Milestone 5: encryption of recordings (unchanged after reading, cut-off file, changed file, wrong key), recordings separated by
account, nothing recorded before consent, a failed recording, medical details only for chosen people, reading the list of places, the
widget's states and time to cancel, all screens in Hinglish. The five kinds of nearby search were also sent to the real service
from the PC, for central Delhi, and answered. Recording, playing and
deleting were then done on the emulator, see next section.

## Release build on the emulator

24 December 2026, Android 16, Pixel 9 image, app as users would get it (shrunk), texts through the emulator's own SMS system:

- First start, onboarding, practice presses, permissions, two contacts.
- Volume keys as hardware events, app in the background: 4 presses did nothing; 5 texted both contacts once, with the right place;
  7 more sent nothing. Also from a PIN-locked screen. With the screen fully off nothing happens, as documented.
- App crashed on purpose during an SOS: it came back by itself, the SOS stayed active, nobody was texted twice.
- "I'm safe" reached both contacts.
- Sound recording during an SOS: 35 seconds, encrypted, played, saved as a valid file, another one deleted. The list locks again
  after leaving the screen.
- Nearby list from the real service. It showed the same police station twice; fixed afterwards, and tested by unit test only.
- Widget added to the home screen; SOS from it, once sent and once cancelled in time.

**Not finished:** a 15-minute check-in timer in forced deep sleep. The computer ran out of memory and the emulator was stopped.
Start time and battery use were not measured: the emulator was too slow for the numbers to mean anything. Account and live map were
not used in the release build.

`adb shell input keyevent` does not reach accessibility services. Use the `uinput` tool, and send another key first: the first
event gets a wrong time.

## Password reset email and repository, 25 December 2026

| Check | Result |
|---|---|
| App tests, lint, both builds | 153 tests: 149 passed, 4 skipped. 0 errors, 142 warnings. Both builds succeed |
| Emails and reset page without Firebase (`email.test.mjs`) | 9 of 9 passed: link never shown as text, only known placeholders, no invented expiry, contrast, size; expired, used, invalid and missing codes; code removed from the address bar |
| Database rules, reset code and account deletion against local Firebase | 8 of 8 passed. A used code is refused |
| Email in Chrome | Light, dark, 700 and 360 px, images blocked, without style block: good |
| README links and pictures | All local ones exist. All web links answered, LinkedIn refused the automatic check |
| Secrets in the changes | None found |

**Not done:** the email in a real inbox, because Firebase blocks changing it ([setup, step 3](FIREBASE_SETUP.md#3-the-reset-email)). The new
logo and page text are not on the live website yet. How long a real reset link lasts was not measured.

## Download version, 25 December 2026

| Check | Result |
|---|---|
| App tests, download and normal version | 156 each: 152 passed, 4 skipped |
| Finished APK | No accessibility service, notification access, SMS reading or SMS receiving. Not debuggable. Same signing key as before |
| Lint | Normal version 0 errors. `lintDownload` reports 4 missing service types by mistake; they are in the APK and a test checks them |

Installed and started on the emulator without a crash. An SOS was not sent with this version there.

**Not done:** installing it from a browser or chat app on a phone with Play Protect.

## First start, introduction video, sign-in and sign-up, 25 December 2026

| Check | Result |
|---|---|
| App tests, normal and download version | 186 each: 182 passed, 4 skipped. 30 are new (`AuthTest`, `IntroTest`) |
| Lint, normal version | 0 errors, 152 warnings (142 before) |
| Builds | Debug, download and shrunk release succeed |
| All screens | English, Hindi in dark, Hinglish, small phone with large text, store size: every control at least 48dp and named for screen readers |
| Video file | Opened, searched and played in Chrome: 81.5 s, picture and sound, no lost pictures |

Tried on an Android 17 emulator (720 x 1280, debug build):

- Video from start to end, captions in step, final screen; pause, next, previous, turning the screen.
- Sound only after pressing the button. Leaving the app stops the video and gives the speaker back.
- App closed in the middle: "Continue introduction". Skipped or finished: next start goes to sign-in.
- Sign-in with a made-up address against the live project: "Signing in…", then "Email or password is wrong".
- Sign-up fields, on without an account, setup, Home. Introduction from Settings in dark mode.

Found and fixed on the way: Next on the keyboard stopped at the eye symbol; the active field could be hidden by the keyboard; Back from Home led into setup.

**Not done:** creating a real account or signing in to one with the new screens (that would write to the live project; both answers are covered by tests), a real phone, TalkBack
used by a person, the download and release builds on a device. The last change, captions beside the video on a phone held sideways, was checked by test only.

## Still to test on real phones

After the Firebase deployment. Use friends who know that it is a test.

- [ ] Five presses in another app and on the lock screen; real SMS on two operators
- [ ] Live map while walking for 30 minutes with the screen off, on a Xiaomi or similar with battery saver on
- [ ] Battery used by a live map in one hour
- [ ] Airplane mode for two minutes during a live map, then back
- [ ] Stop sharing without internet, close the app, go online: the link must end
- [ ] Force stop during a live map: the page must show the position as old, and end on time
- [ ] The live page in Safari on an iPhone and in WhatsApp's built-in browser
- [ ] Miss a check-in after 15 minutes or more with the screen off and the phone left alone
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
