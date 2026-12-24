# Google Play release checklist

Policy details checked on 24 December 2026. Check them again before you submit.

## Must be done before the first upload

- [ ] **Change the application ID.** Google Play rejects `com.example.*`. Pick a permanent one, for example
      `com.yourname.girlssafety`. Then:
      1. Register that ID as a new Android app in the Firebase console and download its `google-services.json` to `app/`.
      2. Change `applicationId` in `app/build.gradle` (leave `namespace` alone).
      3. Change both `android:targetPackage` values in `app/src/main/res/xml/shortcuts.xml`.
- [ ] **Create a release key** and keep a backup. It cannot be replaced easily.
      `keytool -genkeypair -v -keystore release.jks -alias girlssafety -keyalg RSA -keysize 2048 -validity 10000`
- [ ] **Create `keystore.properties`** in the project root (git-ignored). Without it, release builds are unsigned.
      ```
      storeFile=release.jks
      storePassword=...
      keyAlias=girlssafety
      keyPassword=...
      ```
- [ ] **Do every step in [Firebase setup](FIREBASE_SETUP.md)**: rules, reset page and reset email. The live rules could not be checked from
      this repo. If they are still in test mode, anyone can read everyone's contacts.
- [ ] In the Google Cloud console, restrict the Firebase API key to your app ID and signing certificate.
- [ ] In Firebase Authentication, turn on email enumeration protection. Consider App Check for Firestore.
- [ ] **Finish the privacy policy and the terms** in `docs/`: your name, support email, date, minimum age, liability. Then
      `node firebase/build-pages.mjs` makes both web pages. It refuses while anything is open. Deploy hosting again.
- [ ] Enter both required addresses in the Play Console: `https://girls-safety-1ca35.web.app/privacy/` and
      `https://girls-safety-1ca35.web.app/delete-account/`. The deletion page is built and works without the app.
- [ ] **New personal developer account?** Google asks for a closed test with at least 12 testers for 14 days in a row before the
      first public release ([rule](https://support.google.com/googleplay/android-developer/answer/14151465)). Plan two to three weeks.
- [ ] Build: `./gradlew bundleRelease`. Output: `app/build/outputs/bundle/release/app-release.aab`.

## Play Console declarations

| Declaration | What to say |
|---|---|
| SMS permissions | Core use: *Physical safety / emergency alerts to send SMS*. Only `SEND_SMS` is requested. This is an exception that Google reviews and can refuse. |
| AccessibilityService | Not an accessibility tool. Used to detect five presses of Volume Up. Needs a short video of the disclosure and consent. **This is the most likely reason for rejection.** If refused, remove `SafetyAccessibilityService`; the tile, shortcut and in-app keys still work. |
| Foreground service, location | SOS, check-in timer and location share. Started by the user, visible in a notification, stops when finished. Needs a video. |
| Foreground service, microphone | Sound recording that the user starts by pressing Record. Also Voice SOS during a timer or journey that the user started with the app open. Optional, off by default, shown in the notification. Needs a video. If Google refuses, for Voice SOS, it can work only with the app open; the recorder needs the type. |
| Battery (Android vitals) | Nothing to declare. Since March 2026 Google may show an app less if more than 5% of its sessions keep the phone awake for over 2 hours with the screen off ([rule](https://android-developers.googleblog.com/2026/03/battery-technical-quality-enforcement.html)). A long timer or share does that on purpose: without it, Android may send a missed check-in many minutes late. Watch the number after release. |
| Background location | The app does not request `ACCESS_BACKGROUND_LOCATION`. A missed check-in alert uses location from a service the user started. |

## Data safety form

| Data | Collected | Shared | Notes |
|---|---|---|---|
| Email address | Yes, optional | No | Account management |
| Contacts (names, numbers, relationship) | Yes, optional | No | Only with an account |
| Name, app settings, SOS history (no places) | Yes, optional | Name is sent by SMS at the user's request | Only with an account |
| Precise location | Yes, optional | Sent by SMS or live link at the user's request | Stored only while a live map link is on, end-to-end encrypted, latest position only. Check Google's current wording. |
| Approximate location for the nearby list | Yes, optional | Sent to an OpenStreetMap service, not stored by us | Rounded to about 1 km, after consent |
| Audio | No | No | Voice SOS is processed on the phone and not stored. Recordings are stored encrypted on the phone and never sent |
| Health info (blood group, allergies, medical notes) | Yes, optional | Sent by SMS only after opt-in | Only with an account, if filled in |

Encrypted in transit: yes for Firebase, **no for SMS**. Deletion: in the app and through your web page.

## Store listing draft

**Name:** Girls Safety: SOS & Check-in

**Short description (80 max):** Text your location to people you trust. Works without internet or an account.

**Full description:**

> One tap texts your location to the people you trust.
>
> - SOS with a countdown you can cancel, and a clear status for every contact
> - Check-in timer that alerts your contacts if you do not arrive
> - Location sharing by SMS for as long as you choose
> - Journey: your contacts are told if you do not confirm that you arrived
> - Live map link that opens in any browser (needs an account)
> - Press Volume Up 5 times to start an SOS, or use the home screen widget
> - Voice SOS and sound recording, only if you turn them on. Recordings stay encrypted on your phone
> - Fake call, loud siren and flashlight
> - Helplines for India, and nearby police stations and hospitals with distance and directions
> - English, Hindi and Hinglish
>
> No ads. No account needed. Your medical details reach your contacts only if you choose to add them to an SOS.
>
> Girls Safety does not contact the police and cannot guarantee that help arrives. It needs mobile signal and a SIM that
> can send SMS. Operator charges apply. In danger, call 112.

**Icon:** `docs/store/icon-512.png` (512 px, matches the launcher icon). The older `app/src/main/ic_launcher-playstore.png` does not match it.
**Feature graphic:** `docs/store/feature-graphic.png` (1024x500).
**Screenshots:** `docs/store/*.png` (1080x1920). `ScreensTest` draws them from the app's own screens with sample
contacts. To refresh them, run the unit tests and copy from `app/build/screens/store`.

## Tested without a phone

`./gradlew testDebugUnitTest` runs the real service and screens on the computer: countdown, cancel, alert text,
late location, retry, permission granted mid-alert, missed check-in and app update. For the volume keys: five slow
and fast presses, extra presses during an alert, and long or duplicate contact lists. It also opens every screen in
English, Hindi with dark theme, and on a small phone with large text. No real SMS, GPS or operator is involved.

The shrunk release build was also run on an Android 16 emulator, see [TESTING_REPORT.md](TESTING_REPORT.md).

## Test on real phones first

An emulator cannot prove these:

- [ ] SOS on at least one Xiaomi, one Samsung and one Oppo, Vivo or Realme phone, with battery saver on
- [ ] Dual-SIM phone set to "ask every time" for SMS
- [ ] Each operator your users are on, including delivery reports
- [ ] Volume key SOS with the screen on, locked, and off
- [ ] Check-in timer of 2 hours or more with the phone left alone
- [ ] TalkBack through a full SOS
- [ ] A fluent Hindi speaker reads every screen
