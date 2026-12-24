'use strict';
// The page behind the link in the reset email. Firebase checks the one-time code; this page never stores anything.
const MIN_PASSWORD = 8;
const params = new URLSearchParams(location.search);
const code = params.get('oobCode');
const isLocal = ['localhost', '127.0.0.1'].includes(location.hostname);
const $ = id => document.getElementById(id);
let api;

function show(id) {
  for (const section of document.querySelectorAll('section')) section.hidden = section.id !== id;
  const title = document.querySelector('#' + id + ' h1');
  if (title) title.focus();
}

function fail(kind) {
  if (kind === 'offline') {
    $('failed-title').textContent = 'No connection';
    $('failed-text').textContent = 'Your link could not be checked. Check your internet connection, then try again.';
    $('retry').hidden = false;
  }
  show('failed');
}

/** The project's own settings, served by Firebase Hosting. A key from the link itself is never trusted. */
async function findApi() {
  if (isLocal) return key => 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/' + key + '?key=local';
  const config = await (await fetch('/__/firebase/init.json')).json();
  return key => 'https://identitytoolkit.googleapis.com/v1/' + key + '?key=' + encodeURIComponent(config.apiKey);
}

/** @returns the answer, or throws Error with Firebase's error name; "offline" when nothing answered */
async function resetPassword(body) {
  let response;
  try {
    api = api || await findApi();
    response = await fetch(api('accounts:resetPassword'), {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body),
    });
  } catch (e) {
    throw new Error('offline');
  }
  const answer = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(((answer.error || {}).message || 'UNKNOWN').split(' ')[0]);
  return answer;
}

function message(error) {
  if (error === 'offline') return 'No connection. Your password was not changed. Try again.';
  if (error === 'TOO_MANY_ATTEMPTS_TRY_LATER') return 'Too many attempts. Wait a few minutes, then try again.';
  if (error === 'WEAK_PASSWORD' || error === 'PASSWORD_DOES_NOT_MEET_REQUIREMENTS') return 'Choose a stronger password.';
  return 'Your password could not be changed. Try again.';
}

async function check() {
  show('checking');
  if (params.get('mode') !== 'resetPassword' || !code) return fail();
  try {
    const { email, requestType } = await resetPassword({ oobCode: code });
    if (requestType && requestType !== 'PASSWORD_RESET') return fail();
    $('email').textContent = email;
    $('username').value = email;
    show('choose');
    $('password').focus();
  } catch (e) {
    fail(e.message);
  }
}

$('show').addEventListener('change', () => {
  for (const id of ['password', 'confirm']) $(id).type = $('show').checked ? 'text' : 'password';
});
$('retry').addEventListener('click', check);
$('form').addEventListener('submit', async event => {
  event.preventDefault();
  const password = $('password').value;
  const problem = password.length < MIN_PASSWORD ? 'Use at least ' + MIN_PASSWORD + ' characters.'
    : password !== $('confirm').value ? 'The passwords do not match.' : '';
  $('error').textContent = problem;
  if (problem) return;
  $('save').disabled = true;
  try {
    await resetPassword({ oobCode: code, newPassword: password });
    $('form').reset();
    show('done');
  } catch (e) {
    if (['EXPIRED_OOB_CODE', 'INVALID_OOB_CODE', 'USER_DISABLED', 'USER_NOT_FOUND', 'EMAIL_NOT_FOUND'].includes(e.message)) fail();
    else $('error').textContent = message(e.message);
  } finally {
    $('save').disabled = false;
  }
});

if (params.get('mode') && params.get('mode') !== 'resetPassword' && !isLocal) {
  // Firebase uses one address for all its emails. Its own page handles the other kinds.
  location.replace('/__/auth/action' + location.search);
} else {
  // Keeps the one-time code out of the address bar and the history.
  history.replaceState(null, '', location.pathname);
  check();
}
