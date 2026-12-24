'use strict';
// The page behind a live map link. The part after "#" never leaves this browser: it names the document and opens it.
// app/src/main/java/com/example/girlssafety/data/LiveLink.java does the same on the phone.
const POLL_MS = 10_000;
const OLD_SECONDS = 120;
const isLocal = ['localhost', '127.0.0.1'].includes(location.hostname);
const $ = id => document.getElementById(id);
const [, secret, person] = /^#([0-9A-Za-z]{22})(?:-(\d{1,2}))?$/.exec(location.hash) || [];
let documents;
let shareId;
let key;
let map;
let share;
let timer;
let offline = false;

const hash = async text => new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(text)));

function show(id) {
  for (const part of ['loading', 'ended', 'live']) $(part).hidden = part !== id;
}

async function prepare() {
  shareId = [...(await hash('id:' + secret)).slice(0, 16)].map(b => b.toString(16).padStart(2, '0')).join('');
  key = await crypto.subtle.importKey('raw', await hash('key:' + secret), 'AES-GCM', false, ['decrypt']);
  const { projectId } = await (await fetch('/__/firebase/init.json')).json();
  const host = isLocal ? 'http://127.0.0.1:8080' : 'https://firestore.googleapis.com';
  documents = { root: `${host}/v1/projects/${projectId}/databases/(default)/documents`, name: `projects/${projectId}/databases/(default)/documents` };
}

async function unseal(data) {
  const raw = Uint8Array.from(atob(data), c => c.charCodeAt(0));
  const plain = await crypto.subtle.decrypt({ name: 'AES-GCM', iv: raw.slice(0, 12) }, key, raw.slice(12));
  return JSON.parse(new TextDecoder().decode(plain));
}

/** @returns whether the link is on; throws when nothing answered */
async function load() {
  if (!documents) await prepare();
  const response = await fetch(`${documents.root}/liveShares/${shareId}`, { cache: 'no-store' });
  // Ended, expired and never existed look the same on purpose.
  if (response.status === 403 || response.status === 404) return false;
  if (!response.ok) throw new Error('HTTP ' + response.status);
  const { fields } = await response.json();
  const content = await unseal(fields.data.stringValue);
  share = { ...content, uploaded: Date.parse(fields.updatedAt.timestampValue), ends: Date.parse(fields.expiresAt.timestampValue) };
  return true;
}

function ago(seconds) {
  if (seconds < 60) return 'less than a minute ago';
  const minutes = Math.round(seconds / 60);
  return minutes < 60 ? `${minutes} min ago` : `${Math.floor(minutes / 60)} h ${minutes % 60} min ago`;
}

const clock = time => new Date(time).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });

function draw() {
  if (!share) return;
  const name = share.name || 'Your contact';
  const located = share.lat !== undefined;
  const taken = share.uploaded - (share.age || 0) * 1000;
  const seconds = Math.max(0, (Date.now() - taken) / 1000);
  const old = seconds > OLD_SECONDS;
  document.title = (share.sos ? 'SOS: ' : '') + name + ' | Girls Safety';
  $('who').textContent = share.sos ? `${name} may need help` : `${name} is sharing their location`;
  $('state').classList.toggle('old', old || !located || offline);
  $('state').textContent = offline ? 'You are offline. This may be out of date.'
    : !located ? 'Waiting for the first position from the phone.'
    : old ? `Last known position, from ${ago(seconds)}. They may have moved.` : `Live. Updated ${ago(seconds)}.`;
  const details = [];
  if (located && share.accuracy > 0) details.push(`Within ${share.accuracy} m`);
  if (share.battery >= 0) details.push(`phone battery ${share.battery}%`);
  // A map that comes with an SOS lasts until the person is safe; its latest end says nothing useful.
  if (!share.sos) details.push(`sharing until ${clock(share.ends)}`);
  const line = details.join(', ');
  $('detail').textContent = line.charAt(0).toUpperCase() + line.slice(1);
  $('directions').hidden = !located;
  $('seen').hidden = !share.sos || person === undefined;
  show('live');
  if (located) {
    $('directions').href = `https://www.google.com/maps/dir/?api=1&destination=${share.lat},${share.lng}`;
    map = map || new StreetMap($('map'));
    map.setPerson(share.lat, share.lng, share.accuracy, old);
  }
}

async function refresh() {
  clearTimeout(timer);
  try {
    const on = await load();
    offline = false;
    if (on) draw();
    else end();
  } catch (e) {
    offline = true;
    if (share) draw();
    else $('loading').firstElementChild.textContent = 'No connection. Trying again…';
  }
  // A page in the background costs battery and data for nothing.
  if (!document.hidden) timer = setTimeout(refresh, POLL_MS);
}

function end() {
  if (share) {
    $('ended-title').textContent = 'Sharing has ended';
    $('ended-text').textContent = `${share.name || 'Your contact'} is no longer sharing. That alone does not mean they are safe. Look for a text from them, or call.`;
    // The last position must not stay on screen after the person stopped sharing.
    share = null;
    if (map) map.clear();
    $('directions').removeAttribute('href');
    $('who').textContent = $('detail').textContent = '';
    document.title = 'Live location | Girls Safety';
  }
  show('ended');
}

$('seen').addEventListener('click', async () => {
  $('seen').disabled = true;
  const write = { update: { name: `${documents.name}/liveShares/${shareId}/seen/${person}`, fields: {} },
    updateTransforms: [{ fieldPath: 'at', setToServerValue: 'REQUEST_TIME' }], currentDocument: { exists: false } };
  try {
    const response = await fetch(documents.root + ':commit', { method: 'POST', body: JSON.stringify({ writes: [write] }) });
    // Already there: this contact pressed it before, perhaps on another device.
    if (!response.ok && response.status !== 409) throw new Error('HTTP ' + response.status);
    $('answer').textContent = 'Sent. Their phone shows that you have seen this. Call them now if you can.';
  } catch (e) {
    $('seen').disabled = false;
    $('answer').textContent = 'That could not be sent. Try again, or call them.';
  }
});
document.addEventListener('visibilitychange', () => { if (!document.hidden) refresh(); });
window.addEventListener('hashchange', () => location.reload());

if (!secret) {
  $('ended-title').textContent = 'This link is incomplete';
  $('ended-text').textContent = 'Open it from the original text message, or copy all of it.';
  show('ended');
} else {
  refresh();
  setInterval(draw, 15_000);
}
