# Firebase setup

The app uses the Firebase project in `app/google-services.json` (`girls-safety-sos`). It was set up on
24 December 2026 to replace `girls-safety-1ca35`, which nobody could open any more. Accounts from the old project do not exist here.

**Done:** database in Mumbai (`asia-south1`, cannot be changed), rules, email sign-in, web pages. **Open:** step 3, the reset email.
Until then it uses Firebase's plain default text and page.

## 1. Sign-in method

Firebase console > Authentication:

- **Sign-in method**: Email/Password is on.
- **Settings > User actions**: Email enumeration protection is on. Without it, Firebase itself tells anyone who asks
  whether an address has an account. The app never shows this either way.

## 2. Deploy the rules and the reset page

```bash
firebase login
firebase deploy --only firestore:rules,auth,hosting --project girls-safety-sos
```

This replaces the live rules with `firestore.rules`. Look at the current ones in the console first if another app uses
the same project.

Check: <https://girls-safety-sos.web.app/account/> opens and says "This link no longer works" (there is no code in
that address), and <https://girls-safety-sos.web.app/logo.png> shows the logo used in the email.
<https://girls-safety-sos.web.app/live/> must say "This link is incomplete". Live map links work only after this step.

<https://girls-safety-sos.web.app/delete-account/> must show the form. Try it with a test account.

Optional: Firestore > Time-to-live, collection `liveShares`, field `expiresAt`. It removes the rare leftovers of phones that
never came back online. They cannot be read after their end time either way. Check the pricing of this feature first.

## 3. The reset email

Do step 2 first, otherwise the logo and the link in the email lead nowhere.

Firebase console > Authentication > Templates > Password reset > edit:

| Field | Value |
|---|---|
| Sender name | `Girls Safety` |
| Reply-to | An address you read. The email tells people to reply for help. |
| Subject | `Reset Your Girls Safety Account Password` |
| Message | The whole content of `firebase/email/password-reset.html` |
| Customize action URL | `https://girls-safety-sos.web.app/account/` |

The action URL is shared by all Firebase emails. The page passes other kinds on to Firebase's own page.

By default the email comes from `noreply@girls-safety-sos.firebaseapp.com`, which often lands in spam. For a public
release, add your own domain (**Customize domain** on the same screen, needs DNS records) or your own mail server
(**Templates > SMTP settings**). Type the SMTP password only in the console, never in this repo.

## 4. Check it for real

1. In the app: Sign in > Forgot password, with an account whose inbox you can open.
2. Read the email in Gmail, Outlook and on a phone.
3. Open the link, save a new password and sign in with it.
4. Open the same link again: it must say that it no longer works.

## How it works

- Firebase creates the one-time code, limits how often emails can be asked for, checks the code and stores only a hash of
  the password. The code works once and expires after one hour. The app adds a one-minute pause between requests.
- `firebase/hosting/account/` is the page behind the link. It sends the code and the new password straight to Firebase.
- `emergencyContacts/{uid}` in Firestore holds one account: `userId`, `contacts` (numbers only, read by version 1),
  `people` (`id`, `name`, `phone`, `relationship`, `isPrimary`, `createdAt`, `updatedAt`), `settings`, `history` and
  `updatedAt`. Only the signed-in user with that ID can open it.

- `liveShares/` holds live map links. See [Database](DATABASE_SCHEMA.md).

## Test without the live project

Needs Node.js and Java.

```bash
# Rules, reset and account deletion page, automatic
firebase emulators:exec --project demo-girls "node --test firebase/test/backend.test.mjs"

# The app's own account and live map code against the real rules (Windows: .\\gradlew.bat)
firebase emulators:exec --only auth,firestore --project demo-girls "./gradlew testDebugUnitTest --tests *BackendTest -PfirebaseEmulator=127.0.0.1"

# The app on an Android emulator against a local backend
firebase emulators:start --project girls-safety-sos
./gradlew installDebug -PfirebaseEmulator=10.0.2.2
```

The local backend sends no emails. It prints the reset link in its output instead; open
`http://127.0.0.1:5000/account/?mode=resetPassword&oobCode=...` with the code from that link.
