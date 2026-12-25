// Encodes the scenes with Chrome's own H.264 and AAC encoders and writes a plain MP4: index first, one key frame a second.
import {draw, W, H, FPS, END, STARTS} from './scenes.js';
const RATE = 44100, log = body => fetch('/log', {method: 'POST', body});

export async function make() {
  const sound = encodeSound(await compose()), picture = encodePicture();
  await fetch('/intro.mp4', {method: 'POST', body: mux(await picture, await sound)});
}

async function encodePicture() {
  const out = {samples: []}; let failed;
  const encoder = new VideoEncoder({
    output: (chunk, meta) => { if (meta?.decoderConfig?.description) out.config = new Uint8Array(meta.decoderConfig.description.slice(0)); const data = new Uint8Array(chunk.byteLength); chunk.copyTo(data); out.samples.push({data, key: chunk.type === 'key'}); },
    error: e => failed = e,
  });
  // Constrained baseline: plays on every phone the app supports, and frames stay in order.
  encoder.configure({codec: 'avc1.42e01f', width: W, height: H, framerate: FPS, bitrate: 440_000, hardwareAcceleration: 'prefer-software', latencyMode: 'quality', avc: {format: 'avc'}});
  const canvas = new OffscreenCanvas(W, H), c = canvas.getContext('2d', {alpha: false}), total = END * FPS;
  for (let i = 0; i < total; i++) {
    if (failed) throw failed;
    draw(c, i / FPS);
    const frame = new VideoFrame(canvas, {timestamp: Math.round(i * 1e6 / FPS), duration: Math.round(1e6 / FPS)});
    encoder.encode(frame, {keyFrame: i % FPS === 0 || STARTS.some(s => Math.round(s * FPS) === i)}); frame.close();
    while (encoder.encodeQueueSize > 8) await new Promise(r => setTimeout(r, 2));
    if (i % 450 === 0) log(`picture ${i} of ${total}`);
  }
  await encoder.flush(); return out;
}

/** Soft chords and small bells, written for this video. Deliberately calm: no siren, no alarm. */
function compose() {
  const ctx = new OfflineAudioContext(1, END * RATE, RATE), master = ctx.createGain(), low = ctx.createBiquadFilter();
  low.type = 'lowpass'; low.frequency.value = 2400; master.connect(low).connect(ctx.destination);
  master.gain.setValueAtTime(0, 0); master.gain.linearRampToValueAtTime(1.7, 2); master.gain.setValueAtTime(1.7, END - 3.5); master.gain.linearRampToValueAtTime(0, END - .1);
  const hz = n => 440 * 2 ** ((n - 69) / 12);
  const tone = (n, at, length, level, type = 'sine', attack = .02) => {
    if (at >= END) return; const o = ctx.createOscillator(), g = ctx.createGain(); o.type = type; o.frequency.value = hz(n); g.gain.setValueAtTime(0, at); g.gain.linearRampToValueAtTime(level, at + attack); g.gain.exponentialRampToValueAtTime(.0001, at + length); o.connect(g).connect(master); o.start(at); o.stop(at + length + .05);
  };
  const chords = [[50, 57, 62, 66, 69], [47, 54, 59, 62, 66], [43, 55, 59, 62, 67], [45, 57, 61, 64, 69]], bar = 4;
  for (let i = 0; i * bar < END; i++) {
    const notes = chords[i % 4]; notes.forEach((n, k) => tone(n, i * bar, 6.2, k ? .05 : .11, k ? 'triangle' : 'sine', 1.3));
    [0, 2, 4, 3].forEach((k, j) => tone(notes[k] + 12, i * bar + j, 1.9, .035));
  }
  const bell = (at, n = 81) => { tone(n, at, 1.3, .09); tone(n + 12, at, .7, .03); };
  STARTS.forEach(s => bell(s + .3, 78));
  for (let i = 0; i < 5; i++) bell(STARTS[1] + 8 + i * .45, 74 + i * 2);
  for (let i = 0; i < 4; i++) bell(STARTS[2] + .9 + i * .75, [74, 78, 81, 86][i]);
  [STARTS[3] + 5.6, STARTS[4] + 6, STARTS[6] + 5.7].forEach(s => { bell(s, 81); bell(s + .16, 86); });
  return ctx.startRendering();
}

async function encodeSound(buffer) {
  const out = {samples: []}; let failed;
  const encoder = new AudioEncoder({output: (chunk, meta) => { if (meta?.decoderConfig?.description) out.config = new Uint8Array(meta.decoderConfig.description.slice(0)); const data = new Uint8Array(chunk.byteLength); chunk.copyTo(data); out.samples.push({data, key: true}); }, error: e => failed = e});
  encoder.configure({codec: 'mp4a.40.2', sampleRate: RATE, numberOfChannels: 1, bitrate: 96_000});
  const pcm = buffer.getChannelData(0), size = 1024;
  for (let i = 0; i + size <= pcm.length; i += size) { const d = new AudioData({format: 'f32-planar', sampleRate: RATE, numberOfChannels: 1, numberOfFrames: size, timestamp: Math.round(i * 1e6 / RATE), data: pcm.slice(i, i + size)}); encoder.encode(d); d.close(); }
  await encoder.flush(); if (failed) throw failed;
  let peak = 0; for (const v of pcm) peak = Math.max(peak, Math.abs(v)); log('loudest point ' + peak.toFixed(2)); return out;
}

// ---- MP4 ----
const join = list => { const all = new Uint8Array(list.reduce((n, p) => n + p.length, 0)); let i = 0; for (const p of list) { all.set(p, i); i += p.length; } return all; };
const ascii = s => Uint8Array.from(s, x => x.charCodeAt(0)), u8 = (...n) => Uint8Array.from(n), zero = n => new Uint8Array(n);
const u16 = (...n) => join(n.map(x => u8(x >> 8 & 255, x & 255))), u32 = (...n) => { const b = new DataView(new ArrayBuffer(n.length * 4)); n.forEach((x, i) => b.setUint32(i * 4, x)); return new Uint8Array(b.buffer); };
const atom = (type, ...parts) => { const body = join(parts); return join([u32(body.length + 8), ascii(type), body]); };
const full = (type, version, flags, ...parts) => atom(type, u32(version << 24 | flags), ...parts);
const MATRIX = u32(0x10000, 0, 0, 0, 0x10000, 0, 0, 0, 0x40000000);

function mux(picture, sound) {
  const tracks = [
    {...picture, id: 1, scale: FPS * 512, step: 512, per: FPS / 2, media: full('vmhd', 0, 1, zero(8)), kind: 'vide', w: W, h: H, volume: 0,
      entry: atom('avc1', zero(6), u16(1), zero(16), u16(W, H), u32(0x480000, 0x480000, 0), u16(1), zero(32), u16(24, 0xffff), atom('avcC', picture.config))},
    {...sound, id: 2, scale: RATE, step: 1024, per: 22, media: full('smhd', 0, 0, zero(4)), kind: 'soun', w: 0, h: 0, volume: 0x100,
      entry: atom('mp4a', zero(6), u16(1), zero(8), u16(1, 16, 0, 0), u32(RATE * 65536), esds(sound.config))},
  ];
  // Picture and sound alternate in half-second pieces, so the phone reads the file from front to back.
  const pieces = [];
  for (const t of tracks) { t.chunks = []; for (let i = 0; i < t.samples.length; i += t.per) { const part = t.samples.slice(i, i + t.per), chunk = {time: i * t.step / t.scale, n: part.length, data: part.map(s => s.data)}; t.chunks.push(chunk); pieces.push(chunk); } }
  pieces.sort((a, b) => a.time - b.time);
  const head = atom('ftyp', ascii('isom'), u32(512), ascii('isomiso2avc1mp41')), length = moov(tracks).length; let at = head.length + length + 8;
  for (const p of pieces) { p.at = at; at += p.data.reduce((n, d) => n + d.length, 0); }
  return join([head, moov(tracks), atom('mdat', ...pieces.flatMap(p => p.data))]);
}
function moov(tracks) {
  const ms = t => Math.round(t.samples.length * t.step / t.scale * 1000);
  return atom('moov', full('mvhd', 0, 0, u32(0, 0, 1000, Math.max(...tracks.map(ms)), 0x10000), u16(0x100), zero(10), MATRIX, zero(24), u32(3)), ...tracks.map(t => atom('trak',
    full('tkhd', 0, 3, u32(0, 0, t.id, 0, ms(t)), zero(8), u16(0, 0, t.volume, 0), MATRIX, u32(t.w * 65536, t.h * 65536)),
    atom('mdia', full('mdhd', 0, 0, u32(0, 0, t.scale, t.samples.length * t.step), u16(0x55c4, 0)), full('hdlr', 0, 0, zero(4), ascii(t.kind), zero(13)),
      atom('minf', t.media, atom('dinf', full('dref', 0, 0, u32(1), full('url ', 0, 1))), atom('stbl', full('stsd', 0, 0, u32(1), t.entry),
        full('stts', 0, 0, u32(1, t.samples.length, t.step)),
        ...(t.kind === 'vide' ? [full('stss', 0, 0, (k => u32(k.length, ...k))(t.samples.flatMap((s, i) => s.key ? [i + 1] : [])))] : []),
        full('stsc', 0, 0, (r => u32(r.length, ...r.flat()))(t.chunks.flatMap((c, i) => i === 0 || c.n !== t.chunks[i - 1].n ? [[i + 1, c.n, 1]] : []))),
        full('stsz', 0, 0, u32(0, t.samples.length, ...t.samples.map(s => s.data.length))),
        full('stco', 0, 0, u32(t.chunks.length, ...t.chunks.map(c => c.at ?? 0)))))))));
}
function esds(config) {
  const tag = (id, ...p) => { const b = join(p); return join([u8(id, b.length), b]); };
  return full('esds', 0, 0, tag(3, u16(2), u8(0), tag(4, u8(0x40, 0x15, 0, 0, 0), u32(96000, 96000), tag(5, config)), tag(6, u8(2))));
}
