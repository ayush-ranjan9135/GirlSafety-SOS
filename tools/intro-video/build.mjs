// Makes app/src/main/res/raw/intro.mp4 with Google Chrome, which has the video and sound encoders built in.
//   node tools/intro-video/build.mjs             the video, about a minute or two
//   node tools/intro-video/build.mjs 3,12.5,40   only a picture of these seconds, to check a change
import http from 'http'; import fs from 'fs'; import os from 'os'; import path from 'path'; import {spawn} from 'child_process'; import {fileURLToPath} from 'url';
const here = path.dirname(fileURLToPath(import.meta.url)), res = path.join(here, '../../app/src/main/res');
const chrome = process.env.CHROME || ['C:/Program Files/Google/Chrome/Application/chrome.exe', '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome', '/usr/bin/google-chrome'].find(p => fs.existsSync(p));
if (!chrome) throw new Error('Google Chrome not found. Set CHROME to its path.');
const at = process.argv[2], profile = fs.mkdtempSync(path.join(os.tmpdir(), 'intro-')), files = {'/make.html': 'text/html', '/scenes.js': 'text/javascript', '/encode.js': 'text/javascript', '/font.ttf': 'font/ttf'};
let browser; const stop = code => { browser?.kill(); server.close(); server.closeAllConnections(); setTimeout(() => { try { fs.rmSync(profile, {recursive: true, force: true}); } catch {} process.exit(code); }, 800); };
const server = http.createServer((q, s) => {
  const p = q.url.split('?')[0];
  if (q.method === 'POST') {
    const parts = []; q.on('data', d => parts.push(d)).on('end', () => {
      const body = Buffer.concat(parts); s.end();
      if (p === '/log') { console.log(body.toString()); if (body.toString().startsWith('ERROR')) stop(1); return; }
      const out = path.join(res, 'raw/intro.mp4'); fs.mkdirSync(path.dirname(out), {recursive: true}); fs.writeFileSync(out, body); console.log(out, body.length, 'bytes'); stop(0);
    }); return;
  }
  if (!files[p]) { s.statusCode = 404; s.end(); return; }
  s.setHeader('content-type', files[p]); s.end(fs.readFileSync(p === '/font.ttf' ? path.join(res, 'font/poppins_semibold.ttf') : path.join(here, p)));
}).listen(0, '127.0.0.1', () => {
  const url = `http://127.0.0.1:${server.address().port}/make.html`, args = ['--headless=new', '--no-first-run', '--hide-scrollbars', `--user-data-dir=${profile}`];
  if (at) { const n = at.split(',').length, out = path.resolve(process.argv[3] || 'intro-preview.png'); args.push(`--window-size=1300,${Math.ceil(n / 7) * 232 + 10}`, '--virtual-time-budget=4000', `--screenshot=${out}`, `${url}?at=${at}`); }
  else args.push('--remote-debugging-port=0', url);
  browser = spawn(chrome, args, {stdio: 'ignore'}); if (at) browser.on('exit', () => stop(0));
});
