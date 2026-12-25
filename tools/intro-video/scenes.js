// Draws the introduction, one picture for each moment. No words: the app shows captions in the user's language.
export const W = 720, H = 896, FPS = 30, END = 81.5;
/** Where each scene starts, in seconds. IntroScenes.java has the same numbers; IntroTest compares the length. */
export const STARTS = [0, 9, 25, 33, 44, 52.5, 62.5, 73.5];

const TEAL = '#0F5A60', MINT = '#8CE6C6', LAMP = '#FFCF7A', RED = '#C4001D', GREEN = '#1B6E3C', INK = '#122022',
  SOFT = '#CBE7E7', PAGE = '#F3F7F7', GREY = '#D3DFDF';
const ICON = Object.fromEntries(Object.entries({
  check: 'M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z',
  checks: 'M18 7l-1.41-1.41-6.34 6.34 1.41 1.41L18 7zm4.24-1.41L11.66 16.17 7.48 12l-1.41 1.41L11.66 19l12-12-1.42-1.41zM.41 13.41L6 19l1.41-1.41L1.83 12 .41 13.41z',
  pin: 'M12 2C8.13 2 5 5.13 5 9c0 5.25 7 13 7 13s7-7.75 7-13c0-3.87-3.13-7-7-7zm0 9.5c-1.38 0-2.5-1.12-2.5-2.5s1.12-2.5 2.5-2.5 2.5 1.12 2.5 2.5-1.12 2.5-2.5 2.5z',
  home: 'M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z',
  person: 'M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z',
  close: 'M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z',
  text: 'M20 2H4c-1.1 0-2 .9-2 2v18l4-4h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2z',
  star: 'M12 17.27L18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z',
  eye: 'M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5zM12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z',
}).map(([k, v]) => [k, new Path2D(v)]));
const SHIELD = new Path2D('M54,28L32,37.5v15C32,66.5 41.4,79 54,82c12.6,-3 22,-15.5 22,-29.5v-15L54,28z');
const HEART = new Path2D('M54,68c-8,-6.2 -13,-10.6 -13,-16.2 0,-4.4 3.4,-7.6 7.4,-7.6 2.3,0 4.4,1.1 5.6,2.9 1.2,-1.8 3.3,-2.9 5.6,-2.9 4,0 7.4,3.2 7.4,7.6C67,57.4 62,61.8 54,68z');

const clamp = (x, a = 0, b = 1) => Math.max(a, Math.min(b, x));
const mix = (a, b, k) => a + (b - a) * k;
/** 0 before a, 1 after b, eased between. */
const go = (t, a, b) => { const x = clamp((t - a) / (b - a)); return x < .5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2; };
/** Comes in slightly too large, then settles. */
const pop = (t, a, d = .55) => { const x = clamp((t - a) / d); return x === 0 ? 0 : 1 + 2.2 * Math.pow(x - 1, 3) + 1.2 * Math.pow(x - 1, 2); };
const blink = (t, a, b, f = .3) => go(t, a, a + f) * (1 - go(t, b - f, b));

let c;
const at = (x, y, s, f, alpha = 1) => { c.save(); c.translate(x, y); c.scale(s, s); c.globalAlpha *= clamp(alpha); f(); c.restore(); };
const box = (x, y, w, h, r, fill) => { c.beginPath(); c.roundRect(x, y, w, h, r); c.fillStyle = fill; c.fill(); };
const dot = (x, y, r, fill) => { c.beginPath(); c.arc(x, y, Math.max(0, r), 0, 7); c.fillStyle = fill; c.fill(); };
const ring = (x, y, r, w, color, k = 1, from = -Math.PI / 2) => { if (k <= 0) return; c.beginPath(); c.arc(x, y, r, from, from + Math.PI * 2 * k); c.lineWidth = w; c.lineCap = 'round'; c.strokeStyle = color; c.stroke(); };
const icon = (name, x, y, size, color) => at(x - size / 2, y - size / 2, size / 24, () => { c.fillStyle = color; c.fill(ICON[name]); });
const word = (s, x, y, size, color, weight = 600) => { c.font = `${weight} ${size}px Poppins`; c.textAlign = 'center'; c.textBaseline = 'middle'; c.fillStyle = color; c.fillText(s, x, y + size * .06); };
const shadow = (blur, y, color, f) => { c.save(); c.shadowBlur = blur; c.shadowOffsetY = y; c.shadowColor = color; f(); c.restore(); };
const logo = (x, y, s, tile = true) => at(x, y, s, () => {
  if (tile) shadow(40, 14, '#0006', () => box(-36, -36, 72, 72, 20, TEAL));
  c.translate(-54, -55); c.fillStyle = '#fff'; c.fill(SHIELD); c.fillStyle = TEAL; c.fill(HEART);
});

// ---- the town: the app's own picture ----
const rnd = seed => () => (seed = (seed * 16807) % 2147483647) / 2147483647;
const STARS = (() => { const r = rnd(7); return Array.from({ length: 70 }, () => [r() * W, r() * 560, .8 + r() * 1.5, r() * 6]); })();
const TOWN = (() => {
  const r = rnd(29), far = [], near = [], win = [];
  for (let x = -20; x < W + 60;) { const w = 60 + r() * 60; far.push([x, w, 150 + r() * 90, Math.floor(r() * 4)]); x += w; }
  for (let x = -14; x < W;) {
    const w = 84 + r() * 60, h = 104 + r() * 88, n = Math.max(2, Math.floor(w / 34));
    near.push([x, w, h, Math.floor(r() * 4)]);
    for (let y = H - h + 24; y < H - 24; y += 34) for (let i = 0; i < n; i++) { const l = x + w / n * (i + .5); if (l > 20 && l < W - 20) win.push([l, y]); }
    x += w;
  }
  for (let i = win.length - 1; i > 0; i--) { const j = Math.floor(r() * (i + 1)); [win[i], win[j]] = [win[j], win[i]]; }
  return { far, near, win };
})();
function house([x, w, h, roof], shift, color) {
  c.fillStyle = color; x += shift; const top = H - h, mid = x + w / 2;
  c.fillRect(x, top, w + 1, h);
  c.beginPath();
  if (roof === 0) { c.moveTo(x, top + 1); c.lineTo(mid, top - 26); c.lineTo(x + w, top + 1); }
  else if (roof === 1) c.rect(mid - w / 4, top - 16, w / 2, 17);
  else if (roof === 2) { c.arc(mid, top + 1, w / 4, 0, 7); c.rect(mid - 1.5, top - w / 4 - 16, 3, 20); }
  c.fill();
}
/** lights: how many windows are on; a fraction lights the next one softly. */
function town(t, lights) {
  const g = c.createLinearGradient(0, 0, 0, H); g.addColorStop(0, '#061820'); g.addColorStop(.7, '#0E3B45'); g.addColorStop(1, '#2A6E74');
  c.fillStyle = g; c.fillRect(0, 0, W, H);
  for (const [x, y, r, p] of STARS) { c.globalAlpha = .35 + .3 * Math.sin(t * 1.1 + p); dot(x, y, r, '#fff'); }
  c.globalAlpha = .62; for (const b of TOWN.far) house(b, -t * .35, '#0B3038'); c.globalAlpha = 1;
  for (const b of TOWN.near) house(b, 0, '#06191F');
  TOWN.win.forEach(([x, y], i) => {
    const on = clamp(lights - i);
    if (on > 0) { c.globalAlpha = .1 * on; dot(x, y, 30, LAMP); dot(x, y, 19, LAMP); c.globalAlpha = 1; }
    box(x - 5 - 2 * on, y - 7 - 2 * on, 10 + 4 * on, 14 + 4 * on, 2.5, '#1B3A42');
    if (on > 0) { c.globalAlpha = on; box(x - 7, y - 9, 14, 18, 2.5, LAMP); c.globalAlpha = 1; }
  });
}

// ---- parts ----
const PX = 210, PY = 96, PW = 300, PH = 590;
/** A phone with rounded screen; draw() works in its screen, 0,0 to 276,566. */
function phone(x, y, scale, alpha, draw, page = PAGE) {
  at(x + PW / 2, y + PH / 2, scale, () => {
    c.translate(-PW / 2, -PH / 2);
    shadow(50, 22, '#000A', () => box(0, 0, PW, PH, 44, '#02090B'));
    c.save(); c.beginPath(); c.roundRect(12, 12, PW - 24, PH - 24, 33); c.clip(); c.translate(12, 12);
    c.fillStyle = page; c.fillRect(0, 0, PW - 24, PH - 24); draw(); c.restore();
    box(PW / 2 - 32, 22, 64, 14, 7, '#02090B');
  }, alpha);
}
const SKIN = [[SOFT, '#07383C'], ['#FCE3C5', '#5A2F04'], ['#DDE3F8', '#23315F'], ['#DDEBCB', '#2C4212']];
const face = (x, y, r, who) => { dot(x, y, r, SKIN[who][0]); icon('person', x, y, r * 1.25, SKIN[who][1]); };
const card = (x, y, w, h, r = 20) => shadow(14, 5, '#0F5A6026', () => box(x, y, w, h, r, '#fff'));
const bar = (x, y, w, color = GREY, h = 11) => box(x, y, w, h, h / 2, color);
function tap(x, y, k) { // a finger touching the screen
  if (k <= 0) return; c.globalAlpha = .28 * k; dot(x, y, 34, '#fff'); c.globalAlpha = .9 * k; shadow(12, 4, '#0006', () => dot(x, y, 19, '#fff')); c.globalAlpha = 1;
}
function sosButton(x, y, r, press = 0) {
  const s = 1 - .07 * press; at(x, y, s, () => {
    const g = c.createLinearGradient(0, -r, 0, r); g.addColorStop(0, '#E11D36'); g.addColorStop(1, RED);
    shadow(30, 8, '#C4001D66', () => dot(0, 0, r, g)); word('SOS', 0, 0, r * .56, '#fff');
  });
}
function homeScreen(t, press) {
  const g = c.createLinearGradient(0, 0, 0, 360); g.addColorStop(0, '#061820'); g.addColorStop(1, '#17565F');
  c.fillStyle = g; c.fillRect(0, 0, 276, 372); bar(26, 54, 96, '#fff9', 13);
  const b = 1 + .02 * Math.sin(t * 2.4);
  for (let i = 0; i < 5; i++) ring(138, 200, 104 * b, 8, MINT, .16, -Math.PI / 2 + i * Math.PI * 2 / 5 + .12);
  sosButton(138, 200, 80, press);
  card(16, 340, 244, 66); dot(52, 373, 18, '#DFF0E4'); icon('check', 52, 373, 24, GREEN); bar(84, 359, 118, INK + 'CC'); bar(84, 380, 86);
  for (let i = 0; i < 3; i++) { card(16 + i * 84, 422, 76, 84); dot(54 + i * 84, 456, 19, [SOFT, '#FCE3C5', '#DDE3F8'][i]); bar(34 + i * 84, 485, 40, GREY, 8); }
}
/** A speech bubble with a place in it, flying from one point to another. */
function message(x0, y0, x1, y1, k, size = 1) {
  if (k <= 0) return; const x = mix(x0, x1, k), y = mix(y0, y1, k) - Math.sin(k * Math.PI) * 70;
  at(x, y, size * mix(.5, 1, Math.min(1, k * 2)), () => { shadow(18, 6, '#0007', () => { c.translate(-34, -34); c.scale(68 / 24, 68 / 24); c.fillStyle = '#fff'; c.fill(ICON.text); }); });
  icon('pin', x, y - 7 * size, 36 * size, TEAL);
}
function road(pts, w, color) { c.beginPath(); pts.forEach(([x, y], i) => i ? c.lineTo(x, y) : c.moveTo(x, y)); c.lineWidth = w; c.lineCap = c.lineJoin = 'round'; c.strokeStyle = color; c.stroke(); }
function along(pts, k) {
  const len = pts.slice(1).map((p, i) => Math.hypot(p[0] - pts[i][0], p[1] - pts[i][1])), total = len.reduce((a, b) => a + b); let d = total * clamp(k), out = [pts[0]];
  for (let i = 0; i < len.length; i++) { if (d <= len[i]) { const f = d / len[i]; out.push([mix(pts[i][0], pts[i + 1][0], f), mix(pts[i][1], pts[i + 1][1], f)]); break; } d -= len[i]; out.push(pts[i + 1]); }
  return out;
}
const WAY = [[40, 440], [40, 350], [128, 350], [128, 240], [214, 240], [214, 132]];
function map(h) {
  c.fillStyle = '#DCEBE6'; c.fillRect(0, 0, 276, h); box(150, 270, 104, 74, 14, '#BFDEC6'); box(-20, 150, 124, 66, 14, '#BFDEC6'); box(168, 372, 130, 40, 12, '#B9DCE6');
  road([[-10, 350], [290, 350]], 22, '#fff'); road([[-10, 240], [290, 240]], 22, '#fff'); road([[40, -10], [40, 600]], 22, '#fff'); road([[128, -10], [128, 600]], 22, '#fff'); road([[214, -10], [214, 600]], 22, '#fff'); road([[-10, 120], [290, 120]], 16, '#fff'); road([[-10, 440], [290, 440]], 16, '#fff');
}
function me(x, y, t) { const p = (t * .8) % 1; c.globalAlpha = .35 * (1 - p); dot(x, y, 14 + 34 * p, TEAL); c.globalAlpha = 1; dot(x, y, 16, '#fff'); dot(x, y, 11, TEAL); }

// ---- scenes; t counts from the start of each ----
const SCENES = [
  function meet(t) {
    for (let i = 0; i < 3; i++) { const p = ((t * .28 + i / 3) % 1); c.globalAlpha = .35 * (1 - p) * go(t, .8, 1.6); ring(360, 370, 110 + 210 * p, 3, MINT); c.globalAlpha = 1; }
    logo(360, 370, 2.9 * pop(t, .25, .8));
  },
  function sos(t) {
    const second = go(t, 7, 7.7), sent = t < 7 ? go(t, 4.6, 5.6) : go(t, 11.4, 12.4);
    const count = t > 1.9 && t < 4.9 ? 1 : t > 10.4 ? clamp((t - 10.4) / .2) : 0;
    phone(PX - 40 * second, PY, .98, go(t, 0, .5), () => {
      homeScreen(t, blink(t, 1.45, 1.9, .16));
      if (count > 0 && t < 11.3) {
        const from = t < 7 ? 1.9 : 10.4, len = t < 7 ? 2.7 : .9, k = clamp((t - from) / len);
        c.globalAlpha = clamp((t - from) / .2) * (1 - go(t, from + len, from + len + .25)); c.fillStyle = RED; c.fillRect(0, 0, 276, 566);
        ring(138, 214, 84, 12, '#ffffff40'); ring(138, 214, 84, 12, '#fff', 1 - k);
        word(String(Math.max(1, 3 - Math.floor(k * 3))), 138, 214, 88, '#fff');
        box(48, 430, 180, 60, 20, '#fff'); icon('close', 138, 460, 34, RED); c.globalAlpha = 1;
      }
      tap(138, 206, blink(t, 1.1, 2, .22));
    });
    if (second > 0) { // volume key pressed five times
      const x = PX - 40 + PW + 1, pressed = clamp(Math.floor((t - 8) / .45) + 1, 0, 5), p = t > 8 && t < 10.25 ? Math.abs(Math.sin((t - 8) / .45 * Math.PI)) : 0;
      c.globalAlpha = second; box(x - 5 * (1 - p) - 2, 236, 12, 92, 6, LAMP);
      at(x + 72 - 16 * p, 282, 1, () => { shadow(16, 5, '#0007', () => dot(0, 0, 30, '#fff')); word('+', 0, -1, 40, TEAL); });
      for (let i = 0; i < 5; i++) { const y = 384 + i * 44, on = i < pressed ? pop(t, 8 + i * .45, .3) : 0; ring(x + 72, y, 13, 3.5, '#fff9'); if (on) dot(x + 72, y, 14 * on, MINT); }
      c.globalAlpha = 1;
    }
    for (let i = 0; i < 3; i++) message(PX + 110, 330, 130 + i * 230, 790, clamp((t < 7 ? t - 4.7 : t - 11.4) / 1.1 - i * .16) * (sent > 0 ? 1 : 0), .95);
  },
  function contacts(t) {
    phone(PX, PY, .98, go(t, 0, .5), () => {
      bar(26, 58, 130, INK, 16);
      for (let i = 0; i < 4; i++) {
        const k = pop(t, .9 + i * .75, .5); if (k <= 0) continue;
        at(138, 142 + i * 96, k, () => { card(-122, -40, 244, 80); face(-82, 0, 25, i); bar(-44, -14, [94, 76, 108, 84][i], INK + 'CC', 12); bar(-44, 8, [66, 90, 60, 72][i]); if (i === 0) { c.globalAlpha = go(t, 4.6, 5); dot(92, 0, 18, '#FCE3C5'); icon('star', 92, 0, 23, '#8A4B14'); c.globalAlpha = 1; } });
      }
    });
  },
  function live(t) {
    const k = clamp((t - 1.2) / 6.6), side = go(t, 2.6, 3.4), path = along(WAY, k), [x, y] = path[path.length - 1];
    phone(PX - 134 * side, PY + 16, 1 - .13 * side, go(t, 0, .5), () => {
      map(566); if (path.length > 1) road(path, 8, TEAL); me(x, y, t);
      card(16, 476, 244, 66); dot(50, 509, 18, SOFT); icon('pin', 50, 509, 25, TEAL); bar(82, 495, 110, INK + 'CC'); bar(82, 516, 74);
    });
    if (side > 0) {
      phone(PX + 134 + 300 * (1 - side), PY + 16, .87, side, () => {
        c.fillStyle = '#fff'; c.fillRect(0, 0, 276, 566); c.save(); c.translate(0, 74); map(420); if (path.length > 1) road(path, 8, TEAL); me(x, y, t); c.restore();
        c.fillStyle = '#fff'; c.fillRect(0, 0, 276, 78); box(20, 40, 236, 28, 14, '#E2ECEC'); c.fillStyle = '#fff'; c.fillRect(0, 484, 276, 90);
        const seen = go(t, 5.6, 5.9); box(30, 496, 216, 50, 17, seen > .5 ? GREEN : TEAL); icon(seen > .5 ? 'check' : 'eye', 138, 521, 32, '#fff'); tap(180, 526, blink(t, 5.2, 6, .2));
      });
      const s = pop(t, 6.2, .5); if (s > 0) at(330, 128, s, () => { shadow(18, 6, '#0007', () => dot(0, 0, 34, '#fff')); icon('eye', 0, 0, 40, TEAL); });
    }
  },
  function journey(t) {
    const k = clamp((t - 1.3) / 4.4), path = along(WAY, k), [x, y] = path[path.length - 1], done = go(t, 6, 6.4);
    phone(PX, PY, .98, go(t, 0, .5), () => {
      map(566); road(WAY, 7, '#0F5A6040'); if (path.length > 1) road(path, 9, TEAL);
      shadow(12, 5, '#0005', () => dot(214, 118, 27, done > .5 ? GREEN : '#fff')); icon('home', 214, 117, 32, done > .5 ? '#fff' : TEAL); if (k < 1) me(x, y, t);
      card(14, 410, 248, 140, 24); bar(34, 432, 120, INK + 'CC', 12); bar(34, 456, 208, '#E2ECEC', 12); bar(34, 456, Math.max(12, 208 * k), done > .5 ? GREEN : TEAL, 12);
      box(34, 484, 208, 50, 17, done > .5 ? GREEN : TEAL); icon(done > .5 ? 'checks' : 'check', 138, 509, 34, '#fff'); tap(170, 515, blink(t, 5.5, 6.4, .2));
    });
    const s = done > 0 ? pop(t, 6.5, .5) : 0; if (s > 0) [0, 1].forEach(i => at(140 + i * 440, 300, s, () => { shadow(20, 6, '#0008', () => dot(0, 0, 42, '#fff')); face(0, 0, 36, i); dot(28, 28, 16, GREEN); icon('check', 28, 28, 22, '#fff'); }));
  },
  function timer(t) {
    const k = clamp((t - .9) / 3.2), ask = go(t, 4.2, 4.5) * (1 - go(t, 6.4, 6.7)), late = go(t, 6.5, 6.8), left = Math.ceil(30 * (1 - k));
    phone(PX, PY, .98, go(t, 0, .5), () => {
      bar(26, 58, 112, INK, 16); ring(138, 218, 92, 16, '#E2ECEC'); ring(138, 218, 92, 16, late > .5 ? '#8F5200' : TEAL, late > .5 ? 1 : 1 - k);
      if (late > .5) icon('text', 138, 222, 74, '#8F5200'); else word(String(left).padStart(2, '0') + ':00', 138, 218, 48, INK);
      card(16, 356, 244, 72); face(56, 392, 22, 0); face(86, 392, 22, 1); bar(124, 378, 100, INK + 'CC'); bar(124, 398, 70); box(16, 452, 244, 56, 18, TEAL); icon('check', 138, 480, 34, '#fff');
      if (ask > 0) { c.globalAlpha = ask; c.fillStyle = '#061820B0'; c.fillRect(0, 0, 276, 566); at(138, 270, mix(.9, 1, ask), () => { box(-116, -112, 232, 224, 28, '#fff'); const w = 1 + .05 * Math.sin(t * 9); dot(0, -44, 38 * w, '#FCE3C5'); word('?', 0, -44, 50, '#8A4B14'); box(-92, 30, 184, 56, 18, TEAL); icon('check', 0, 58, 34, '#fff'); }); c.globalAlpha = 1; }
    });
    for (let i = 0; i < 2; i++) message(360, 316, 130 + i * 460, 250, clamp((t - 6.9) / 1 - i * .14), 1.05);
    for (let i = 0; i < 2; i++) { const s = pop(t, 8 + i * .15, .45); if (s > 0) at(130 + i * 460, 350, s, () => { shadow(20, 6, '#0008', () => dot(0, 0, 40, '#fff')); face(0, 0, 34, i); }); }
  },
  function reached(t) {
    const safe = go(t, 5.7, 6.1);
    phone(PX, PY, .98, go(t, 0, .5), () => {
      box(12, 50, 252, 104, 28, safe > .5 ? '#17643A' : RED); bar(34, 84, 104, '#fff', 15); bar(34, 110, 76, '#ffffffa0'); const n = go(t, 1, 3.4); ring(212, 102, 30, 8, '#ffffff40'); ring(212, 102, 30, 8, '#fff', n); if (n > .98) icon('check', 212, 102, 34, '#fff');
      for (let i = 0; i < 3; i++) {
        const y = 180 + i * 90, sent = pop(t, 1.1 + i * .7, .4), got = go(t, 2.6 + i * .7, 2.9 + i * .7); card(16, y, 244, 76); face(56, y + 38, 24, i); bar(94, y + 24, [86, 70, 96][i], INK + 'CC', 12); bar(94, y + 45, [58, 74, 50][i]);
        if (sent > 0) at(228, y + 38, sent, () => { dot(0, 0, 19, got > .5 ? '#DFF0E4' : '#E2ECEC'); icon(got > .5 ? 'checks' : 'check', 0, 0, 25, got > .5 ? GREEN : '#4A5C5E'); });
      }
      box(16, 470, 244, 64, 20, GREEN); icon('checks', 138, 502, 38, '#fff'); tap(180, 508, blink(t, 5.2, 6.2, .2));
    });
  },
  function end(t) {
    const g = c.createRadialGradient(360, 380, 40, 360, 380, 380); g.addColorStop(0, '#FFCF7A38'); g.addColorStop(1, '#FFCF7A00'); c.globalAlpha = go(t, .4, 1.8); c.fillStyle = g; c.fillRect(0, 0, W, H); c.globalAlpha = 1;
    [0, 1, 2, 3].forEach(i => { const a = -Math.PI / 2 + i * Math.PI / 2 + .78 + .05 * Math.sin(t), r = 218, s = pop(t, 1.1 + i * .22, .5); if (s <= 0) return; const x = 360 + Math.cos(a) * r, y = 380 + Math.sin(a) * r; c.globalAlpha = .5 * go(t, 1.2 + i * .22, 1.8 + i * .22); road([[360, 380], [x, y]], 4, LAMP); c.globalAlpha = 1; at(x, y, s, () => { shadow(24, 8, '#0008', () => dot(0, 0, 50, '#fff')); face(0, 0, 43, i); }); });
    logo(360, 380, 2.4 * pop(t, .2, .8));
  },
];
const LIGHTS = [6, 9, 13, 16, 19, 22, 25, 60];

export function draw(ctx, time) {
  c = ctx; let n = STARTS.length - 1; while (STARTS[n] > time) n--;
  const t = time - STARTS[n], len = (STARTS[n + 1] ?? END) - STARTS[n], before = n ? LIGHTS[n - 1] : 0;
  town(time, mix(before, LIGHTS[n], clamp(t / (len * (n === 7 ? .5 : .75)))));
  const out = n < STARTS.length - 1 ? 1 - go(t, len - .4, len) : 1;
  c.save(); c.globalAlpha = out; const s = mix(.97, 1, out); c.translate(W / 2, H / 2); c.scale(s, s); c.translate(-W / 2, -H / 2);
  // Parts set globalAlpha themselves, so a scene is drawn apart and then faded as a whole.
  if (out < 1) { const o = draw.layer ??= new OffscreenCanvas(W, H), x = o.getContext('2d'); x.clearRect(0, 0, W, H); c = x; SCENES[n](t); ctx.drawImage(o, 0, 0); } else SCENES[n](t);
  ctx.restore();
}
