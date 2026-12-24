// Checks the security rules and the password reset against local emulators. Never touches the real project.
// Run from the project root: firebase emulators:exec --project demo-girls "node --test firebase/test/backend.test.mjs"
import assert from 'node:assert/strict';
import { test } from 'node:test';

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
