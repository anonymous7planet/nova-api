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
  // 왼쪽 메뉴를 새 기획의 묶음으로 바꿔 찍는다 (아직 구현 전)
  if (which === 'admin') await p.evaluate('globalThis.__name = (f) => f'); // tsx가 넣는 함수 이름 표시용 코드가 브라우저에 없어서
  if (which === 'admin') await p.evaluate((manager: boolean) => {
    const a = document.querySelector('a[href="/members"]'); if (!a) return;
    const li: any = a.closest('li') || a, list: any = li.parentElement, group: any = list.parentElement, items: any[] = [...list.children];
    const texts = (el: any) => { const w = document.createTreeWalker(el, NodeFilter.SHOW_TEXT), out: any[] = []; let x; while ((x = w.nextNode())) if (x.textContent!.trim()) out.push(x); return out; };
    const rest = items.filter((x) => x !== li && !x.querySelector('a[href="/manual-matchings"]') && !x.matches('a[href="/manual-matchings"]'));
    const menu: any[] = [['승인 관리', ['회원가입·소개팅', ...(manager ? [] : ['맞선', '반려 요청·이의'])]], ['회원 관리', ['일반회원', '소개팅 회원', ...(manager ? [] : ['맞선 회원'])]], ...(manager ? [] : [['맞선 운영', ['보증금', '수동 매칭']]]), ['모임 운영', ['모임 관리', '노쇼 이의', '모임 이용 제한']], ['신고·운영', rest]];
    const plain = rest.find((x) => !x.matches('[aria-current]') && !x.querySelector('[aria-current]')) ?? rest[0]; // 선택된 메뉴는 복사하지 않는다
    for (const [title, names] of menu) {
      const g = group.cloneNode(true), l = g.querySelector(list.tagName.toLowerCase());
      const head = texts(g).find((n: any) => !l.contains(n)); if (head) head.textContent = title;
      l.replaceChildren(...names.map((t: any) => { if (typeof t !== 'string') return t.cloneNode(true); const c = (t === '일반회원' ? li : plain).cloneNode(true); texts(c).pop().textContent = t; return c; }));
      group.before(g);
    }
    group.remove();
  }, o.role === 'ROLE_MANAGER');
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
