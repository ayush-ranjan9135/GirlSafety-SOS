<p align="center">
  <img src="docs/images/banner.png" alt="Girls Safety. Your Safety. Your Circle. Your Peace of Mind." width="100%">
</p>

<p align="center">
  <strong>An Android app that texts your location to the people you trust when you need help.</strong><br>
  The SOS works without internet and without an account.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B-0F5A60" alt="Android 8.0 or newer">
  <img src="https://img.shields.io/badge/Java-11-0F5A60" alt="Java 11">
  <img src="https://img.shields.io/badge/Backend-Firebase-0F5A60" alt="Backend: Firebase">
  <img src="https://img.shields.io/badge/Version-3.0_test-8F5200" alt="Version 3.0, test version">
</p>

<p align="center">
  <a href="https://github.com/ayush-ranjan9135/GirlSafety-SOS/releases/tag/v3.0-test">Download</a> ·
  <a href="#features">Features</a> ·
  <a href="#installation-and-setup">Setup</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#security-and-privacy">Security</a> ·
  <a href="docs/">Documentation</a>
</p>

> [!WARNING]
> **Version 3.0 is a test version. Do not rely on it in a real emergency yet.** Its SOS, timers and live map have been tested on a
> computer and an emulator, but not yet confirmed on real phones and mobile networks. See the [test report](docs/TESTING_REPORT.md).

## Overview

In danger there is often no time to unlock a phone, open a chat and explain where you are. Data may be off, and the people who
could help may not have the same app.

Girls Safety shortens that to one tap or five presses of a volume key. It sends an ordinary SMS with your location to contacts you
chose earlier, shows what the network reported for each of them, and tries again if a text fails. Your contacts need no app.

It is made for women and girls in India first: the helplines are Indian and the app speaks English, Hindi and Hinglish. Anyone can use
the alerts.

## Screenshots

| Home | Active SOS | Check-in timer |
|:---:|:---:|:---:|
| <img src="docs/store/1-MainActivity.png" width="240" alt="Home screen with the SOS button and the message SOS is ready"> | <img src="docs/store/2-SosActive.png" width="240" alt="Active SOS, sent to 2 of 2 contacts, with the status for each person"> | <img src="docs/store/3-CheckIn.png" width="240" alt="Check-in timer with a choice of times"> |
| **SOS check** | **Nearby help** | **Helplines** |
| <img src="docs/store/4-ReadinessActivity.png" width="240" alt="SOS check showing that contacts, SMS and location are ready"> | <img src="docs/store/5-NearbyActivity.png" width="240" alt="Nearby help with police stations and hospitals"> | <img src="docs/store/6-HelplinesActivity.png" width="240" alt="List of Indian emergency numbers"> |

## Features

**Built** means in the app and covered by automatic tests. Details and open points: [feature status](docs/FEATURE_STATUS.md).

| Area | What it does | Status |
|---|---|---|
| **Emergency SOS** | One tap, a countdown you can cancel, then an SMS with your location to every trusted contact. Also from the lock screen with five presses of Volume Up, a widget, a Quick Settings tile or your own spoken phrase | Built |
| **Volume keys in other apps** | Needs an accessibility service, which the download version leaves out: Google Play Protect blocks such downloads in India and some other countries. There the volume keys work on the app's main screens only | Built, not in the download version |
| **Emergency contacts** | People you choose, with relationship and main contact. A test text shows them what an alert looks like | Built |
| **Delivery status** | Sent, delivered or failed for each person, as reported by the network. Failed texts are repeated, never sent twice | Built |
| **Live location** | Location by SMS for a set time, or a link to a live map that opens in any browser. Contacts can press "I have seen this" | Built, the map needs an account |
| **Safe Journey** | Contacts are told if you do not confirm your arrival | Built, by time only: no route tracking |
| **Safety timer** | Contacts are told if you do not check in. Can be paused, extended or cancelled | Built |
| **Fake incoming call** | With your own caller name, picture and ringtone | Built |
| **Nearby help** | Police, hospitals and more, with distance and phone number from OpenStreetMap | Partly: a list, no map inside the app |
| **Sound recording** | Started only by you, encrypted, kept on the phone | Built |
| **More tools** | Siren, flashlight, helplines, safety guide, low battery text | Built |
| **Account** | Optional. Brings contacts, settings and SOS history back on a new phone. Password reset by email, deletion in the app or [on the web](https://girls-safety-sos.web.app/delete-account/) | Built |
| **First start** | An 81-second introduction video with captions in three languages. Skip it, continue it later or open it again in Settings. Needs no internet | Built |
| **SOS history** | The last 20 alerts, without places on purpose | Built |
| **Trusted Circle** | Alerts between people who both use the app | Planned |

## Limits

- **It does not contact the police** and cannot guarantee that help arrives.
- It needs a SIM that can send SMS, and mobile signal. Your operator may charge for texts.
- Volume key SOS does not work while the screen is fully off. Press the power button first; there is no need to unlock.
- It also stops after a force stop, and after a restart until you unlock the phone once.
- "Delivered" means that the network says so. It does not mean that somebody has read it.
- The live map needs internet on both sides. Location texts do not.

## How to use it

1. **Watch the introduction or skip it**, then sign in, register, or go on without an account.
2. **Set it up while you are safe.** Add at least two contacts and allow SMS and location. Everything else is optional.
3. **Open SOS check.** It shows what is missing and can send a test text.
4. **Practise.** Setup has a practice step for the volume keys that never sends anything.
5. **In danger**, tap SOS or press Volume Up five times. You have a few seconds to cancel.
6. **When you are safe**, tap *I'm safe*. Your contacts get a second text.

For a trip, start a journey or a check-in timer and choose who should know. To use the live map or keep your data for a new phone,
register in Settings.

## Technology

| | |
|---|---|
| Language | Java 11 |
| App | Android views with XML layouts, Material Components 1.12, light and dark theme |
| Android versions | From 8.0 (API 26), built for API 36 |
| Accounts and database | Firebase Authentication with email and password, Cloud Firestore |
| Web pages | Firebase Hosting, plain HTML, CSS and JavaScript: live map, password reset, account deletion |
| Location | Google Play services location |
| Maps and places | OpenStreetMap tiles and the Overpass API |
| Tests | JUnit, Robolectric, Firebase Emulator Suite, Node.js test runner |
| Build | Gradle 8.13, Android Gradle Plugin 8.13 |

There is no server of our own and no advertising or analytics library.

## Architecture

One service, `GuardService`, runs every alert, timer and share. It uses only what is on the phone, so an SOS never waits for the internet,
a login or a map.

```mermaid
flowchart LR
    subgraph start [Ways to start]
        A[SOS button, tile, widget]
        B[Volume keys<br>SafetyAccessibilityService]
        C[Own phrase<br>VoiceListener]
        D[Missed timer or journey]
    end
    subgraph phone [On the phone]
        G[GuardService]
        S[(SafetyStore)]
        L[Locator]
        M[SmsSender]
        V[LiveShare]
        Y[AccountSync]
    end
    subgraph firebase [Firebase]
        F[(Firestore)]
        U[Authentication]
        W[Web pages]
    end
    A --> G
    B --> G
    C --> G
    D --> G
    S --> G
    L --> G
    G --> M
    M -- SMS --> P[Trusted contacts]
    G -. optional .-> V
    V -- encrypted position --> F
    F --> W
    W -- live map in a browser --> P
    S <--> Y
    Y <--> F
    Y --- U
```

More: [architecture](docs/TECHNICAL_ARCHITECTURE.md) · [database](docs/DATABASE_SCHEMA.md) · [web calls](docs/API_DOCUMENTATION.md) · [design system](docs/DESIGN.md) · [introduction video](docs/INTRO_VIDEO.md)

## Project structure

```text
app/src/main/java/com/example/girlssafety
├── sos/      GuardService, SMS sending and status, volume keys, voice, widget, all alert texts
├── data/     Storage on the phone, account sync, live links, location, encrypted recordings
├── tools/    Fake call, siren, helplines, nearby help, recordings, safety guide
├── ui/       Base screen, list rows, permission requests, drawn views
└── *.java    Home, contacts, sign-in, settings, onboarding
app/src/test/ Tests that run on the computer, no phone needed
firebase/
├── email/    Prepared emails and the preview builder
├── hosting/  Live map, password reset and account deletion pages
└── test/     Tests for database rules, emails and web pages
email-templates/  Password reset email for the Firebase console, and its preview
firestore.rules   Who may read and write what
tools/intro-video/ Script that draws the introduction video
docs/             Architecture, security, release and research documents
```

## Installation and setup

**Only want to try the app?** Get the APK from the [release page](https://github.com/ayush-ranjan9135/GirlSafety-SOS/releases/tag/v3.0-test)
and read the notes there first.

**To build it** you need Android Studio, JDK 17 or newer and Android SDK 36.

```bash
git clone https://github.com/ayush-ranjan9135/GirlSafety-SOS.git
cd GirlSafety-SOS
./gradlew assembleDebug        # on Windows: .\gradlew.bat assembleDebug
```

The app is then in `app/build/outputs/apk/debug/`. `assembleDownload` builds the version for sharing outside Google Play, without the accessibility service. Or open the folder in Android Studio and press Run. Use a real phone for SMS and GPS,
and tell your contacts before you test.

```bash
./gradlew testDebugUnitTest                  # app tests
./gradlew lintDebug                          # static checks
node --test firebase/test/email.test.mjs     # emails and reset page
firebase emulators:exec --project demo-girls "node --test firebase/test/backend.test.mjs"   # database rules
```

The last one needs Node.js, Java and the [Firebase CLI](https://firebase.google.com/docs/cli). It never touches the live project.

## Configuration

The app uses no environment variables, so there is no `.env` file. Two files matter:

| File | In Git | Purpose |
|---|---|---|
| `app/google-services.json` | Yes | Tells the app which Firebase project to use. It holds public identifiers, not passwords; the database rules protect the data. **For your own copy, replace it** with the file of your own Firebase project |
| `keystore.properties` | **Never** | Signing key for store builds. Copy [`keystore.properties.example`](keystore.properties.example) and fill it in |

Setting up your own backend takes about four steps: [Firebase setup](docs/FIREBASE_SETUP.md). Store builds: [Play release](docs/PLAY_RELEASE.md).

## Security and privacy

- **Accounts are separated by the database rules**, not only by the app. Tests with two accounts check this.
- **Passwords** are handled only by Firebase. Reset links work once and expire, and the app gives the same answer whether or not an
  address has an account.
- **Live maps are end-to-end encrypted.** The key is in the part of the link that browsers never send. Links end by themselves within 25 hours
  and can be stopped at any time. Whoever has the link can watch.
- **Location is used only for something you started**: an alert, timer, journey, share or nearby search. The app does not ask for background location.
- **Recordings** stay encrypted on the phone and are never uploaded.
- **Not requested:** contacts, call log, reading SMS, camera, storage. [Every permission explained](docs/ANDROID_PERMISSIONS.md)

SMS itself is not encrypted, and contacts and medical details rely on Android's own storage protection. These and other accepted risks are in the
[security review](docs/SECURITY_REVIEW.md). It is our own review, not an outside audit. The [privacy policy](docs/PRIVACY_POLICY.md) is still a draft.

**Found a security problem?** Please report it privately: [SECURITY.md](SECURITY.md).

## Roadmap

| State | |
|---|---|
| **Done** | SOS engine, live location, journeys, safety tools, account sync, web pages, security review |
| **In progress** | Tests on real phones and operators, Hindi and Hinglish review, privacy policy, store release |
| **Planned, not decided** | Trusted Circle. It needs push messages and a paid Firebase plan |
| **Left out on purpose** | Community reports and "safe area" maps, until somebody can moderate them every day |

More in the [roadmap](docs/PRODUCT_ROADMAP.md) and [changelog](CHANGELOG.md).

## Contributing

Bug reports, tests on different phones and corrections of the Hindi and Hinglish texts help most. Start with [CONTRIBUTING.md](CONTRIBUTING.md).

## License

This project has **no license yet**. The code is public to read, but all rights stay with the author; please ask before you reuse it. The Poppins font
is included under the [SIL Open Font License](app/src/main/assets/licenses/Poppins-OFL.txt). Map data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright).

## Contact

**Ayush Ranjan** · [Email](mailto:ayushranjan9531@gmail.com) · [Portfolio](https://alpha-portfolio-five.vercel.app/) · [LinkedIn](https://www.linkedin.com/in/ayush-ranjan-9135d3/) · [GitHub](https://github.com/ayush-ranjan9135)

Questions and ideas: [open an issue](https://github.com/ayush-ranjan9135/GirlSafety-SOS/issues). Please do not post phone numbers or places there.
**In danger, call your local emergency number. In India: 112.**
