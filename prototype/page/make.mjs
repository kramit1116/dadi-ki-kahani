// node make.mjs <folder>   Writes a made-up collection the way the app would export it. The voice is a machine (espeak-ng) and the laugh is made of noise:
// they stand in for a person only so that the page has something to draw. Needs espeak-ng and ffmpeg.
import { execFileSync } from 'node:child_process';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
const out = process.argv[2], RATE = 22050; mkdirSync(`${out}/audio`, { recursive: true });
const run = (c, ...a) => execFileSync(c, a, { maxBuffer: 1 << 28 }), rand = ((s) => () => ((s = (s * 16807) % 2147483647) / 2147483647))(7);
const say = (text, speed) => new Float32Array(new Int16Array(new Uint8Array(run('sh', '-c', `espeak-ng -v hi+f3 -s ${speed} --stdout "$0" | ffmpeg -loglevel error -i - -ar ${RATE} -ac 1 -f s16le -`, text)).buffer)).map((v) => v / 32768);
const quiet = (s) => new Float32Array(Math.round(s * RATE)).map(() => (rand() - 0.5) * 0.004);
const laugh = () => { const a = quiet(1.9); for (let k = 0; k < 8; k++) { const at = (0.12 + k * 0.2) * RATE, f = 330 - k * 14; for (let i = 0; i < 0.13 * RATE; i++) a[Math.floor(at + i)] += Math.sin(Math.PI * i / (0.13 * RATE)) ** 2 * (0.62 - k * 0.055) * (Math.sin(2 * Math.PI * f * i / RATE) * 0.6 + (rand() - 0.5) * 0.8); } return a; };
const join = (...p) => { const a = new Float32Array(p.reduce((n, x) => n + x.length, 0)); let i = 0; for (const x of p) { a.set(x, i); i += x.length; } return a; };
const PEOPLE = [{ id: 'sita', hi: 'सीता देवी', en: 'Sita Devi', born: 1941, says: 'दादी' }, { id: 'ram', hi: 'रामेश्वर', en: 'Rameshwar', born: 1936, gone: 2004, says: 'दादा' }, { id: 'usha', hi: 'उषा', en: 'Usha', born: 1966, says: 'बुआ', of: 'sita' }, { id: 'anil', hi: 'अनिल', en: 'Anil', born: 1963, says: 'पापा', of: 'sita' }, { id: 'pihu', hi: 'पीहू', en: 'Pihu', born: 1998, of: 'anil' }];
const STORIES = [
  { n: 1, who: 'sita', dye: 0, on: '14 नवंबर 2026', tongue: 'मगही', hi: 'बारिश में घर की महक कैसी होती थी?', en: 'What did the house smell like in the rain?', words: 'छत टपकती थी, और माँ हर जगह बर्तन रख देती थीं।', marks: [[2.2, 'बर्तनों की आवाज़']], sound: () => join(quiet(0.4), laugh(), quiet(0.7), say('अरे, मिट्टी की महक आती थी। छत टपकती थी, और माँ हर जगह बर्तन रख देती थीं।', 125), quiet(1.4), say('हम भाई बहन उन बर्तनों की आवाज़ गिनते थे। सबसे ज़ोर से पीतल वाला बोलता था।', 130), quiet(0.9), laugh(), say('एक बार तो मैं गिनते गिनते सो गई।', 120), quiet(1)) },
  { n: 2, who: 'sita', dye: 1, on: '14 नवंबर 2026', tongue: 'मगही', hi: 'पहली बार रेल में कब बैठीं?', en: 'When were you first on a train?', words: 'गया से पटना। खिड़की वाली जगह के लिए झगड़ा हुआ।', marks: [], sound: () => join(quiet(1.6), say('गया से पटना। मैं दस साल की थी।', 118), quiet(2.1), say('खिड़की वाली जगह के लिए झगड़ा हुआ। भैया जीत गए, पर रास्ते भर मुझे बताते रहे कि बाहर क्या दिख रहा है।', 132), quiet(1.2)) },
  { n: 3, who: 'usha', dye: 2, on: '15 नवंबर 2026', tongue: 'हिन्दी', hi: 'दादाजी किस बात पर हँसते थे?', en: 'What made Grandfather laugh?', words: 'अपने ही चुटकुलों पर, सुनाने से पहले।', marks: [], sound: () => join(quiet(0.5), say('अपने ही चुटकुलों पर।', 125), laugh(), quiet(0.5), say('सुनाने से पहले ही हँस देते थे, तो चुटकुला कभी पूरा हुआ ही नहीं।', 135), quiet(1)) },
];
const DYES = ['#a83a2c', '#27466b', '#b5750f', '#3f6146'], CLOTH = ['#f1e4cb', '#e9dcc6', '#f3e8d6', '#e6dfc9'], esc = (s) => s.replace(/[&<>"]/g, (c) => `&#${c.charCodeAt(0)};`);
/** The voice as running stitch: eight stitches a second. A loud moment is a tall stitch, silence a small flat one. Nothing is left out, least of all the quiet. */
function stitches(a, dye, wide) {
  const step = RATE / 8, n = Math.ceil(a.length / step), per = wide, rows = Math.ceil(n / per), H = 34, W = per * 6 + 12, loud = [];
  for (let i = 0; i < n; i++) { let s = 0, c = 0; for (let k = i * step | 0; k < Math.min(a.length, (i + 1) * step); k++) { s += a[k] * a[k]; c++; } loud.push(Math.sqrt(s / Math.max(1, c))); }
  const top = [...loud].sort((x, y) => x - y)[Math.floor(n * 0.97)]; let d = '', holes = '';
  loud.forEach((v, i) => { const x = 8 + (i % per) * 6, y = 18 + Math.floor(i / per) * H, h = Math.min(1, v / top) ** 0.7 * 13; d += h < 1.2 ? `M${x} ${y}h3.4` : `M${x} ${(y + h).toFixed(1)}L${x + 3} ${(y - h).toFixed(1)}`; });
  return `<svg viewBox="0 0 ${W} ${rows * H}" data-n="${n}" data-per="${per}" aria-hidden="true"><path class="chalk" d="${d}"/><path class="thread" stroke="${dye}" d="${d}"/></svg>`;
}
const font = (n) => readFileSync(new URL(`node_modules/@fontsource/tiro-devanagari-hindi/files/tiro-devanagari-hindi-${n}-400-normal.woff2`, import.meta.url)).toString('base64');
const clock = (s) => `${Math.floor(s / 60)}:${String(Math.round(s % 60)).padStart(2, '0')}`, person = (id) => PEOPLE.find((p) => p.id === id);
let patches = '';
for (const s of STORIES) {
  const a = s.sound(), file = `audio/${String(s.n).padStart(3, '0')}-${s.who}.m4a`, pcm = `${out}/x.raw`; writeFileSync(pcm, new Uint8Array(new Int16Array(a.map((v) => Math.max(-1, Math.min(1, v)) * 32767)).buffer)); run('ffmpeg', '-loglevel', 'error', '-y', '-f', 's16le', '-ar', String(RATE), '-ac', '1', '-i', pcm, '-c:a', 'aac', '-b:a', '96k', `${out}/${file}`); run('rm', pcm);
  s.file = file; const secs = a.length / RATE;
  patches += `<article class="patch" id="${s.n}" style="--cloth:${CLOTH[s.dye]};--dye:${DYES[s.dye]}"><p class="n">${s.n}</p><h3><span lang="hi">${esc(s.hi)}</span><span lang="en">${esc(s.en)}</span></h3><p class="who">${person(s.who).hi} · ${s.tongue} · ${s.on} · ${clock(secs)}</p><div class="cloth">${stitches(a, DYES[s.dye], 48)}</div><audio controls preload="none" src="${file}" aria-label="${s.n}. ${esc(s.hi)}"></audio>${s.marks.map(([t, w]) => `<p class="mark"><a href="${file}#t=${t}" data-t="${t}">${clock(t)} ${esc(w)}</a></p>`).join('')}<p class="words" lang="hi">“${esc(s.words)}”</p></article>`;
}
const leaf = (p) => { const own = STORIES.find((s) => s.who === p.id), kids = PEOPLE.filter((k) => k.of === p.id); return `<li>${own ? `<a class="hear" href="#${own.n}" data-story="${own.n}">` : '<span class="hear still">'}<b>${p.hi}</b><small>${p.born}${p.gone ? ` – ${p.gone}` : ''}${own ? ' · सुनिए' : ''}</small>${own ? '</a>' : '</span>'}${kids.length ? `<ul>${kids.map(leaf).join('')}</ul>` : ''}</li>`; };
writeFileSync(`${out}/index.html`, `<!doctype html><html lang="hi"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>सीता देवी की कहानियाँ</title><style>
@font-face{font-family:T;src:url(data:font/woff2;base64,${font('devanagari')});unicode-range:U+0900-097F,U+200C-200D,U+25CC}@font-face{font-family:T;src:url(data:font/woff2;base64,${font('latin')})}
*{box-sizing:border-box}body{margin:0;background:#e0d3b8;color:#2b2320;font:19px/1.5 T,serif}main,header{max-width:1100px;margin:auto;padding:20px}
header{padding-top:48px}h1{font-size:clamp(2.2rem,8vw,4rem);line-height:1.15;margin:0;font-weight:400}h2{font-weight:400;font-size:1.7rem;margin:40px 0 12px}
.quilt{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,430px),1fr));gap:0;outline:2px dashed #a83a2c;outline-offset:-9px}
.patch{background:var(--cloth);padding:28px 26px 22px;position:relative;scroll-margin:12px;border:1px solid #0001;background-image:repeating-linear-gradient(0deg,#0000 0 2px,#8a6a3a0d 2px 3px),repeating-linear-gradient(90deg,#0000 0 2px,#8a6a3a0d 2px 3px)}
.n{position:absolute;right:26px;top:14px;margin:0;font-size:2.6rem;line-height:1;color:var(--dye)}h3{margin:0 60px 4px 0;font-weight:400;font-size:1.45rem;line-height:1.3}h3 span{display:block}h3 [lang=en]{font-size:1rem;color:#5a4a40}
.who{margin:0;color:#5a4a40;font-size:.95rem}.cloth{margin:16px 0 8px;cursor:pointer}svg{display:block;width:100%}path{fill:none;stroke-width:2.1;stroke-linecap:round}.chalk{stroke:#b9a27a}.thread{stroke-width:2.4}
.js .thread{clip-path:var(--done,inset(0 100% 100% 0))}audio{width:100%;height:48px}.mark{margin:8px 0 0}a{color:#7a2419}.words{margin:10px 0 0;font-size:1.1rem}
.tree ul{list-style:none;margin:0;padding:0 0 0 30px;border-left:2px dashed #27466b}.tree>ul{padding:0;border:0}.tree li{padding:6px 0}.hear{display:inline-flex;flex-direction:column;min-height:56px;padding:8px 18px;background:#f3e8d6;color:#2b2320;text-decoration:none;border:2px solid #27466b;line-height:1.3}.still{border-style:dashed;border-color:#8a7a66}.hear b{font-weight:400;font-size:1.25rem}small{font-size:.9rem;color:#5a4a40}
:focus-visible{outline:4px solid #27466b;outline-offset:3px}
@media print{body{background:#fff;font-size:12pt}.tree,audio,.mark a::after{display:none}.quilt{display:block;outline:0}.patch{break-inside:avoid;background:#fff;border:0;border-bottom:1pt dashed #999;padding:12pt 0}.js .thread{clip-path:none}.chalk{display:none}a{color:inherit;text-decoration:none}header p.book{display:block}}.book{display:none}
</style><header><h1>सीता देवी की कहानियाँ</h1><p>और उनके अपनों की। यह पन्ना और आवाज़ें इसी फ़ोल्डर में हैं। किसी ऐप या इंटरनेट की ज़रूरत नहीं।</p><p class="book">हर कहानी का एक नंबर है। फ़ोल्डर का पन्ना खोलिए और वही नंबर सुनिए।</p></header><main><h2>परिवार</h2><div class="tree"><ul>${PEOPLE.filter((p) => !p.of).map(leaf).join('')}</ul></div><h2>कहानियाँ</h2><div class="quilt">${patches}</div></main><script>
document.documentElement.classList.add('js');const all=[...document.querySelectorAll('audio')];
all.forEach(function(a){var p=a.closest('.patch'),s=p.querySelector('svg'),n=+s.dataset.n,per=+s.dataset.per,rows=Math.ceil(n/per),th=p.querySelector('.thread');
function sew(){var at=(a.currentTime/(a.duration||1))*n,r=Math.floor(at/per),x=8+(at%per)*6,W=per*6+12,H=34;th.style.setProperty('--done','path("M0 0H'+W+'V'+r*H+'H'+x+'V'+(r+1)*H+'H0Z")');if(!a.paused)requestAnimationFrame(sew)}
a.addEventListener('play',function(){all.forEach(function(b){if(b!==a)b.pause()});sew()});a.addEventListener('seeked',sew);
p.querySelector('.cloth').onclick=function(e){var b=s.getBoundingClientRect(),i=Math.floor((e.clientY-b.top)/b.height*rows)*per+((e.clientX-b.left)/b.width*(per*6+12)-8)/6;function go(){a.currentTime=Math.max(0,i/n*a.duration);a.play()}a.readyState?go():(a.addEventListener('loadedmetadata',go,{once:true}),a.load())};
p.querySelectorAll('[data-t]').forEach(function(m){m.onclick=function(e){e.preventDefault();a.currentTime=+m.dataset.t;a.play()}})});
document.querySelectorAll('[data-story]').forEach(function(h){h.addEventListener('click',function(){document.getElementById(h.dataset.story).querySelector('audio').play()})});
</script></html>`);
