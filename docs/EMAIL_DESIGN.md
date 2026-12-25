# Email design

The password reset email is `email-templates/password-reset.html`, written by hand. After a change run `node firebase/email/build.mjs`: it
updates `preview.html` next to it. The prepared emails come from one layout in `firebase/email/build.mjs`; change their texts there, never in
the HTML. `node --test firebase/test/email.test.mjs` checks everything. Reasons: [research](research/PASSWORD_RESET_EMAIL_RESEARCH.md).

| Email | State |
|---|---|
| `email-templates/password-reset.html` | Finished. Has to be entered in Firebase, see [setup](PASSWORD_RESET_EMAIL_SETUP.md) |
| `prepared/verify-email.html` | No sender. Firebase does not allow an own text for this email |
| `prepared/welcome.html`, `password-changed.html`, `new-sign-in.html`, `contact-invitation.html`, `account-notice.html` | No sender. **The app does not send these emails** |

The prepared ones need a server of our own or Cloud Functions. Their `{{fields}}` must be HTML-escaped by whatever fills them in.

## Password reset email

| Part | Values |
|---|---|
| Width | At most 600 px, one column. Inline styles only, no pictures |
| Header | Diagonal teal, `#17666B` to `#0A3439`, solid `#0F5A60` where gradients do not work. Shield, name, the app's tagline |
| Card | `#152021`, the app's dark surface, in light and dark mode. Title 28 px, text 16 px on 26 |
| Button | `#86D3D2` with `#00373B` text, 56 px high, in a `#1D2E30` box |
| Footer | Name, "automated message", the contact address from the README |

## Parts of the prepared emails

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
- One picture at most, and the email must work without it. No scripts, forms or tracking parameters.
- No password, code or medical detail in an email.

## Where it was checked

Reset email: Chrome only, 700 and 360 px wide. **Not yet in a real mail program.** The table is about the prepared emails.

| Check | Result |
|---|---|
| Chrome, 700 and 360 px, light and dark colors | Good |
| Images blocked | Good, the icon becomes a teal tile |
| Without the style block, as Gmail does for some accounts | Good, slightly wider margins on phones |
| Real Gmail, Outlook, Apple Mail | **Not done.** Outlook for Windows will show square corners |
