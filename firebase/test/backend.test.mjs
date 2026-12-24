// Checks the security rules and the password reset against local emulators. Never touches the real project.
// Run from the project root: firebase emulators:exec --project demo-girls "node --test firebase/test/backend.test.mjs"
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import vm from 'node:vm';

const PROJECT = process.env.GCLOUD_PROJECT;
const AUTH = 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/';
const DOCS = `http://127.0.0.1:8080/v1/projects/${PROJECT}/databases/(default)/documents/`;
let count = 0;

async function auth(method, body) {
  const response = await fetch(AUTH + method + '?key=local', {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body),
  });
  const answer = await response.json();
  return response.ok ? answer : { error: answer.error.message };
}
const signUp = () => auth('accounts:signUp', { email: `t${Date.now()}${count++}@example.com`, password: 'old-password', returnSecureToken: true });
const value = v => typeof v === 'string' ? { stringValue: v } : Number.isInteger(v) ? { integerValue: v }
  : Array.isArray(v) ? { arrayValue: { values: v.map(value) } }
  : { mapValue: { fields: Object.fromEntries(Object.entries(v).map(([k, x]) => [k, value(x)])) } };
async function call(method, path, user, data) {
  const response = await fetch(DOCS + path, {
    method, headers: user ? { Authorization: 'Bearer ' + user.idToken } : {},
    body: data && JSON.stringify(value(data).mapValue),
  });
  return response.status;
}
const contacts = n => ({ contacts: Array.from({ length: n }, (_, i) => String(9000000000 + i)) });
async function resetCode(email) {
  const { oobCodes } = await (await fetch(`http://127.0.0.1:9099/emulator/v1/projects/${PROJECT}/oobCodes`)).json();
  return oobCodes.filter(c => c.email === email).at(-1).oobCode;
}

test('an account can save, read and delete only its own document', async () => {
  const [a, b] = [await signUp(), await signUp()];
  const mine = 'emergencyContacts/' + a.localId;
  const full = { ...contacts(5), userId: a.localId, people: [{ id: '1', name: 'Rahul', phone: '9000000000' }], settings: { name: 'A' }, history: [] };
  assert.equal(await call('PATCH', mine, a, full), 200);
  assert.equal(await call('GET', mine, a), 200);
  for (const stranger of [b, null]) {
    assert.equal(await call('GET', mine, stranger), 403);
    assert.equal(await call('PATCH', mine, stranger, contacts(1)), 403);
    assert.equal(await call('DELETE', mine, stranger), 403);
    assert.equal(await call('GET', 'emergencyContacts', stranger), 403);
  }
  assert.equal(await call('GET', 'emergencyContacts', a), 403);
  assert.equal(await call('PATCH', 'other/' + a.localId, a, contacts(1)), 403);
  assert.equal(await call('DELETE', mine, a), 200);
});

test('malformed documents are refused', async () => {
  const a = await signUp();
  const mine = 'emergencyContacts/' + a.localId;
  for (const bad of [{ contacts: 'x' }, contacts(101), { ...contacts(1), admin: 1 }, { ...contacts(1), userId: 'someone' },
    { ...contacts(1), settings: 'x' }, { ...contacts(1), history: Array(21).fill('x') }, { people: ['x'] }]) {
    assert.equal(await call('PATCH', mine, a, bad), 403, JSON.stringify(bad).slice(0, 60));
  }
});

test('a reset link changes the password once', async () => {
  const user = await signUp();
  await auth('accounts:sendOobCode', { requestType: 'PASSWORD_RESET', email: user.email });
  const oobCode = await resetCode(user.email);
  assert.equal((await auth('accounts:resetPassword', { oobCode })).email, user.email);
  assert.equal((await auth('accounts:resetPassword', { oobCode, newPassword: 'new-password' })).error, undefined);
  assert.match((await auth('accounts:resetPassword', { oobCode, newPassword: 'third-password' })).error, /INVALID_OOB_CODE/);
  assert.match((await auth('accounts:signInWithPassword', { email: user.email, password: 'old-password' })).error, /INVALID/);
  assert.equal((await auth('accounts:signInWithPassword', { email: user.email, password: 'new-password' })).error, undefined);
});

// Live map links
const shareId = () => Array.from({ length: 32 }, () => Math.floor(Math.random() * 16).toString(16)).join('');
async function commit(user, write) {
  const response = await fetch(DOCS.slice(0, -1) + ':commit', {
    method: 'POST', headers: user ? { Authorization: 'Bearer ' + user.idToken } : {}, body: JSON.stringify({ writes: [write] }),
  });
  return response.status;
}
const NAME = `projects/${PROJECT}/databases/(default)/documents/`;
const share = (user, id, owner, { minutes = 60, extra = {}, data = 'sealed' } = {}) => commit(user, {
  update: { name: NAME + 'liveShares/' + id, fields: { owner: { stringValue: owner }, data: { stringValue: data },
    expiresAt: { timestampValue: new Date(Date.now() + minutes * 60_000).toISOString() }, ...extra } },
  updateTransforms: [{ fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME' }],
});
const seen = (id, person, fields = {}) => commit(null, {
  update: { name: `${NAME}liveShares/${id}/seen/${person}`, fields },
  updateTransforms: [{ fieldPath: 'at', setToServerValue: 'REQUEST_TIME' }], currentDocument: { exists: false },
});

test('a live link opens without an account, but only its owner can change or end it', async () => {
  const [a, b] = [await signUp(), await signUp()];
  const id = shareId();
  assert.equal(await share(a, id, a.localId), 200);
  assert.equal(await call('GET', 'liveShares/' + id, null), 200);
  assert.equal(await share(a, id, a.localId, { data: 'moved' }), 200);
  assert.equal(await share(b, id, b.localId), 403);
  assert.equal(await share(null, id, a.localId), 403);
  assert.equal(await call('DELETE', 'liveShares/' + id, b), 403);
  assert.equal(await call('DELETE', 'liveShares/' + id, null), 403);
  for (const user of [a, b, null]) assert.equal(await call('GET', 'liveShares', user), 403, 'links cannot be listed');
  assert.equal(await call('DELETE', 'liveShares/' + id, a), 200);
  assert.notEqual(await call('GET', 'liveShares/' + id, null), 200);
  assert.equal(await call('DELETE', 'liveShares/' + id, a), 200, 'repeating the deletion is allowed');
});

test('a live link stops working when its time is over', async () => {
  const a = await signUp();
  const id = shareId();
  assert.equal(await share(a, id, a.localId, { minutes: 2 / 60 }), 200);
  assert.equal(await call('GET', 'liveShares/' + id, null), 200);
  await new Promise(done => setTimeout(done, 2500));
  assert.equal(await call('GET', 'liveShares/' + id, null), 403);
  assert.equal(await seen(id, 1), 403);
});

test('malformed live links are refused', async () => {
  const [a, b] = [await signUp(), await signUp()];
  assert.equal(await share(a, 'guessable', a.localId), 403);
  assert.equal(await share(a, shareId(), b.localId), 403);
  assert.equal(await share(a, shareId(), a.localId, { minutes: 26 * 60 }), 403);
  assert.equal(await share(a, shareId(), a.localId, { data: 'x'.repeat(1001) }), 403);
  assert.equal(await share(a, shareId(), a.localId, { extra: { lat: { doubleValue: 1 } } }), 403);
});

test('each contact can say once that they have seen it, and only the owner reads that', async () => {
  const [a, b] = [await signUp(), await signUp()];
  const id = shareId();
  assert.equal(await seen(id, 0), 403, 'no such link');
  await share(a, id, a.localId);
  assert.equal(await seen(id, 0), 200);
  assert.notEqual(await seen(id, 0), 200);
  assert.equal(await seen(id, 100), 403);
  assert.equal(await seen(id, 1, { text: { stringValue: 'spam' } }), 403);
  assert.equal(await call('GET', `liveShares/${id}/seen`, a), 200);
  assert.equal(await call('GET', `liveShares/${id}/seen`, b), 403);
  assert.equal(await call('GET', `liveShares/${id}/seen`, null), 403);
});

/** Runs the real script of the web page with just enough of a browser around it. */
async function deleteOnTheWeb(email, password, sure = true) {
  const fields = {};
  const field = id => fields[id] ??= { value: '', textContent: '', focus() {}, reset() {}, addEventListener(_, f) { this.submit = f; } };
  vm.runInNewContext(readFileSync('firebase/hosting/delete-account/delete.js', 'utf8'), {
    fetch, atob, location: { hostname: '127.0.0.1' }, document: { getElementById: field, querySelector: () => field('title') },
  });
  Object.assign(field('email'), { value: email });
  Object.assign(field('password'), { value: password });
  Object.assign(field('sure'), { checked: sure });
  await field('form').submit({ preventDefault() {} });
  return field('done').hidden === false ? 'deleted' : field('error').textContent;
}

test('the web page deletes an account and its data, and nothing without the right password', async () => {
  const email = `web${Date.now()}@example.com`;
  const a = await auth('accounts:signUp', { email, password: 'old-password', returnSecureToken: true });
  const other = await signUp();
  const mine = 'emergencyContacts/' + a.localId;
  assert.equal(await call('PATCH', mine, a, contacts(2)), 200);
  assert.equal(await call('PATCH', 'emergencyContacts/' + other.localId, other, contacts(1)), 200);

  assert.match(await deleteOnTheWeb(email, 'old-password', false), /Tick the box/);
  const wrong = await deleteOnTheWeb(email, 'wrong-password');
  assert.match(wrong, /not right/);
  assert.equal(await deleteOnTheWeb('nobody@example.com', 'wrong-password'), wrong, 'must not tell who has an account');
  assert.equal(await call('GET', mine, a), 200);

  assert.equal(await deleteOnTheWeb(email, 'old-password'), 'deleted');
  assert.equal(await call('GET', mine, a), 404);
  assert.ok((await auth('accounts:signInWithPassword', { email, password: 'old-password' })).error);
  assert.equal(await call('GET', 'emergencyContacts/' + other.localId, other), 200, 'others keep their data');
});
