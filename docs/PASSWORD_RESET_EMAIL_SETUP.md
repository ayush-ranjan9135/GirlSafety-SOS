# Password reset email: Firebase console steps

The design is `email-templates/password-reset.html`. To look at it, open `email-templates/preview.html` in a browser.
**The real email changes only after you save the template in Firebase.**

Steps follow the Firebase documentation as read on 25 December 2026:
[customize emails](https://firebase.google.com/docs/auth/customize-auth-emails),
[custom domain](https://firebase.google.com/docs/auth/email-custom-domain),
[limits](https://firebase.google.com/docs/auth/limits). Button names in the console can change.

> **Known block.** On 25 December 2026 Firebase refused to save any template in this project: "Email template updates are currently
> unavailable for this project." Try step 3 first. If the message is still there, send Firebase support the text in
> [FIREBASE_SETUP.md](FIREBASE_SETUP.md#3-the-reset-email). Nothing in this repository can remove the block.

## 1. Public-facing name

1. Open the [Firebase console](https://console.firebase.google.com/) and choose **girls-safety-sos**.
2. Click the gear, then **Project settings** > **General**.
3. If there is a **Public-facing name** field, click the pencil, type `Girls Safety` and save.

This name does not decide much here. Firebase fills `%APP_NAME%` from it only when Google sign-in is on, and this app uses email and password.
That is why our template and subject contain the words "Girls Safety" instead of `%APP_NAME%`.

## 2. Open the template

1. **Security** > **Authentication** > **Templates** ([direct link](https://console.firebase.google.com/project/girls-safety-sos/authentication/emails)).
2. Choose **Password reset**, then the pencil.
3. Copy the current subject and message into a text file, so that you can go back.

## 3. Fill it in

| Field | Value |
|---|---|
| Sender name | `Girls Safety` |
| Reply to | Leave empty. A reply would contain the secret link |
| Subject | `Reset your Girls Safety password` |
| Message | The whole content of `email-templates/password-reset.html`. Not `preview.html`: its links go nowhere |

1. Open `password-reset.html` in Android Studio or Notepad, not in a browser. Press Ctrl+A, Ctrl+C.
2. Click into **Message**, press Ctrl+A, Ctrl+V.
3. Check that `%LINK%` is still there twice. Firebase requires it.
4. **Save**, then open the template again and check that nothing was changed or cut.

The documentation says the message of this email can be edited, but not which HTML is kept. Only a real email shows that: do the checks below.

### Our own reset page (recommended, after the website is deployed)

In the same editor: **Customize action URL** > `https://girls-safety-sos.web.app/account/` > **Save**. It applies to every email of the
project; our page passes the other kinds on to Firebase's page. Without it, the button opens Firebase's plain page, which also works.

### The real logo instead of the shield symbol

`https://girls-safety-sos.web.app/logo.png` still showed the old pink logo on 25 December 2026, so the email uses a shield symbol.

1. Deploy the website: `firebase deploy --only hosting --project girls-safety-sos`
2. Open the address above and check that the logo is **teal**.
3. In `password-reset.html`, replace the line between `Badge: start` and `Badge: end` with:

```html
<td align="center" width="88" height="88" bgcolor="#0F5A60" style="width:88px;height:88px;background-color:#0F5A60;border:2px solid #CFE5E5;border-radius:46px;"><img src="https://girls-safety-sos.web.app/logo.png" width="88" height="88" alt="" style="display:block;border:0;border-radius:44px;"></td>
```

4. Run `node firebase/email/build.mjs` and `node --test firebase/test/email.test.mjs`, then paste the template again.

## 4. Optional: your own sender domain

Without it, the address stays `noreply@girls-safety-sos.firebaseapp.com`, with the name "Girls Safety" in front. You need a domain you own.

1. Same template, pencil, **Customize domain**, type the domain.
2. Add the TXT and CNAME records that Firebase shows at your domain provider.
   - **SPF** is a TXT record that starts with `v=spf1`. Only one is allowed per domain. If you have one, merge them.
   - **DKIM** is normally what the CNAME records are for. Copy them exactly.
   - **DMARC** is not part of Firebase's guide. Add it yourself: TXT record, name `_dmarc`, value `v=DMARC1; p=none`. Make it stricter
     (`quarantine`, later `reject`) only once your emails arrive reliably.
3. Wait up to 24 hours for "Verification complete", then click **Apply Custom Domain**.

## 5. Optional: your own mail server (SMTP)

**Templates** > **SMTP settings** > **Enable**. Fill in sender address, server host, port, user name, password and security mode (`STARTTLS` or
`SSL`), then **Save**. Type the password only there, never into code, Git or a chat.

Firebase's own service sends at most 150 reset emails a day on the free plan.

## 6. Back to the default

Open the template with the pencil. If the editor offers to reset it to the default, use that. Firebase mentions this reset but does not
describe the button. Otherwise paste the text saved in step 2, clear the sender name and save.

If you set an action URL and want Firebase's own page back: `https://girls-safety-sos.firebaseapp.com/__/auth/action`.

## 7. Check it for real

Use a test account whose inbox you can open.

- [ ] App: Sign in > Forgot password > send. The app says "Check your email"
- [ ] The email arrives. Note whether it is in the inbox or in spam
- [ ] Sender reads "Girls Safety", subject reads "Reset your Girls Safety password"
- [ ] Gmail on Android, light mode: header, text and button are easy to read
- [ ] Gmail on Android, dark mode: the same. Look at the white name on the teal header
- [ ] Gmail in a browser. If you can, also on an iPhone and in Outlook, where corners will be square
- [ ] No long web address is visible anywhere
- [ ] **Reset Password** opens the reset page. So does "Open the reset page"
- [ ] A new password can be saved, and signing in with it works
- [ ] The old password no longer works
- [ ] The same link again is refused
