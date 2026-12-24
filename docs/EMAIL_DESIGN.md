# Email design

All emails come from one layout in `firebase/email/build.mjs`: `node firebase/email/build.mjs` writes the HTML files. Change the texts
there, never in the HTML. `node --test firebase/test/email.test.mjs` checks them. Reasons: [research](research/PASSWORD_RESET_EMAIL_RESEARCH.md).

| Email | State |
|---|---|
| `password-reset.html` | Finished. Has to be entered in Firebase, see [setup](FIREBASE_SETUP.md#3-the-reset-email) |
| `prepared/verify-email.html` | No sender. Firebase does not allow an own text for this email |
| `prepared/welcome.html`, `password-changed.html`, `new-sign-in.html`, `contact-invitation.html`, `account-notice.html` | No sender. **The app does not send these emails** |

The prepared ones need a server of our own or Cloud Functions. Their `{{fields}}` must be HTML-escaped by whatever fills them in.

## Parts

| Part | Values |
|---|---|
| Width | At most 600 px, one column, 24 px sides on phones |
| Header | `#0A2A32`, app icon, name, a row of windows with one light on. The windows are table cells and show with images blocked |
| Title | Poppins or Segoe UI, 28 px, 25 on phones |
| Text | System font, 16 px on 25 |
| Button | `#0F5A60`, 16 px corners, 56 px high. One per email |
| Safety note | `#E6F1F1` box: what to do if it was not you |
| Footer | Contact address, reason for the email. No unsubscribe, no tracking |

Colors are the app's own. Every text pair has at least 4.5:1 contrast in both themes, checked by the test.

## Rules

- The reset link appears only as a link target, never as text.
- Say nothing we cannot prove: no fixed expiry time, no delivery promises.
- No "reply for help" in an email with a secret link: the reply would contain the link.
- One picture only, and the email must work without it. No scripts, forms or tracking parameters.
- No password, code or medical detail in an email.

## Where it was checked

| Check | Result |
|---|---|
| Chrome, 700 and 360 px, light and dark colors | Good |
| Images blocked | Good, the icon becomes a teal tile |
| Without the style block, as Gmail does for some accounts | Good, slightly wider margins on phones |
| Real Gmail, Outlook, Apple Mail | **Not done.** Outlook for Windows will show square corners |
