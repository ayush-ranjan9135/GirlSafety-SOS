// Builds every Girls Safety email from one layout: node firebase/email/build.mjs
// Only password-reset.html is sent today, by Firebase. The files in prepared/ have no sender yet. See docs/EMAIL_DESIGN.md.
import { mkdirSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

export const SITE = 'https://girls-safety-sos.web.app';
/** The public address from README.md. */
export const SUPPORT = 'ayushranjan9531@gmail.com';

// The app's own colors, see app/src/main/res/values/colors.xml and values-night/colors.xml.
export const COLORS = {
  header: '#0A2A32', logo: '#0F5A60', window: '#2F5A63', lamp: '#FFCF7A',
  light: { page: '#F3F7F7', card: '#FFFFFF', text: '#122022', soft: '#4A5C5E', line: '#D3DFDF', button: '#0F5A60', onButton: '#FFFFFF', link: '#0F5A60', note: '#E6F1F1' },
  dark: { page: '#0A1416', card: '#142022', text: '#E3EDED', soft: '#A9BCBD', line: '#2C3B3D', button: '#8ED3D3', onButton: '#00363A', link: '#8ED3D3', note: '#1D2E30' },
};
const HEADING = "Poppins,'Segoe UI',Helvetica,Arial,sans-serif";
const BODY = "'Segoe UI',Roboto,Helvetica,Arial,sans-serif";
const L = COLORS.light;
const D = COLORS.dark;

// Gmail ignores this block for some accounts and always ignores dark mode, so it only improves what is already inline.
const STYLE = `<style>
@media (max-width:480px){.pad{padding-left:24px!important;padding-right:24px!important}.title{font-size:25px!important;line-height:32px!important}}
@media (prefers-color-scheme:dark){.page{background-color:${D.page}!important}.card{background-color:${D.card}!important}.text{color:${D.text}!important}.soft{color:${D.soft}!important}.note{background-color:${D.note}!important}.line{border-color:${D.line}!important}.button{background-color:${D.button}!important}.button a{color:${D.onButton}!important}.link{color:${D.link}!important}}
</style>`;

const table = (inner, attributes = '') =>
  `<table role="presentation" cellpadding="0" cellspacing="0" border="0"${attributes}>${inner}</table>`;

/** A street of windows with one light on, as on the app's home screen. Cells, not a picture, so it shows with images blocked. */
const windows = table('<tr>' + [0, 0, 1, 0].map(lit =>
  `<td width="10" height="14" bgcolor="${lit ? COLORS.lamp : COLORS.window}" style="width:10px;height:14px;background-color:${lit ? COLORS.lamp : COLORS.window};border-radius:2px;font-size:0;line-height:0;">&nbsp;</td>`)
  .join('<td width="6" style="width:6px;font-size:0;line-height:0;">&nbsp;</td>') + '</tr>', ' aria-hidden="true"');

const paragraph = text => `<p class="soft" style="margin:0 0 16px;color:${L.soft};">${text}</p>`;

export const link = (href, text) => `<a class="link" href="${href}" style="color:${L.link};font-weight:600;text-decoration:underline;">${text}</a>`;

// The cell carries the color and, for Outlook, the padding. Everywhere else the whole button is the link.
const button = ({ href, text }) => table(`<tr>
<td class="button" align="center" bgcolor="${L.button}" style="background-color:${L.button};border-radius:16px;mso-padding-alt:16px 40px;">
<a href="${href}" style="display:inline-block;padding:16px 40px;font-family:${HEADING};font-size:16px;line-height:24px;font-weight:600;color:${L.onButton};text-decoration:none;">${text}</a>
</td></tr>`, ' style="margin:28px 0;"');

const facts = rows => rows ? table(rows.map(([name, value]) =>
  `<tr><td class="soft" style="padding:6px 24px 6px 0;color:${L.soft};">${name}</td><td class="text" style="padding:6px 0;color:${L.text};font-weight:600;">${value}</td></tr>`).join(''),
  ' style="margin:4px 0 20px;"') : '';

const note = ({ title, text }) => table(`<tr><td class="note text" bgcolor="${L.note}" style="background-color:${L.note};border-radius:16px;padding:18px 20px;font-size:15px;line-height:23px;color:${L.text};">
<strong>${title}</strong><br>${text}</td></tr>`, ' width="100%" style="margin-top:28px;"');

/**
 * @param mail subject, preview (shown in the inbox list), title, greeting, body (paragraphs), facts (name and value pairs),
 *             cta ({href, text}), after (paragraphs below the button), note ({title, text}), reason (why the person gets it)
 */
export function render(mail) {
  return `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="color-scheme" content="light dark">
<meta name="supported-color-schemes" content="light dark">
<title>${mail.subject}</title>
${STYLE}
</head>
<body class="page" style="margin:0;padding:0;background-color:${L.page};">
<div style="display:none;max-height:0;overflow:hidden;mso-hide:all;">${mail.preview}</div>
${table(`<tr><td align="center" style="padding:32px 12px;">
${table(`<tr><td class="pad" bgcolor="${COLORS.header}" style="background-color:${COLORS.header};border-radius:24px 24px 0 0;padding:22px 40px;">
${table(`<tr>
<td width="44"><img src="${SITE}/logo.png" width="44" height="44" alt="" style="display:block;border:0;border-radius:12px;background-color:${COLORS.logo};"></td>
<td style="padding-left:14px;font-family:${HEADING};font-size:19px;line-height:26px;font-weight:600;color:#FFFFFF;">Girls Safety</td>
<td align="right">${windows}</td>
</tr>`, ' width="100%"')}
</td></tr>
<tr><td class="card pad" bgcolor="${L.card}" style="background-color:${L.card};padding:40px 40px 36px;font-family:${BODY};font-size:16px;line-height:25px;color:${L.soft};">
<h1 class="text title" style="margin:0 0 20px;font-family:${HEADING};font-size:28px;line-height:36px;font-weight:600;color:${L.text};">${mail.title}</h1>
<p class="text" style="margin:0 0 12px;color:${L.text};">${mail.greeting}</p>
${mail.body.map(paragraph).join('\n')}
${facts(mail.facts)}${mail.cta ? button(mail.cta) : ''}
${(mail.after || []).map(paragraph).join('\n')}
${note(mail.note)}
<p class="text" style="margin:28px 0 0;color:${L.text};">Take care,<br>The Girls Safety Team</p>
</td></tr>
<tr><td class="card line soft pad" bgcolor="${L.card}" style="background-color:${L.card};border-top:1px solid ${L.line};border-radius:0 0 24px 24px;padding:22px 40px 28px;font-family:${BODY};font-size:13px;line-height:20px;color:${L.soft};">
Need help? Write to ${link(`mailto:${SUPPORT}`, SUPPORT)}. Please do not forward this email or send us its link.<br><br>${mail.reason}
</td></tr>`, ' width="100%" style="max-width:600px;"')}
</td></tr>`, ` class="page" width="100%" bgcolor="${L.page}" style="background-color:${L.page};"`)}
</body>
</html>
`;
}

// %...% is filled in by Firebase. {{...}} has to be filled in, HTML-escaped, by whatever sends the prepared emails one day.
const NAMED = 'Hello {{name}}';
export const EMAILS = {
  'password-reset': {
    subject: 'Reset your Girls Safety password',
    preview: 'Choose a new password with the secure link inside. It works once and expires.',
    title: 'Reset your password',
    // No comma: people without a saved name would otherwise read "Hello ,".
    greeting: 'Hello %DISPLAY_NAME%',
    body: ['We received a request to reset the password for your Girls Safety account. Use the button below to choose a new one.'],
    cta: { href: '%LINK%', text: 'Reset Password' },
    after: [
      'For your security, this link expires after a limited time and can be used only once. If it no longer works, ask for a new one in the app: Sign in, then Forgot password.',
      `Button not working? ${link('%LINK%', 'Open the secure reset page')}.`,
    ],
    note: { title: 'Didn’t request this?', text: 'You can safely ignore this email. Your password stays the same. Never share this email: anyone with the link can change your password.' },
    reason: 'This is an automatic security email for the Girls Safety account %EMAIL%.',
  },
  'prepared/verify-email': {
    subject: 'Confirm your Girls Safety email address',
    preview: 'One tap confirms that this address is yours.',
    title: 'Confirm your email address',
    greeting: NAMED,
    body: ['Please confirm that this address belongs to you. We need it to help you back into your account if you forget your password.'],
    cta: { href: '{{link}}', text: 'Confirm Email' },
    after: [`Button not working? ${link('{{link}}', 'Open the confirmation page')}.`],
    note: { title: 'Didn’t create an account?', text: 'You can safely ignore this email.' },
    reason: 'You get this email because someone used {{email}} for a Girls Safety account.',
  },
  'prepared/welcome': {
    subject: 'Welcome to Girls Safety',
    preview: 'Three short steps before you rely on the app.',
    title: 'Welcome to Girls Safety',
    greeting: NAMED,
    body: [
      'Your account is ready. Three steps to do now, while everything is calm:',
      '<strong>1.</strong> Add at least two people you trust, and tell them about it.<br><strong>2.</strong> Open the SOS check and allow SMS and location.<br><strong>3.</strong> Send a test text, so everyone knows what an alert looks like.',
    ],
    note: { title: 'Good to know', text: 'Girls Safety texts the people you choose. It does not contact the police. In danger, call your local emergency number.' },
    reason: 'You get this email because {{email}} was used to create a Girls Safety account.',
  },
  'prepared/password-changed': {
    subject: 'Your Girls Safety password was changed',
    preview: 'If this was you, there is nothing to do.',
    title: 'Your password was changed',
    greeting: NAMED,
    body: ['The password for your Girls Safety account was changed. If this was you, there is nothing to do.'],
    facts: [['When', '{{time}}']],
    note: { title: 'Wasn’t you?', text: 'Open the app, choose Sign in, then Forgot password, and set a new password now. Use one that you use nowhere else.' },
    reason: 'This is an automatic security email for the Girls Safety account {{email}}.',
  },
  'prepared/new-sign-in': {
    subject: 'New sign-in to your Girls Safety account',
    preview: 'Check that this was you.',
    title: 'New sign-in to your account',
    greeting: NAMED,
    body: ['Someone signed in to your Girls Safety account on a phone we have not seen before.'],
    facts: [['When', '{{time}}'], ['Phone', '{{device}}']],
    note: { title: 'Wasn’t you?', text: 'Open the app, choose Sign in, then Forgot password, and set a new password. That signs out other phones.' },
    reason: 'This is an automatic security email for the Girls Safety account {{email}}.',
  },
  'prepared/contact-invitation': {
    subject: '{{sender}} chose you as a trusted contact',
    preview: 'What it means, and what to do if you get an alert.',
    title: '{{sender}} trusts you to help',
    greeting: NAMED,
    body: [
      '{{sender}} added you as a trusted contact in Girls Safety. If they need help, you get a text message with their location. You do not need the app or an account.',
      '<strong>If you get an alert:</strong> call {{sender}} first. If you cannot reach them and believe they are in danger, call your local emergency number.',
    ],
    note: { title: 'Don’t know {{sender}}?', text: 'You can safely ignore this email.' },
    reason: 'You get this email once, because {{sender}} asked us to tell you.',
  },
  'prepared/account-notice': {
    subject: '{{title}}',
    preview: '{{summary}}',
    title: '{{title}}',
    greeting: NAMED,
    body: ['{{message}}'],
    note: { title: 'Is this email real?', text: 'We never ask for your password, a code or money by email. If you are unsure, open the app instead of a link.' },
    reason: 'You get this email because it affects your Girls Safety account {{email}}.',
  },
};

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  mkdirSync(new URL('prepared/', import.meta.url), { recursive: true });
  for (const [name, mail] of Object.entries(EMAILS)) {
    writeFileSync(new URL(name + '.html', import.meta.url), render(mail));
    console.log(name + '.html');
  }
}
