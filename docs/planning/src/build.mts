import { open, settle } from './lib.mts';
import fs from 'node:fs';
import { execFileSync } from 'node:child_process';
const which = process.argv[2] as any;
const R = new URL('./', import.meta.url).pathname;
const D = process.env.OUT + '/';
const spec = (await import(R + which + '.mts')).default;
const env = await open(which);
const { http, HttpResponse, ok, A } = env;
const closed = [http.get(A + '/signup/availability', () => HttpResponse.json(ok({ maleAvailable: false, femaleAvailable: false, otherAvailable: false, dailyAvailable: true })))];
const waiting = [http.get(A + '/members/me/approval', () => HttpResponse.json(ok({ approval: 'WAITING', rejectedReason: null, rejectedAt: null })))];
const cache: any = {};
const pages: any[] = [];
for (const [section, id, name, path, o, marks] of spec) {
  const kind = (o.login || which === 'admin') && !o.out && !o.waiting ? 'in' : o.waiting ? 'wait' : o.closed ? 'closed' : 'out';
  const key = kind + (o.role ?? '');
  cache[key] ??= await env.page({ role: o.role, login: kind === 'in' || kind === 'wait', override: kind === 'wait' ? waiting : kind === 'closed' ? closed : [] });
  const p = cache[key].p;
  await p.setViewportSize(env.size);
  if (path.startsWith('CLICK:')) { await p.goto(env.base + '/notices'); await p.getByText(path.slice(6)).first().click(); await p.waitForLoadState('networkidle'); }
  else await p.goto(env.base + path + (o.q ?? ''), { waitUntil: 'networkidle', timeout: 180000 });
  await settle(p, which);
  if (o.full === false) await p.setViewportSize(env.size);
  if (which === 'admin') await p.evaluate(`(() => {
  const a = document.querySelector('a[href="/members"]'); if (!a) return;
  const li = a.closest('li') || a, list = li.parentElement, group = list.parentElement;
  const rest = Array.from(list.children).filter(function (x) { return x !== li; });
  function texts(el) { const w = document.createTreeWalker(el, NodeFilter.SHOW_TEXT); const out = []; let x; while ((x = w.nextNode())) if (x.textContent.trim()) out.push(x); return out; }
  const items = ['일반회원 관리', '소개팅 회원관리', '맞선 회원관리'].map(function (t, i) { const c = i ? li.cloneNode(true) : li; texts(c).pop().textContent = t; return c; });
  items.forEach(function (c) { list.appendChild(c); });
  const ops = group.cloneNode(true);
  const opsList = ops.querySelector(list.tagName.toLowerCase()); opsList.replaceChildren.apply(opsList, rest); group.after(ops);
  const meet = rest[0].cloneNode(true); texts(meet).pop().textContent = '모임 글 관리'; opsList.appendChild(meet);
  texts(ops).forEach(function (n) { if (n.textContent.trim() === '회원') n.textContent = '회원 운영'; });
  texts(group).forEach(function (n) { if (n.textContent.trim() === '회원') n.textContent = '회원관리'; });
})()`);
  const found: any[] = [];
  for (const [t, title, desc, pick] of marks) {
    const root = which === 'admin' && typeof t === 'string' && (await p.locator('main').count()) ? p.locator('main') : p;
    let loc = typeof t === 'string' ? root.getByText(new RegExp('^\\s*' + t.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '(\\s*\\*)?\\s*$'))
      : t.label ? p.getByLabel(t.label, { exact: true }) : p.locator(t.css);
    if (pick?.css) loc = p.locator(pick.css);
    const n = pick?.nth ?? t.nth ?? 0;
    const el = loc.nth(n);
    const b = (await el.count()) ? await el.boundingBox() : null;
    if (!b) console.log('NOTFOUND', id, JSON.stringify(t));
    found.push({ title, desc, b });
  }
  const img = await p.screenshot({ type: 'jpeg', quality: 82 });
  pages.push({ section, id, name, path: path.startsWith('CLICK') ? '/notices/{id}' : path, img, vw: p.viewportSize().width, vh: p.viewportSize().height, found });
  console.log('ok', id);
}
fs.writeFileSync(D + which + '.pages.json', JSON.stringify(pages.map((x) => ({ ...x, img: x.img.toString('base64') }))));
await env.browser.close();
