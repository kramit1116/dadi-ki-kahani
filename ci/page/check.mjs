// Opens an exported folder straight from the disk, as a grandchild would, and checks it:
//   node check.mjs <folder> <shots> <results.json>
import { createRequire } from 'node:module';
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { resolve } from 'node:path';
const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(require('node:child_process').execSync('npm root -g').toString().trim() + '/playwright')); }
const [folder, shots, results] = process.argv.slice(2);
mkdirSync(shots, { recursive: true });
const url = `file://${resolve(folder, 'index.html')}`;
const axe = readFileSync(require.resolve('axe-core/axe.min.js'), 'utf8');
const browser = await chromium.launch({ args: ['--autoplay-policy=no-user-gesture-required'] });
const problems = [], out = {};
const expect = (ok, what) => { if (!ok) problems.push(what); };

async function open(opts) {
  const context = await browser.newContext(opts);
  const page = await context.newPage();
  const fetched = [];
  page.on('request', (r) => { if (!r.url().startsWith('file:') && !r.url().startsWith('data:')) fetched.push(r.url()); });
  page.on('pageerror', (e) => problems.push(`script error: ${e.message}`));
  await page.goto(url);
  await page.evaluate(() => document.fonts.ready).catch(() => {});
  return { context, page, fetched };
}

for (const [name, width, height] of [['phone', 390, 844], ['tablet', 820, 1100], ['desk', 1440, 900]]) {
  for (const js of [true, false]) {
    const { context, page, fetched } = await open({ viewport: { width, height }, javaScriptEnabled: js });
    const wide = await page.evaluate(() => document.documentElement.scrollWidth);
    expect(wide <= width, `${name} ${js ? '' : 'no script '}scrolls sideways: ${wide}`);
    expect(fetched.length === 0, `went to the network: ${fetched}`);
    expect(await page.locator('article.patch').count() === await page.locator('audio').count(), 'a story without a player');
    await page.screenshot({ path: `${shots}/${name}${js ? '' : '-noscript'}.png`, fullPage: true });
    if (js) {
      await page.addScriptTag({ content: axe });
      const v = await page.evaluate(async () => (await axe.run()).violations.map((x) => `${x.id}: ${x.nodes.length} ${x.nodes[0].target}`));
      out[`axe_${name}`] = v.length;
      v.forEach((x) => problems.push(`axe ${name} ${x}`));
    }
    await context.close();
  }
}
{ // Twice the size of letters on a narrow phone.
  const { context, page } = await open({ viewport: { width: 320, height: 700 } });
  await page.addStyleTag({ content: 'html{font-size:200%}' });
  const wide = await page.evaluate(() => document.documentElement.scrollWidth);
  expect(wide <= 320, `200% text scrolls sideways: ${wide}`);
  await page.screenshot({ path: `${shots}/large.png`, fullPage: true });
  await context.close();
}
{ // It plays, the thread follows, a mark jumps, and the tree speaks.
  const { context, page } = await open({ viewport: { width: 820, height: 1100 } });
  const played = await page.evaluate(async () => {
    const a = document.querySelector('[id="2"] audio') || document.querySelectorAll('audio')[1];
    await a.play(); await new Promise((r) => setTimeout(r, 2500));
    return { t: a.currentTime, d: a.duration, clip: a.closest('.patch').querySelector('.thread').style.getPropertyValue('--done') };
  });
  out.played_seconds = Math.round(played.t * 10) / 10;
  expect(played.t > 1 && played.d > 5 && played.clip.startsWith('path('), `does not play: ${JSON.stringify(played)}`);
  await page.locator('[id="2"]').screenshot({ path: `${shots}/playing.png` });
  const mark = page.locator('[data-t]').first();
  if (await mark.count()) { await mark.click(); await page.waitForTimeout(300); expect(await page.evaluate(() => [...document.querySelectorAll('audio')].some((a) => !a.paused && a.currentTime >= 2)), 'the mark does not jump'); }
  await page.locator('a.hear').first().click(); await page.waitForTimeout(600);
  expect(await page.evaluate(() => [...document.querySelectorAll('audio')].filter((a) => !a.paused).length) === 1, 'the tree does not speak, or two speak at once');
  await page.emulateMedia({ media: 'print' });
  await page.pdf({ path: `${shots}/print.pdf`, format: 'A4' });
  await context.close();
}
await browser.close();
out.problems = problems;
if (results) writeFileSync(results, JSON.stringify(out, null, 1) + '\n');
console.log(JSON.stringify(out, null, 1));
process.exit(problems.length ? 1 : 0);
