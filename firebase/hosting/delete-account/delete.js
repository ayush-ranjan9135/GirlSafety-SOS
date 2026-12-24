'use strict';
// Deletes an account without the app. Everything goes straight to Firebase; this page never stores anything.
const isLocal = ['localhost', '127.0.0.1'].includes(location.hostname);
const $ = id => document.getElementById(id);
let key;

async function ask(url, options) {
  let response;
  try {
    response = await fetch(url, options);
  } catch (e) {
    throw new Error('offline');
  }
  const answer = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error((((answer.error || {}).message) || 'UNKNOWN').split(' ')[0]);
  return answer;
}

async function auth(method, body) {
  if (!key) key = isLocal ? 'local' : (await ask('/__/firebase/init.json')).apiKey;
  const host = isLocal ? 'http://127.0.0.1:9099/identitytoolkit.googleapis.com' : 'https://identitytoolkit.googleapis.com';
  return ask(host + '/v1/accounts:' + method + '?key=' + encodeURIComponent(key), {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body),
  });
}

/** The data goes first: without the account nobody could delete it any more. */
async function deleteAccount(email, password) {
  const { idToken, localId } = await auth('signInWithPassword', { email, password, returnSecureToken: true });
  const project = JSON.parse(atob(idToken.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))).aud;
  await ask((isLocal ? 'http://127.0.0.1:8080' : 'https://firestore.googleapis.com') + '/v1/projects/'
    + encodeURIComponent(project) + '/databases/(default)/documents/emergencyContacts/' + encodeURIComponent(localId),
  { method: 'DELETE', headers: { Authorization: 'Bearer ' + idToken } });
  await auth('delete', { idToken });
}

function message(error) {
  if (error === 'offline') return 'No connection. Check your internet, then try again.';
  if (error === 'TOO_MANY_ATTEMPTS_TRY_LATER') return 'Too many attempts. Wait a few minutes, then try again.';
  // One answer for all of these, so the page tells nobody whether an address has an account.
  if (['EMAIL_NOT_FOUND', 'INVALID_PASSWORD', 'INVALID_LOGIN_CREDENTIALS', 'INVALID_EMAIL', 'USER_DISABLED'].includes(error)) {
    return 'The email address or password is not right.';
  }
  return 'Your account could not be deleted completely. Try again.';
}

$('form').addEventListener('submit', async event => {
  event.preventDefault();
  const email = $('email').value.trim();
  const password = $('password').value;
  const problem = !email || !password ? 'Enter your email address and password.'
    : !$('sure').checked ? 'Tick the box to confirm.' : '';
  $('error').textContent = problem;
  if (problem) return;
  $('delete').disabled = true;
  try {
    await deleteAccount(email, password);
    $('form').reset();
    $('ask').hidden = true;
    $('done').hidden = false;
    document.querySelector('#done h1').focus();
  } catch (e) {
    $('error').textContent = message(e.message);
  } finally {
    $('delete').disabled = false;
  }
});
