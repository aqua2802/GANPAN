// Exports the HTML prototype's card data to the Android app's assets.
//   node tools/export_content.mjs
// Shared (license-clear) cards go to android/app/src/main/assets/content/.
// Private coursework mock cards (git-ignored) go to android/app/src/coursework/assets/content-private/.
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';

const ROOT = path.resolve(path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1')), '..');
const PROTO = path.join(ROOT, 'design', 'prototype');
const OUT_SHARED = path.join(ROOT, 'android', 'app', 'src', 'main', 'assets', 'content');
const OUT_PRIVATE = path.join(ROOT, 'android', 'app', 'src', 'coursework', 'assets', 'content-private');

const html = fs.readFileSync(path.join(PROTO, 'index.html'), 'utf8');
const grab = (start, end) => {
  const a = html.indexOf(start);
  if (a < 0) throw new Error('missing ' + start);
  const b = html.indexOf(end, a);
  return html.slice(a, b + end.length);
};
const ctx = { window: {} };
vm.createContext(ctx);
vm.runInContext(
  grab('const DECKS=[', '\n];') + '\n' + grab('const CARDS=[', '\n];') + '\n' +
  grab('const PHOTOS=', '};\n') + '\n' + grab('const SIGNS=', '};\n') +
  '\nthis.DECKS=DECKS;this.CARDS=CARDS;this.PHOTOS=PHOTOS;this.SIGNS=SIGNS;', ctx);
for (const f of ['private-deck.js', 'private-deck-2.js', 'private-deck-3.js', 'private-deck-4.js']) {
  const p = path.join(PROTO, f);
  if (fs.existsSync(p)) vm.runInContext(fs.readFileSync(p, 'utf8'), ctx);
}
const PD = ctx.window.PRIVATE_DECK || { cards: [], photos: {}, signs: {} };
const cards = [...ctx.CARDS, ...PD.cards];
const photos = { ...ctx.PHOTOS, ...PD.photos };
const signs = { ...ctx.SIGNS, ...PD.signs };

// same as quadOf() in the prototype: box + ang -> four corners (fractions)
function quadOf(p) {
  if (p.quad) return p.quad;
  const [fx, fy, fw, fh] = p.box, a = (p.ang || 0) * Math.PI / 180, c = Math.cos(a), s = Math.sin(a);
  const cx = (fx + fw / 2) * p.w, cy = (fy + fh / 2) * p.h, hw = fw * p.w / 2, hh = fh * p.h / 2;
  return [[-hw, -hh], [hw, -hh], [hw, hh], [-hw, hh]].map(([x, y]) =>
    [+((cx + x * c - y * s) / p.w).toFixed(4), +((cy + x * s + y * c) / p.h).toFixed(4)]);
}

// real pixel size from the JPEG header (photos were resized to 1080px)
function jpegSize(file) {
  const b = fs.readFileSync(file);
  if (b.readUInt32BE(0) === 0x89504e47) return { w: b.readUInt32BE(16), h: b.readUInt32BE(20) }; // a few files are PNG
  let i = 2;
  while (i < b.length) {
    if (b[i] !== 0xff) { i++; continue; }
    const m = b[i + 1];
    if (m >= 0xc0 && m <= 0xcf && m !== 0xc4 && m !== 0xc8 && m !== 0xcc) return { w: b.readUInt16BE(i + 7), h: b.readUInt16BE(i + 5) };
    i += 2 + b.readUInt16BE(i + 2);
  }
  throw new Error('no size in ' + file);
}

// Japanese lives in tools/content_ja.json (D-39), keyed by card id; cards without an entry stay null (English fallback)
const JA = JSON.parse(fs.readFileSync(path.join(ROOT, 'tools', 'content_ja.json'), 'utf8'));
const lang = (en, ja) => ({ en: en ?? null, ja: ja ?? null });
const reading = kana => (kana ? { ja: kana } : {});
const prio = JSON.parse(fs.readFileSync(path.join(ROOT, 'tools', 'priorities.json'), 'utf8'));
const essentialGroup = {};
for (const [g, ids] of Object.entries(prio.essential)) ids.forEach((id, i) => { essentialGroup[id] = { g, i } });
const coreIds = new Set(prio.core);
const order = {};
const out = { shared: [], private: [] };
for (const c of cards) {
  const p = photos[c.id];
  if (!p) throw new Error('no photo for ' + c.id);
  const isPrivate = !!p.private;
  const src = path.join(PROTO, p.src);
  const { w, h } = jpegSize(src);
  const g = signs[c.id];
  order[c.deck] = (order[c.deck] || 0) + 1;
  const img = 'images/' + path.basename(p.src);
  const j = JA.cards[c.id] || {};
  if (j.sign && !g) throw new Error('content_ja.json has a sign for ' + c.id + ' but the card has none');
  const card = {
    id: c.id, deck: c.deck, order: order[c.deck], difficulty: c.d,
    priority: essentialGroup[c.id] ? 'essential' : coreIds.has(c.id) ? 'core' : 'general',
    essentialGroup: essentialGroup[c.id]?.g ?? null,
    essentialOrder: essentialGroup[c.id]?.i ?? null,
    ko: c.ko, romanization: c.rom, reading: reading(j.kana), meaning: lang(c.en, j.meaning), tags: c.tags || [],
    exampleKo: c.exk, example: lang(c.exe, j.example), tip: c.tip ? lang(c.tip, j.tip) : null,
    sign: g ? { ko: g[0], romanization: g[1], reading: reading(j.sign?.kana), meaning: lang(g[2], j.sign?.meaning) } : null,
    image: { path: img, w, h, quads: p.quads || [quadOf(p)] },
    credit: isPrivate ? { author: null, license: null, url: p.page || null, private: true }
      : { author: p.author, license: p.license, url: p.page, private: false },
    audio: { word: `audio/${c.id}_word.mp3`, example: `audio/${c.id}_ex.mp3` },
  };
  const dir = isPrivate ? OUT_PRIVATE : OUT_SHARED;
  fs.mkdirSync(path.join(dir, 'images'), { recursive: true });
  fs.mkdirSync(path.join(dir, 'audio'), { recursive: true });
  fs.copyFileSync(src, path.join(dir, img));
  for (const k of ['word', 'ex']) {
    const a = path.join(PROTO, 'audio', `${c.id}_${k}.mp3`);
    if (fs.existsSync(a)) fs.copyFileSync(a, path.join(dir, 'audio', `${c.id}_${k}.mp3`));
    else console.warn('missing audio', a);
  }
  (isPrivate ? out.private : out.shared).push(card);
}

const decks = ctx.DECKS.map((d, i) => ({ id: d.id, order: i + 1, ko: d.ko, title: lang(d.name, JA.decks[d.id]) }));
for (const id of Object.keys(JA.cards)) if (!cards.some(c => c.id === id)) throw new Error('content_ja.json has unknown card ' + id);
const write = (dir, list, withDecks) => {
  fs.mkdirSync(dir, { recursive: true });
  const doc = { contentVersion: 1, ...(withDecks ? { decks } : {}), cards: list };
  fs.writeFileSync(path.join(dir, 'cards.json'), JSON.stringify(doc, null, 1));
};
write(OUT_SHARED, out.shared, true);
if (out.private.length) write(OUT_PRIVATE, out.private, false);
console.log(`shared ${out.shared.length} cards, private ${out.private.length} cards`);
