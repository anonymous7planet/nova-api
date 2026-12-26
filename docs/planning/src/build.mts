import { createRequire } from 'node:module';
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
  // 왼쪽 메뉴를 시안과 같은 아코디언으로 바꿔 찍는다 (아직 구현 전)
  if (which === 'admin' && !o.out) {
    const NOW: any = { inquiries: '문의 관리', 'guest-inquiries': '비회원 문의', faqs: 'FAQ', notices: '공지사항', displays: '팝업·배너', codes: '공통 코드', 'admin-accounts': '관리자 계정', 'admin-account-limit': '관리자 인원 제한', 'activity-logs': '활동 기록', settings: '설정', sanctions: '제재 관리' };
    const html = createRequire(import.meta.url)('./mock-admin.cjs').nav(NOW[path.split('/')[1]], o.role === 'ROLE_MANAGER');
    await p.locator('a[href="/matching-statistics"]').first().evaluate((el, html) => { (el.closest('nav') ?? el.closest('aside'))!.innerHTML = html; }, html);
  }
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
