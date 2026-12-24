# 🚨 GirlSafety-SOS — Empowering Women's Safety 🛡️

<p align="center">
  <img src="https://img.shields.io/badge/Android-33D47E?style=for-the-badge&logo=android&logoColor=white" />
  <img src="https://img.shields.io/badge/Java-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" />
  <img src="https://img.shields.io/badge/Firebase-FFCA28?style=for-the-badge&logo=firebase&logoColor=black" />
  <img src="https://img.shields.io/badge/Status-Active-brightgreen?style=for-the-badge" />
</p>

**Girls Safety** is an Android app that texts your location to people you trust when you need help. It works without internet and without an account.

---

## What it does

- **SOS**: one tap, a countdown you can cancel, then an SMS with your location to every trusted contact. The screen shows what the network reported for each person and retries failed texts.
- **Volume key SOS**: five presses of Volume Up, less than 2 seconds apart, in any app or on the lock screen, even if the app was closed. Sent after 3 seconds you can cancel in (adjustable, can be 0). Optional, uses an accessibility service.
- **See the presses count**: five dots on Home fill as you press. Setup has a practice step that never sends anything.
- **What is happening**: during an SOS, one tap tells contacts you are being followed, attacked and so on. You can also add your own words to every SOS.
- **SOS history** on the phone.
- **Quick Settings tile and app shortcut** to start an SOS from outside the app.
- **Check-in timer**: if you do not check in, your contacts get an SOS with your location and plan. Can be paused, extended or cancelled.
- **Journey**: say where you are going and when you arrive. If you do not confirm, your contacts get a text that your arrival is not confirmed, with your latest location. It is not an SOS unless you choose that.
- **Location sharing** by SMS for a set time, with the people you choose. Contacts need no app and no internet.
- **Live map link** (optional, needs an account): opens in any browser and moves with you until you stop. In an SOS, contacts can press "I have seen this" and you see who did. Off for SOS until you turn it on.
- **Voice SOS** (optional, Android 12+): say your own phrase while the app is open or a timer or journey runs. Works offline; nothing is recorded.
- **Sound recording** that you start yourself: encrypted, kept on this phone, never uploaded.
- **Home screen widget** with an SOS button and the running timer, journey or share.
- **Low battery text** (optional) to the people following a journey, timer or share.
- **Fake call** with your own picture and ringtone, **siren, flashlight, helplines and official complaint sites (India), nearby help, safety guide.**
- **SOS check**: shows whether contacts, permissions and location are ready, and sends a test text.
- **English, Hindi and Hinglish**, light and dark theme, and a "Less motion" switch.

An account is optional. It saves contacts, profile, settings and SOS history to Firebase and brings them back after signing in. Signing out removes them from the phone. Alerts always use the copy on the phone, so an SOS never waits for the internet.

## What it cannot do

- It does not contact the police.
- It needs a SIM that can send SMS, and mobile signal. Operator charges apply.
- Volume key SOS does not work while the screen is fully off: Android does not pass the keys on. Press the power button first, then Volume Up five times. There is no need to unlock.
- After a restart, unlock the phone once before volume key SOS works.
- The live map needs internet on both phones. Location texts do not.

## Permissions

| Permission | Why |
|---|---|
| `SEND_SMS` | Alerts, location shares and test texts |
| Location (while in use) | Position in alerts, and nearby help |
| Notifications | Shows a running SOS, asks "Are you safe?" |
| Foreground service (location) | Keeps an SOS, timer or share running |
| Accessibility service (optional) | Counts Volume Up presses in other apps |

Not requested: contacts, call, storage, SMS reading, background location.

## Code map

```text
app/src/main/java/com/example/girlssafety
├── sos/     GuardService runs every alert, timer and share; SmsSender tracks delivery; AlertMessages holds all wording
├── data/    SafetyStore (on the phone), AccountSync and AccountMerge (Firestore), Locator
├── tools/   Fake call, siren, helplines, nearby, guide
├── ui/      BaseActivity, list rows, permission requests, readiness checks
└── *.java   Home, contacts, sign-in, settings, onboarding
```

## Build

1. Open in Android Studio with JDK 17 or newer. Android SDK 36 is required.
2. Put your Firebase `google-services.json` in `app/`.
3. Set up the backend: see [Firebase setup](docs/FIREBASE_SETUP.md).
4. Run:

```bash
./gradlew assembleDebug        # debug app
./gradlew testDebugUnitTest    # unit, SOS flow and screen tests, no phone needed
./gradlew lintDebug            # static checks
./gradlew bundleRelease        # store build, see docs/PLAY_RELEASE.md
```

Test SMS and location on a real phone.

## Documents

- [Firebase setup: rules, reset page, reset email](docs/FIREBASE_SETUP.md)
- [Play release checklist](docs/PLAY_RELEASE.md)
- [Privacy policy draft](docs/PRIVACY_POLICY.md) and [terms draft](docs/TERMS.md)
- [Feature status](docs/FEATURE_STATUS.md) and [roadmap](docs/PRODUCT_ROADMAP.md)
- [Audit](docs/PROJECT_AUDIT.md), [architecture](docs/TECHNICAL_ARCHITECTURE.md), [database](docs/DATABASE_SCHEMA.md), [API](docs/API_DOCUMENTATION.md)
- [Security review](docs/SECURITY_REVIEW.md), [permissions](docs/ANDROID_PERMISSIONS.md), [test report](docs/TESTING_REPORT.md)
- [Research](docs/RESEARCH.md)
- [Design system](docs/DESIGN.md)

---

## 👨‍💻 Author & Connect with me
**Ayush Ranjan**

<p align="left">
  <a href="mailto:ayushranjan9531@gmail.com"><img src="https://img.shields.io/badge/Email-D14836?style=for-the-badge&logo=gmail&logoColor=white" alt="Email" /></a>
  <a href="https://alpha-portfolio-five.vercel.app/"><img src="https://img.shields.io/badge/Portfolio-000000?style=for-the-badge&logo=about.me&logoColor=white" alt="Portfolio" /></a>
  <a href="https://www.linkedin.com/in/ayush-ranjan-9135d3/"><img src="https://img.shields.io/badge/LinkedIn-0077B5?style=for-the-badge&logo=linkedin&logoColor=white" alt="LinkedIn" /></a>
  <a href="https://github.com/ayush-ranjan9135"><img src="https://img.shields.io/badge/GitHub-181717?style=for-the-badge&logo=github&logoColor=white" alt="GitHub" /></a>
  <a href="https://www.instagram.com/ayush.__.srivastava?igsh=dW1zdHFjcTZnenV2"><img src="https://img.shields.io/badge/Instagram-E4405F?style=for-the-badge&logo=instagram&logoColor=white" alt="Instagram" /></a>
  <a href="https://www.facebook.com/share/1AhB4q1WeW/"><img src="https://img.shields.io/badge/Facebook-1877F2?style=for-the-badge&logo=facebook&logoColor=white" alt="Facebook" /></a>
</p>

---

<p align="center">
  ⭐ If you find this project useful, please consider giving it a star on GitHub!
</p>
