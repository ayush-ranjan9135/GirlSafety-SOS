# Contributing

Thank you for helping. Lives may depend on this app one day, so small, tested changes are better than large ones.

## Most useful right now

- Tests on real phones, from the list at the end of the [test report](docs/TESTING_REPORT.md)
- Corrections of the Hindi and Hinglish texts by fluent speakers
- Bug reports with phone model and Android version

The project has no license yet. Before you put time into a larger change, please open an issue so we can agree on it.

## Set up

See [installation](README.md#installation-and-setup). Test against local Firebase, never against the live project:
[how to](docs/FIREBASE_SETUP.md#test-without-the-live-project).

## Rules the code follows

1. **Nothing may delay an SOS**: no internet, login, map or animation before the texts go out.
2. **Say only what is known.** Sent is not delivered, delivered is not read, an old position shows its age.
3. **No location, sound or contact leaves the phone** without a clear choice by the user.
4. **No new permission** without a reason in [ANDROID_PERMISSIONS.md](docs/ANDROID_PERMISSIONS.md). A test checks this.
5. Every text exists in three files: `values`, `values-hi` and `values-b+hi+Latn`.
6. Red is only for emergencies. See the [design system](docs/DESIGN.md).

## Before a pull request

```bash
./gradlew testDebugUnitTest lintDebug
node --test firebase/test/email.test.mjs
```

If you changed `firestore.rules` or a web page, also run the backend tests. If you changed an email, run `node firebase/email/build.mjs` and commit
the result. Say in the pull request what you tested and what you did not.

Never commit keys, passwords, `keystore.properties`, real phone numbers or real places.
