# Password reset email: research

24 December 2026. **70 email templates** from 42 public repositories, downloaded and read as source code, plus 11 pages of official guidance.

## How far this goes

- Every row links to the file that was read. Links follow each project's newest version, so a file can change or move.
- Rows marked "community recreation" are copies made by the React Email project. They are not official files of those companies.
- Google, Apple, Microsoft, GitHub, Airbnb, Shopify, Figma, Canva, Atlassian, Cloudflare and Firebase do not publish the source of
  their account emails, as far as we found. **Their real emails were not inspected.** Only guidance pages of some of them were read.
- Templates were read as code, not opened in an inbox. The yes marks come from a text search plus reading. Some projects keep their
  texts in other files, so an empty field means "not found in this file".
- No design or text was copied.

## What we found

| Pattern | Templates |
|---|---|
| Button or styled call to action found | 32 of 70 |
| Tells what to do if you did not ask | 39 |
| Says that or when the link or code expires | 19 |
| Second way if the button fails | 10 |
| Preview text for the inbox list | 31 |
| Own dark mode colors | 4 |

The usual width is 600 to 640 px. The best ones have one title, one action and one short safety note.

## What it changed in our email

| Finding | Our decision |
|---|---|
| Servers put the real expiry into the text (Grafana, Keycloak, authentik, Ory) | Firebase does not publish how long its links work. We say "expires after a limited time" and removed "one hour" from the email, web page and app |
| Postmark warns that a reply gives support staff the reset link | "Reply to this email" is gone. The footer asks people to write a new email and not to send the link |
| Dropbox asks people not to forward the email | Kept in the safety note |
| Gmail ignores dark mode rules, and removes style blocks for non-Google accounts in its phone app | Everything important is inline. Dark colors are an extra for Apple Mail and others |
| Strapi and Gitea show the raw address | We show a named link: "Open the secure reset page" |
| Devise and React Email say when the password changes and when not | "Your password stays the same" |
| Outline says where to get a new link | We name the way in the app: Sign in, then Forgot password |
| Foundation's template has an unsubscribe line | Left out: nobody can unsubscribe from a reset they asked for |
| Few templates carry a recognisable brand element without a picture | A row of windows with one light on, from the app's home screen, made of table cells |

## Guidance read

| Page | Used for |
|---|---|
| [Firebase: customize emails](https://firebase.google.com/docs/auth/customize-auth-emails) | Placeholders; only the reset email has an editable text |
| [Firebase: limits](https://firebase.google.com/docs/auth/limits) | 150 reset emails a day on the free plan |
| [Google: email sender guidelines](https://support.google.com/mail/answer/81126) | SPF, DKIM, DMARC |
| [Yahoo: sender best practices](https://senders.yahooinc.com/best-practices/) | DMARC for every sending domain |
| [Gmail: supported CSS](https://developers.google.com/workspace/gmail/design/css) | Inline styles, no dark mode rules |
| [OWASP: forgot password](https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html) | Same answer for known and unknown addresses, single use, expiry, rate limits |
| [Postmark: reset email guide](https://postmarkapp.com/guides/password-reset-email-best-practices) | No replies with the link inside |
| [W3C: contrast](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html) | At least 4.5:1, checked by a test |
| [W3C: target size](https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html) | Button is 56 px high, 24 is the minimum |
| [GitHub: resetting a password](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/updating-your-github-access-credentials) | States a limit of 3 hours and points to the spam folder |
| [Supabase: email templates](https://supabase.com/docs/guides/auth/auth-email-templates) | Short standard wording |

## The 70 templates

| # | Template | Button | Expiry | "Not you?" | Fallback | What we took from it |
|---|---|---|---|---|---|---|
| 1 | [Dropbox (community recreation)](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/Community/reset-password/dropbox-reset-password.tsx) | yes |  | yes |  | One message, one button; asks people not to forward the email |
| 2 | [Twitch (community recreation)](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/Community/reset-password/twitch-reset-password.tsx) |  |  |  |  | After a change: says what to do if it was not you |
| 3 | [AWS (community recreation)](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/Community/magic-links/aws-verify-email.tsx) |  | yes | yes |  | States what the company will never ask for by email |
| 4 | [Linear (community recreation)](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/Community/magic-links/linear-login-code.tsx) | yes | yes |  |  | Very little text; states how long the link works |
| 5 | [Notion (community recreation)](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/Community/magic-links/notion-magic-link.tsx) |  |  | yes | yes | Link first, code as second way in |
| 6 | [Plaid (community recreation)](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/Community/magic-links/plaid-verify-identity.tsx) |  |  | yes |  | Narrow card, one code, one support address |
| 7 | [Raycast (community recreation)](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/Community/magic-links/raycast-magic-link.tsx) |  |  | yes |  | Casual tone; too playful for a safety product |
| 8 | [Slack (community recreation)](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/Community/magic-links/slack-confirm.tsx) |  |  | yes |  | Calm "nothing to worry about" wording |
| 9 | [Vercel (community recreation)](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/Community/notifications/vercel-invite-user.tsx) | yes |  | yes | yes | Says who the email was meant for |
| 10 | [Yelp (community recreation)](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/Community/notifications/yelp-recent-login.tsx) | yes |  |  |  | Time, device and place in short rows |
| 11 | [Netlify (community recreation)](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/Community/welcome/netlify-welcome.tsx) | yes |  |  |  | Numbered first steps after signing up |
| 12 | [Stripe (community recreation)](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/Community/welcome/stripe-welcome.tsx) | yes |  |  |  | Plain card on a soft page color |
| 13 | [React Email Barebone](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/01-Barebone/password-reset.tsx) | yes |  | yes |  | Says that the password stays the same until the link is used |
| 14 | [React Email Matte](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/02-Matte/password-reset.tsx) | yes |  | yes |  | Large title, one button, quiet footer |
| 15 | [React Email Protocol](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/03-Protocol/password-reset.tsx) | yes |  | yes |  | Safety note comes before the button |
| 16 | [React Email Arcane](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/04-Arcane/password-reset.tsx) |  |  | yes |  | Text link with an arrow instead of a button |
| 17 | [React Email Studio](https://github.com/resend/react-email/blob/HEAD/apps/demo/emails/05-Studio/password-reset.tsx) | yes |  | yes |  | Brand voice in one sentence only |
| 18 | [Supabase UI library](https://github.com/supabase/supabase/blob/HEAD/apps/ui-library/supabase/templates/recovery.html) |  |  |  |  | Three lines; no safety note |
| 19 | [Supabase magic link](https://github.com/supabase/supabase/blob/HEAD/examples/edge-functions/supabase/functions/auth-hook-react-email-resend/_templates/magic-link.tsx) |  |  | yes | yes | Link plus code to copy |
| 20 | [Cal.com](https://github.com/calcom/cal.com/blob/HEAD/packages/emails/src/templates/ForgotPasswordEmail.tsx) | yes |  |  |  | Greets by name, texts come from translation files |
| 21 | [GitLab](https://github.com/gitlabhq/gitlabhq/blob/HEAD/app/views/devise/mailer/reset_password_instructions.html.haml) |  |  | yes |  | "Someone, hopefully you" explains the cause honestly |
| 22 | [GitLab password changed](https://github.com/gitlabhq/gitlabhq/blob/HEAD/app/views/devise/mailer/password_change.html.haml) |  |  | yes |  | Names the next step if it was not you |
| 23 | [Ghost](https://github.com/TryGhost/Ghost/blob/HEAD/ghost/core/server/lib/mail/templates/raw/reset-password.html) |  |  | yes |  | Names the exact site the request came from |
| 24 | [Mastodon](https://github.com/mastodon/mastodon/blob/HEAD/app/views/user_mailer/reset_password_instructions.html.haml) |  |  |  |  | Picture and title in a branded header block |
| 25 | [Bitwarden verify email](https://github.com/bitwarden/server/blob/HEAD/src/Core/MailTemplates/Handlebars/Auth/VerifyEmail.html.hbs) |  |  | yes |  | Shared layout, content of two sentences |
| 26 | [Bitwarden emergency access](https://github.com/bitwarden/server/blob/HEAD/src/Core/MailTemplates/Handlebars/Auth/EmergencyAccessInvited.html.hbs) |  |  | yes |  | Closest to our contact invitation: role explained in one line |
| 27 | [Sentry recover account](https://github.com/getsentry/sentry/blob/HEAD/src/sentry/templates/sentry/emails/recover_account.html) | yes | yes | yes |  | Names the account and the expiry |
| 28 | [Sentry password changed](https://github.com/getsentry/sentry/blob/HEAD/src/sentry/templates/sentry/emails/password-changed.html) |  |  |  |  | One sentence on a shared security layout |
| 29 | [Mattermost](https://github.com/mattermost/mattermost/blob/HEAD/server/templates/reset_body.html) | yes |  |  |  | Title, subtitle, button, info: clear order; support block |
| 30 | [Zulip](https://github.com/zulip/zulip/blob/HEAD/templates/zerver/emails/password_reset.html) | yes |  | yes |  | Shows which account and which server |
| 31 | [Zulip new login](https://github.com/zulip/zulip/blob/HEAD/templates/zerver/emails/notify_new_login.html) |  |  |  |  | Facts first, then what to do |
| 32 | [Plausible](https://github.com/plausible/analytics/blob/HEAD/lib/plausible_web/templates/email/password_reset_email.html.heex) |  | yes | yes |  | What happens after the link expires is explained |
| 33 | [Outline sign-in](https://github.com/outline/outline/blob/HEAD/server/emails/templates/SigninEmail.tsx) | yes | yes |  |  | Tells where to get a new link after expiry |
| 34 | [Documenso](https://github.com/documenso/documenso/blob/HEAD/packages/email/template-components/template-forgot-password.tsx) | yes |  |  |  | Friendly one-liner, one button |
| 35 | [Documenso password changed](https://github.com/documenso/documenso/blob/HEAD/packages/email/template-components/template-reset-password.tsx) | yes |  |  |  | Same layout as the reset email |
| 36 | [Dub](https://github.com/dubinc/dub/blob/HEAD/packages/email/src/templates/reset-password-link.tsx) |  |  |  | yes | Button plus the full address as text |
| 37 | [Dub password updated](https://github.com/dubinc/dub/blob/HEAD/packages/email/src/templates/password-updated.tsx) |  |  | yes |  | Clear warning, contact at once |
| 38 | [PostHog](https://github.com/PostHog/posthog/blob/HEAD/posthog/templates/email/password_reset.html) | yes |  |  | yes | Mentions other ways to sign in |
| 39 | [PostHog login notification](https://github.com/PostHog/posthog/blob/HEAD/posthog/templates/email/login_notification.html) |  |  |  |  | Time, place and browser in rows |
| 40 | [Grafana](https://github.com/grafana/grafana/blob/HEAD/public/emails/reset_password.html) |  | yes |  | yes | Expiry comes from the server setting, not from fixed text |
| 41 | [authentik](https://github.com/goauthentik/authentik/blob/HEAD/authentik/stages/email/templates/email/password_reset.html) | yes | yes | yes |  | Expiry calculated for each email |
| 42 | [Ory Kratos](https://github.com/ory/kratos/blob/HEAD/courier/template/courier/builtin/templates/recovery/valid/email.body.gotmpl) |  | yes | yes |  | Shortest of all; "do nothing" as advice |
| 43 | [Keycloak](https://github.com/keycloak/keycloak/blob/HEAD/themes/src/main/resources/theme/base/email/html/password-reset.ftl) |  | yes |  |  | Expiry is a variable |
| 44 | [Postmark](https://github.com/activecampaign/postmark-templates/blob/HEAD/templates-inlined/basic/password-reset/content.html) | yes | yes | yes | yes | Most complete: preview text, button, expiry, note, fallback, dark mode |
| 45 | [Postmark reset help](https://github.com/activecampaign/postmark-templates/blob/HEAD/templates-inlined/basic/password-reset-help/content.html) | yes |  | yes | yes | For addresses without an account |
| 46 | [Formbricks](https://github.com/formbricks/formbricks/blob/HEAD/packages/email/emails/auth/forgot-password-email.tsx) | yes | yes | yes |  | Expiry in minutes as a variable |
| 47 | [Chatwoot](https://github.com/chatwoot/chatwoot/blob/HEAD/app/views/devise/mailer/reset_password_instructions.html.erb) |  |  | yes |  | Plain text style, no brand |
| 48 | [Chatwoot new device](https://github.com/chatwoot/chatwoot/blob/HEAD/enterprise/app/views/enterprise/device_verification_mailer/new_device.liquid) |  |  |  |  | Label, title, facts table |
| 49 | [Plane](https://github.com/makeplane/plane/blob/HEAD/apps/api/templates/emails/auth/forgot_password.html) |  |  | yes | yes | Button, fallback and the address it was sent to |
| 50 | [Twenty](https://github.com/twentyhq/twenty/blob/HEAD/packages/twenty-emails/src/emails/password-reset-link.email.tsx) | yes | yes |  |  | Expiry as a variable |
| 51 | [Twenty password updated](https://github.com/twentyhq/twenty/blob/HEAD/packages/twenty-emails/src/emails/password-update-notify.email.tsx) | yes |  | yes |  | Date and account named |
| 52 | [n8n](https://github.com/n8n-io/n8n/blob/HEAD/packages/cli/src/user-management/email/templates/password-reset-requested.mjml) | yes | yes | yes |  | Domain, expiry and "will not be changed" |
| 53 | [Gitea](https://github.com/go-gitea/gitea/blob/HEAD/templates/mail/user/auth/reset_passwd.tmpl) |  | yes |  |  | Raw address as the only way |
| 54 | [Directus](https://github.com/directus/directus/blob/HEAD/api/src/services/mail/templates/password-reset.liquid) | yes | yes | yes |  | Expiry marked as important |
| 55 | [Strapi](https://github.com/strapi/strapi/blob/HEAD/packages/core/admin/server/src/config/email-templates/forgot-password.ts) |  |  |  |  | No brand, raw address in the text |
| 56 | [NocoDB](https://github.com/nocodb/nocodb/blob/HEAD/packages/nocodb/src/services/mail/templates/password-reset.tsx) | yes |  |  |  | Shows the address in question |
| 57 | [Infisical](https://github.com/Infisical/infisical/blob/HEAD/backend/src/services/smtp/emails/PasswordResetTemplate.tsx) | yes |  | yes |  | Tells that nothing happens without action |
| 58 | [Infisical new device](https://github.com/Infisical/infisical/blob/HEAD/backend/src/services/smtp/emails/NewDeviceLoginTemplate.tsx) |  |  |  |  | Facts and a support address |
| 59 | [Penpot](https://github.com/penpot/penpot/blob/HEAD/backend/resources/app/email/password-recovery/en.html) |  |  | yes |  | Bright button, short reassurance |
| 60 | [Immich welcome](https://github.com/immich-app/immich/blob/HEAD/server/src/emails/welcome.email.tsx) |  |  |  |  | Puts a password in the email: we never do that |
| 61 | [Payload example](https://github.com/payloadcms/payload/blob/HEAD/examples/email/src/email/generateForgotPasswordEmail.ts) |  |  |  |  | Builder with title, content and button, like ours |
| 62 | [Trigger.dev magic link](https://github.com/triggerdotdev/trigger.dev/blob/HEAD/internal-packages/emails/emails/magic-link.tsx) |  |  | yes |  | Two lines and a link |
| 63 | [OpenStatus magic link](https://github.com/openstatusHQ/openstatus/blob/HEAD/packages/emails/emails/dashboard-magic-link.tsx) |  | yes | yes | yes | Expiry and "only works once" together |
| 64 | [Langfuse](https://github.com/langfuse/langfuse/blob/HEAD/packages/shared/src/server/services/email/passwordReset/sendResetPasswordVerificationRequest.tsx) |  | yes | yes |  | Code instead of a link |
| 65 | [Appsmith](https://github.com/appsmithorg/appsmith/blob/HEAD/app/server/appsmith-server/src/main/resources/email/ce/forgotPasswordTemplate.html) |  | yes |  |  | Friendly and short; link valid for two days |
| 66 | [Laravel](https://github.com/laravel/framework/blob/HEAD/src/Illuminate/Auth/Notifications/ResetPassword.php) | yes | yes | yes |  | Standard sentences used by many products |
| 67 | [Devise](https://github.com/heartcombo/devise/blob/HEAD/app/views/devise/mailer/reset_password_instructions.html.erb) |  |  | yes |  | Says when the password changes and when not |
| 68 | [Foundation for Emails](https://github.com/foundation/foundation-emails/blob/HEAD/templates/password.html) | yes |  |  |  | Has an unsubscribe line, wrong for a security email |
| 69 | [Cerberus](https://github.com/TedGoas/Cerberus/blob/HEAD/cerberus-fluid.html) | yes |  |  |  | Reference for Outlook spacing and dark mode |
| 70 | [Lee Munroe template](https://github.com/leemunroe/responsive-html-email-template/blob/HEAD/email.html) | yes |  |  |  | Reference for a simple card with inline styles |
