// The emails and the page behind the reset link, without Firebase: node --test firebase/test/email.test.mjs
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import vm from 'node:vm';
import { COLORS, EMAILS, preview, render } from '../email/build.mjs';

const file = path => readFileSync(new URL(path, import.meta.url), 'utf8').replace(/\r\n/g, '\n');
const RESET = file('../../email-templates/password-reset.html');

function contrast(a, b) {
  const [x, y] = [a, b].map(color => [1, 3, 5].map(i => parseInt(color.slice(i, i + 2), 16) / 255)
    .map(v => v <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4)
    .reduce((sum, v, i) => sum + v * [0.2126, 0.7152, 0.0722][i], 0)).sort((m, n) => n - m);
  return (x + 0.05) / (y + 0.05);
}

test('the saved emails are what the builder makes', () => {
  for (const [name, mail] of Object.entries(EMAILS)) assert.equal(file(`../email/${name}.html`), render(mail), name);
  assert.equal(file('../../email-templates/preview.html'), preview(RESET));
});

test('the reset link is only ever a link target, never text', () => {
  const html = RESET;
  assert.equal(html.split('href="%LINK%"').length - 1, 2);
  assert.equal(html.replaceAll('href="%LINK%"', '').includes('%LINK%'), false);
});

test('only placeholders that Firebase knows are in the reset email', () => {
  const html = RESET;
  assert.deepEqual([...new Set(html.match(/%[A-Z_]+%/g))].sort(), ['%EMAIL%', '%LINK%']);
  assert.equal(html.includes('{{'), false);
});

test('no email promises an expiry time that Firebase does not publish', () => {
  for (const html of [RESET, ...Object.values(EMAILS).map(render)]) assert.doesNotMatch(html, /\b(\d+|one|an|two|three)[ -](hour|minute|day)s?\b/i);
});

test('emails use no scripts, forms, trackers or plain HTTP, and Gmail does not cut them off', () => {
  for (const [name, mail] of Object.entries(EMAILS)) {
    const html = render(mail);
    assert.doesNotMatch(html, /<script|<form|<iframe|http:\/\/|utm_/i, name);
    assert.equal((html.match(/<img/g) || []).length, 1, name);
    assert.ok(Buffer.byteLength(html) < 102_000, name);
  }
});

test('the reset email is whole, uses inline styles only and links nowhere else', () => {
  const stack = [];
  for (const [, close, tag] of RESET.replace(/<!--[\s\S]*?-->/g, '').matchAll(/<(\/?)([a-z][a-z0-9]*)\b[^>]*>/g)) {
    if (['meta', 'br', 'img'].includes(tag)) continue;
    if (close) assert.equal(stack.pop(), tag); else stack.push(tag);
  }
  assert.deepEqual(stack, []);
  assert.doesNotMatch(RESET, /<script|<style|<link|<svg|<form|<iframe|data:|http:\/\/|@import|@font-face|utm_/i);
  const targets = [...RESET.matchAll(/href="([^"]*)"/g)].map(m => m[1]).filter(to => !to.startsWith('mailto:'));
  assert.deepEqual(targets, ['%LINK%', '%LINK%']);
  assert.ok(Buffer.byteLength(RESET) < 102_000);
});

test('the reset email is readable, also where the gradient is lightest', () => {
  for (const [text, back] of [['#FFFFFF', '#17666B'], ['#CFE5E5', '#17666B'], ['#FFFFFF', '#0F5A60'], ['#CFE5E5', '#0F5A60'],
    ['#FFFFFF', '#152021'], ['#DEE8E8', '#152021'], ['#A8BABB', '#152021'], ['#86D3D2', '#152021'], ['#00373B', '#86D3D2'],
    ['#A8BABB', '#0B1314'], ['#86D3D2', '#0B1314']]) {
    assert.ok(RESET.includes(text) && RESET.includes(back));
    assert.ok(contrast(text, back) >= 4.5, `${text} on ${back}`);
  }
});

test('text is readable in both themes', () => {
  assert.ok(contrast('#FFFFFF', COLORS.header) >= 4.5);
  for (const c of [COLORS.light, COLORS.dark]) {
    for (const [text, back] of [[c.text, c.card], [c.soft, c.card], [c.link, c.card], [c.text, c.note], [c.onButton, c.button]]) {
      assert.ok(contrast(text, back) >= 4.5, `${text} on ${back}`);
    }
  }
});

/** Runs the reset page's script against a stand-in for Firebase and tells which section is shown. */
async function openPage(search, answer) {
  const elements = {};
  const element = id => elements[id] ??= { id, hidden: id !== 'checking', addEventListener(type, run) { this[type] = run; }, focus() {}, reset() {}, value: '' };
  const sections = ['checking', 'choose', 'done', 'failed'].map(element);
  const requests = [];
  const page = {
    URLSearchParams, JSON, Error, encodeURIComponent, String,
    location: { search, hostname: 'girls-safety-sos.web.app', pathname: '/account/', replace(to) { page.movedTo = to; } },
    history: { replaceState(state, title, url) { page.address = url; } },
    document: { getElementById: element, querySelector: () => null, querySelectorAll: () => sections },
    fetch: async (url, options) => {
      if (url === '/__/firebase/init.json') return { json: async () => ({ apiKey: 'key' }) };
      requests.push({ url, body: JSON.parse(options.body) });
      return answer(requests.at(-1).body);
    },
  };
  vm.runInNewContext(file('../hosting/account/reset.js'), page);
  const settle = () => new Promise(resolve => setTimeout(resolve, 20));
  await settle();
  return { page, requests, element, settle, shown: () => sections.filter(s => !s.hidden).map(s => s.id).join() };
}
const ok = body => ({ ok: true, json: async () => body });
const refused = message => ({ ok: false, json: async () => ({ error: { message } }) });
const LINK = '?mode=resetPassword&oobCode=secret-code';

test('expired, used, invalid and missing codes all end on the same page', async () => {
  for (const error of ['EXPIRED_OOB_CODE', 'INVALID_OOB_CODE', 'USER_DISABLED']) {
    assert.equal((await openPage(LINK, () => refused(error))).shown(), 'failed', error);
  }
  const missing = await openPage('?mode=resetPassword', () => assert.fail('nothing to ask'));
  assert.equal(missing.shown(), 'failed');
});

test('a good code is hidden from the address bar, sent by HTTPS only and saves the password', async () => {
  const { page, requests, element, settle, shown } = await openPage(LINK, () => ok({ email: 'a@example.com', requestType: 'PASSWORD_RESET' }));
  assert.equal(shown(), 'choose');
  assert.equal(page.address, '/account/');
  element('password').value = 'short';
  await element('form').submit({ preventDefault() {} });
  assert.equal(requests.length, 1);
  element('password').value = element('confirm').value = 'long-enough';
  await element('form').submit({ preventDefault() {} });
  await settle();
  assert.equal(shown(), 'done');
  assert.deepEqual({ ...requests[1].body }, { oobCode: 'secret-code', newPassword: 'long-enough' });
  for (const { url } of requests) assert.match(url, /^https:\/\/identitytoolkit\.googleapis\.com\/v1\/accounts:resetPassword\?key=key$/);
});

test('a code that expires while the page is open does not save anything', async () => {
  let calls = 0;
  const { element, settle, shown } = await openPage(LINK, () => calls++ ? refused('EXPIRED_OOB_CODE') : ok({ email: 'a@example.com' }));
  element('password').value = element('confirm').value = 'long-enough';
  await element('form').submit({ preventDefault() {} });
  await settle();
  assert.equal(shown(), 'failed');
});
