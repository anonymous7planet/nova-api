const { chromium } = require('playwright'); const fs = require('fs'); const { execFileSync } = require('child_process');
const D = process.env.OUT + '/';
const { CSS } = require('./css.cjs'); const NEW = require('./mock-app.cjs'); const ADMIN_NEW = require('./mock-admin.cjs');
const esc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;');
const badge = (n, x, y) => `<i style="position:absolute;left:${Math.max(0, x - 11)}px;top:${Math.max(0, y - 11)}px;width:24px;height:24px;border-radius:12px;background:#e11d48;color:#fff;border:2px solid #fff;font:bold 12px/20px sans-serif;text-align:center">${n}</i>`;
// 지금 있는 화면에 앞으로 생길 변경
const CHANGE = {
  'APP-01': '심사 중·반려 회원도 로그인된다. 심사 중이면 APP-S4, 반려면 APP-S5로 간다.',
  'APP-11': '최소 장수: 친구찾기만 쓰면 1장, 소개팅·맞선을 쓰면 3장. 최대 5장.',
  'APP-12': 'APP-S4로 바뀐다. 승인제를 끄고 켜는 설정은 없어지고 항상 승인을 받는다.',
  'APP-13': '위에 모드 전환이 생긴다. 하루 3명까지 자동 소개이고 관리자가 이어 준 소개는 더해질 수 있다. 심사 중이면 APP-M7.',
  'APP-14': '맞선 회원은 "서류 확인", "소득 확인" 또는 "본인 입력"을 표시. "오늘 / 3일 이내 / 1주일 이내 접속" 표시(제안).',
  'APP-15': '고른 모드의 친구만 보인다. 요청도 모드별로 나눈다.',
  'APP-16': '고른 모드의 대화만 보인다.',
  'APP-18': '사유에 "금전 요구·사기", "영업·종교 권유" 추가. 모임·일정·댓글도 신고할 수 있다.',
  'APP-19': '모임·심사·보증금·미접속 알림 추가(notifications.md). 누르면 해당 화면으로 간다.',
  'APP-20': '모드 켜기·끄기(APP-N1), 내 모임(APP-N6), 내 보증금(APP-M9) 추가.',
  'APP-23': '항목마다 "상관없음"을 직접 고른다.',
  'APP-24': '소개팅·맞선 바꾸기는 신청과 승인을 거친다(APP-M1). 이 화면은 APP-N1로 합친다.',
  'APP-25': '알림을 모임 / 친구·채팅 / 소개 / 안내로 나눠 끄고 켠다. 계정·보증금·미접속 안내는 끌 수 없다.',
  'APP-35': '맡긴 보증금이 있으면 반환 안내를 보여 준다. 모임장이면 모임이 끝난다고 알린다.',
  'ADM-02': '할 일은 ADM-T1로 바뀐다. 이용 서비스 분포에 친구찾기 추가.',
  'ADM-03': '소개팅·맞선만 대상. 모임·심사 지표는 ADM-N4.',
  'ADM-05': 'ADM-N2로 바뀐다.',
  'ADM-06': '신고 대상에 모임·일정·댓글 추가. 상대의 동호회 직책을 함께 보여 준다.',
  'ADM-07': '사유 2개 추가. 맞선 회원의 신고를 확정하면 보증금 차감으로 이어진다(ADM-D2).',
  'ADM-09': '"가입 승인제" 켜기·끄기와 기타 성별 정원을 없앤다. 심사는 ADM-A1.',
  'ADM-R1': '할 일에 보증금 몰수가 추가된다.',
  'ADM-R2': '승인 관리·맞선 운영·모임 운영 메뉴를 모두 쓴다. 보증금 몰수와 금액 변경은 할 수 없다.',
  'ADM-R3': '맞선 심사·맞선 회원·보증금·수동 매칭 메뉴는 보이지 않는다.',
  'ADM-R4': '친구찾기·심사 통계(ADM-N4)도 볼 수 있다.',
  'WEB-01': '"가입하면 바로 친구찾기를 쓸 수 있습니다" → 가입이 확인된 뒤 쓴다고 고친다. "동호회·술모임·번개" → "동호회·번개".',
  'WEB-02': '가입·소개팅·맞선은 확인을 거친다고 적고, 맞선의 서류·보증금은 전문가 확인 전이라 아직 적지 않는다. 술모임 삭제. "하루 최대 3명" → "하루 3명까지 자동 소개". 출시 전 기능에는 "준비 중"을 붙인다.',
  'WEB-03': '술모임 삭제. 모임 설명에 동호회 캘린더를 넣을 수 있다(제안).',
};
const ALL = '전체', MGR = '매니저 이상', ADM = '관리자 이상', SYS = '최고관리자';
// 화면별 [조회, 변경·처리] (기준: nova-web-admin permissions.ts)
const ACCESS = { T1: [MGR + ' (등급별로 다름)', '-'], A1: [MGR, '승인·바로 재신청: ' + MGR], A2: [MGR, '30일·영구 결정: ' + ADM], A3: [ADM, ADM], A4: [ADM, ADM], D1: [ADM, ADM], D2: [ADM, '몰수 결정: ' + SYS], U1: [MGR, 'ADM-N2와 같음'], U2: [MGR, 'ADM-N2와 같음'], U3: [ADM, 'ADM-N2와 같음'],
  N1: [MGR, MGR], N2: [MGR + ' (맞선 회원은 관리자 이상)', '로그아웃·메모: ' + MGR + ' / 정지·모드 끝내기: ' + ADM], N3: [MGR, '숨김: ' + MGR], N4: [ALL, '-'], N5: [MGR, MGR], N6: [MGR, ADM], '00': [ALL, '-'], '01': [ALL, '-'], '02': ['전체 (할 일은 매니저 이상)', '-'], '03': [ALL, '-'], '04': [MGR, '-'], '05': [MGR, '메모·기기: 매니저 이상 / 정지·해제: 관리자 이상'],
  '06': [MGR, '-'], '07': [MGR, '1차: 매니저 이상 / 2차: 관리자 이상'], '08': [MGR, '취소: 관리자 이상 / 영구 정지: 최고관리자'], '09': [MGR, ADM], '10': [MGR, '-'], '11': [MGR, MGR], '12': [MGR, '-'], '13': [MGR, MGR],
  '14': [MGR, ADM], '15': [ADM, ADM], '16': [MGR, ADM], '17': [ADM, ADM], '18': [MGR, ADM], '19': [ADM, ADM], '20': [MGR, ADM], '21': [SYS, SYS], '22': [SYS, SYS], '23': [SYS, '-'], '24': [ALL, '본인'] };
(async () => {
  const b = await chromium.launch();
  for (const [which, title] of [['app', '사용자 앱'], ['admin', '관리자 사이트'], ['web', '광고(소개) 사이트']]) {
    if (process.env.ONLY && !process.env.ONLY.split(' ').includes(which)) continue;
    const pages = JSON.parse(fs.readFileSync(D + which + '.pages.json'));
    for (const [id, name, path, html, desc, sec, date] of which === 'app' ? NEW : which === 'admin' ? ADMIN_NEW : []) {
      const size = which === 'app' ? { width: 390, height: 844 } : { width: 1180, height: 760 };
      const p = await b.newPage({ viewport: size, deviceScaleFactor: 2 });
      await p.setContent(html);
      const h = await p.evaluate(() => Math.max(innerHeight, ...[...document.querySelectorAll('[data-n]')].map((e) => e.getBoundingClientRect().bottom + 70)));
      await p.setViewportSize({ width: size.width, height: Math.ceil(h) });
      const found = [];
      for (let i = 0; i < desc.length; i++) found.push({ title: desc[i][0], desc: desc[i][1], b: await p.locator(`[data-n="${i + 1}"]${i === desc.length - 1 ? ', [data-n="last"]' : ''}`).first().boundingBox() });
      pages.push({ section: sec, date, id, name, path, img: (await p.screenshot({ type: 'jpeg', quality: 85 })).toString('base64'), vw: size.width, vh: Math.ceil(h), found, isNew: true });
      await p.close();
    }
    pages.sort((a, b) => parseInt(a.section) - parseInt(b.section)); // 같은 구역끼리 모은다 (순서 유지)
    const access = (x) => which === 'admin' && ACCESS[x.id.slice(4)] ? `<div style="border:1px solid #6d5bd0;border-radius:6px;padding:7px 9px;margin-bottom:8px"><b>권한</b><br>조회: ${ACCESS[x.id.slice(4)][0]}<br>변경: ${ACCESS[x.id.slice(4)][1]}</div>` : '';
    const changed = (x) => CHANGE[x.id] ? `<div style="border:1px solid #e11d48;background:#fff1f2;border-radius:6px;padding:7px 9px;margin-bottom:8px"><b style=color:#e11d48>변경 예정</b><br>${esc(CHANGE[x.id])}</div>` : '';
    const imgW = which === 'app' ? 360 : 880, descW = which === 'app' ? 400 : 420, W = imgW + descW + 48;
    const out = [];
    const print = async (html, height) => {
      const p = await b.newPage({ viewport: { width: W, height: 800 } });
      await p.setContent(`<style>${CSS}body{width:${W}px;padding:16px;font-size:14px;line-height:1.55}table{width:100%;border-collapse:collapse}td,th{border:1px solid #d1d5db;padding:7px 9px;text-align:left;vertical-align:top}th{background:#f3f4f6}</style>${html}`);
      const h = height ?? (await p.evaluate(() => document.body.scrollHeight)) + 4;
      const file = `${D}p-${which}-${String(out.length).padStart(3, '0')}.pdf`;
      await p.pdf({ path: file, width: W + 'px', height: Math.max(h, 500) + 'px', printBackground: true, pageRanges: '1' });
      out.push(file); await p.close();
    };
    await print(`<h1 style="margin:60px 0 8px">Nova 화면기획서</h1><h2 style=color:#6d5bd0>${title}</h2><p style=margin-top:16px>작성일 2026-12-25 · 수정일 2026-12-26 · v0.4</p>
      <div style="margin-top:28px"><b>읽는 법</b><br>왼쪽 화면의 빨간 번호와 오른쪽 설명이 짝입니다.<br><b>신규</b> 화면은 아직 구현되지 않은 시안이고, <b>변경 예정</b>은 지금 화면에 앞으로 생길 변경입니다.<br><b>(제안)</b>은 아직 확정하지 않은 내용입니다.<br>나머지는 지금 코드의 화면을 <b>브라우저 미리보기 + 가짜 데이터</b>로 찍은 것입니다.<br>실제 기기·서버에서는 확인하지 않았습니다.<br>자세한 규칙은 friend-mode.md, 관리자는 admin-operations.md에 있습니다.</div>`);
    for (let i = 0; i < pages.length; i += 24) await print(`<h2 style=margin-bottom:10px>화면 목록</h2><table><tr><th>ID<th>화면명<th>구역<th>추가일<th>구분</tr>${pages.slice(i, i + 24).map((x) => `<tr><td style=white-space:nowrap>${x.id}<td>${esc(x.name)}<td>${x.section}<td style=white-space:nowrap>${x.date ?? '2026-12-25'}<td style="color:#e11d48;font-weight:700">${x.isNew ? '신규' : CHANGE[x.id] ? '변경 예정' : ''}</tr>`).join('')}</table>`);
    if (which === 'admin') await print(`<h2 style=margin-bottom:8px>메뉴별 접근 등급</h2><table><tr><th>묶음<th>메뉴<th>최고관리자<th>관리자<th>매니저<th>분석가</tr><tr><td>통계<td>홈<td>조회<td>조회<td>조회<td>조회</tr><tr><td>통계<td>매칭·설문 통계<td>조회<td>조회<td>조회<td>조회</tr><tr><td>통계<td>친구찾기·심사 통계 *<td>조회<td>조회<td>조회<td>조회</tr><tr><td>승인 관리<td>회원가입·소개팅 *<td>전부<td>전부<td>일부①<td>✕</tr><tr><td>승인 관리<td>맞선 *<td>전부<td>전부<td>✕<td>✕</tr><tr><td>승인 관리<td>반려 요청·이의 *<td>전부<td>전부<td>✕<td>✕</tr><tr><td>회원 관리<td>일반회원 *<td>전부<td>전부<td>일부②<td>✕</tr><tr><td>회원 관리<td>소개팅 회원 *<td>전부<td>전부<td>일부②<td>✕</tr><tr><td>회원 관리<td>맞선 회원 *<td>전부<td>전부<td>✕<td>✕</tr><tr><td>맞선 운영<td>보증금 *<td>전부<td>일부③<td>✕<td>✕</tr><tr><td>맞선 운영<td>수동 매칭<td>전부<td>전부<td>✕<td>✕</tr><tr><td>모임 운영<td>모임 관리·노쇼 이의 *<td>전부<td>전부<td>전부<td>✕</tr><tr><td>모임 운영<td>모임 이용 제한 *<td>전부<td>전부<td>조회<td>✕</tr><tr><td>신고·운영<td>신고 관리<td>전부<td>전부<td>1차검토<td>✕</tr><tr><td>신고·운영<td>제재 관리<td>전부<td>취소까지④<td>조회<td>✕</tr><tr><td>신고·운영<td>가입 인원 제한·소개 점수 비율<td>전부<td>전부<td>조회<td>✕</tr><tr><td>고객센터<td>문의·비회원 문의<td>전부<td>전부<td>전부<td>✕</tr><tr><td>고객센터<td>FAQ<td>전부<td>전부<td>조회<td>✕</tr><tr><td>콘텐츠<td>공지·팝업·배너·설문 문항<td>전부<td>전부<td>조회<td>✕</tr><tr><td>시스템<td>공통 코드<td>전부<td>전부<td>조회<td>✕</tr><tr><td>시스템<td>관리자 계정·인원 제한<td>전부<td>✕<td>✕<td>✕</tr><tr><td>시스템<td>활동 기록<td>조회<td>✕<td>✕<td>✕</tr><tr><td>설정<td>설정<td>본인<td>본인<td>본인<td>본인</tr></table><p style=margin-top:10px>* 새 메뉴입니다.<br>✕ 메뉴가 숨고, 주소로 들어와도 막힙니다.<br>① 승인과 바로 재신청 반려만. 30일·영구 반려는 관리자에게 올립니다.<br>② 정지·모드 끝내기 불가. 메모·로그아웃은 가능합니다.<br>③ 전액 몰수 결정과 금액 변경은 최고관리자만.<br>④ 영구 정지 결정·취소는 최고관리자만.</p>`);
    for (const x of pages) {
      const s = imgW / x.vw;
      await print(`<div style="background:#1f2937;color:#fff;border-radius:8px;padding:10px 14px;margin-bottom:12px"><b style=font-size:17px>${x.id} · ${esc(x.name)}</b>${x.isNew ? ' <span style="background:#e11d48;border-radius:4px;padding:2px 6px;font-size:12px">신규</span>' : ''}<div style="font-size:12px;opacity:.8">${x.section} · ${esc(x.path)}</div></div>
      <div style="display:flex;gap:16px;align-items:flex-start"><div style="position:relative;width:${imgW}px;border:1px solid #9ca3af"><img style="display:block;width:100%" src="data:image/jpeg;base64,${x.img}">${x.found.map((m, i) => (m.b ? badge(i + 1, m.b.x * s, m.b.y * s) : '')).join('')}</div>
      <div style=width:${descW}px>${access(x)}${changed(x)}<table><tr><th style=width:36px>No<th>설명</tr>${x.found.map((m, i) => `<tr><td style="color:#e11d48;font-weight:700;text-align:center">${i + 1}<td><b>${esc(m.title)}</b><br>${esc(m.desc)}${m.b ? '' : ' <i>(화면에 표시 안 됨)</i>'}</tr>`).join('')}</table></div></div>`);
    }
    execFileSync('pdfunite', [...out, `${D}nova-screen-spec-${which}.pdf`]);
    console.log(which, out.length, 'pages', (fs.statSync(`${D}nova-screen-spec-${which}.pdf`).size / 1e6).toFixed(1), 'MB');
  }
  await b.close();
})();
