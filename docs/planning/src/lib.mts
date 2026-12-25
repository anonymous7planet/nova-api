import { createRequire } from 'node:module';
import { pathToFileURL } from 'node:url';
import fs from 'node:fs';
const R = new URL('./', import.meta.url).pathname;
export async function open(which: 'app' | 'admin' | 'web') {
  const req = createRequire(process.cwd() + '/package.json');
  const { getResponse, http, HttpResponse } = await import(pathToFileURL(req.resolve('msw')).href);
  const { chromium } = createRequire(process.env.PLAYWRIGHT_FROM ?? '/opt/x.js')('playwright');
  const { handlers } = await import(process.cwd() + '/src/test/msw/handlers.ts');
  const { ok, tokenInfo } = await import(process.cwd() + '/src/test/msw/fixtures.ts');
  const A = 'http://localhost/api/auth/v1';
  const recorded = which === 'admin' ? JSON.parse(fs.readFileSync(R + 'admin-sample.json', 'utf8')) : {};
  let extraOf = (_role?: string): any[] => [];
  if (which === 'admin') {
    const { accessTokenOf } = await import(process.cwd() + '/src/test/msw/fixtures.ts');
    extraOf = (role = 'ROLE_SYSTEM') => {
    const tok = { ...tokenInfo(), accessToken: accessTokenOf(role) };
    return [
      http.post(A + '/login/admin', () => HttpResponse.json(ok({ loginId: 'admin01', name: '홍길동', tokenInfo: tok }))),
      http.post(A + '/token/refresh', () => HttpResponse.json(ok({ tokenInfo: tok }))),
    ];
    };
  }
  const browser = await chromium.launch();
  const base = 'http://localhost:' + { app: 3000, admin: 3001, web: 3002 }[which];
  const size = which === 'app' ? { width: 390, height: 844 } : { width: 1180, height: 760 };
  const missing = new Set<string>();
  async function page(opts: { login?: boolean; override?: any[]; role?: string } = {}) {
    const ctx = await browser.newContext({ viewport: size, locale: 'ko-KR', deviceScaleFactor: 2 });
    const p = await ctx.newPage();
    await p.route((u: URL) => u.pathname.startsWith('/api/'), async (route: any) => {
      const r = route.request(); const u = new URL(r.url());
      if (r.method() === 'GET' && recorded[u.pathname] && !u.pathname.startsWith('/api/system/v1/codes'))
        return route.fulfill({ status: 200, contentType: 'application/json', body: recorded[u.pathname] });
      const q = new Request('http://localhost' + u.pathname + u.search, { method: r.method(), headers: r.headers(), body: r.postData() ?? undefined });
      const res = await getResponse([...(opts.override ?? []), ...extraOf(opts.role), ...handlers], q);
      if (!res) { missing.add(r.method() + ' ' + u.pathname); return route.fulfill({ status: 404, contentType: 'application/json', body: '{}' }); }
      await route.fulfill({ status: res.status, contentType: 'application/json', body: await res.text() });
    });
    if (opts.login) {
      await p.goto(base + '/login', { waitUntil: 'networkidle', timeout: 180000 });
      const i = p.locator('input');
      await i.nth(0).fill(which === 'app' ? 'hong@example.com' : 'admin01'); await i.nth(1).fill('password1!'); await i.nth(1).press('Enter');
      await p.waitForTimeout(2500);
    }
    return { p, ctx };
  }
  return { page, base, browser, missing, size, http, HttpResponse, ok, A };
}
// 내용이 길면 창 높이를 늘려 전부 보이게 한다
export async function settle(p: any, which: string) {
  await p.waitForTimeout(1200);
  const extra = await p.evaluate(() => Math.max(document.documentElement.scrollHeight - innerHeight, 0, ...[...document.querySelectorAll('*')]
    .filter((e) => /(auto|scroll)/.test(getComputedStyle(e).overflowY) && !e.closest('nav,aside')).map((e) => e.scrollHeight - e.clientHeight)));
  const v = p.viewportSize();
  if (extra > 0) { await p.setViewportSize({ width: v.width, height: Math.min(v.height + extra, 2200) }); await p.waitForTimeout(600); }
  if (which !== 'app') await p.addStyleTag({ content: '.tsqd-open-btn-container,[class*="tsqd"]{display:none!important}' });
}
