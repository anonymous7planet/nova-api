const { chromium } = require('playwright'); const fs = require('fs'); const { execFileSync } = require('child_process');
const D = process.env.OUT + '/';
const CSS = `*{box-sizing:border-box;margin:0;padding:0}body{font-family:sans-serif;color:#111827;background:#fff;-webkit-print-color-adjust:exact}`;
/* ---------- 신규 화면 시안 (앱의 색·모양 그대로) ---------- */
const M = (t, body, tabs = true) => `<style>${CSS}body{width:390px;height:844px;background:#f9fafb;position:relative;font-size:14px}
.hd{background:#fff;height:62px;padding:22px 14px 0;font-size:16px;font-weight:600}.bd{padding:14px}
.card{background:#fff;border:1px solid #e5e7eb;border-radius:16px;padding:14px;margin-bottom:10px}
.btn{background:#6d5bd0;color:#fff;border-radius:8px;height:42px;display:flex;align-items:center;justify-content:center;font-weight:600;margin-top:10px}
.line{background:#fff;color:#111827;border:1px solid #d1d5db}.in{background:#fff;border:1px solid #d1d5db;border-radius:8px;height:40px;padding:11px;color:#6b7280;margin:5px 0 10px}
.chips{display:flex;gap:6px;flex-wrap:wrap;margin:5px 0 10px}.chip{border:1px solid #d1d5db;background:#fff;border-radius:20px;padding:6px 12px;font-size:13px}.on{background:#6d5bd0;color:#fff;border-color:#6d5bd0}
.tag{background:#ebe9fa;color:#6d5bd0;border-radius:10px;padding:3px 8px;font-size:11px;font-weight:700;margin-right:4px}
.sub{color:#4b5563;font-size:13px;margin-top:4px}.seg{display:flex;background:#f3f4f6;border-radius:10px;padding:3px;margin-bottom:10px}.seg div{flex:1;text-align:center;padding:8px;font-weight:600}.seg .s{background:#fff;border-radius:8px;color:#6d5bd0}
.tabs{position:absolute;bottom:0;left:0;right:0;height:52px;background:#fff;border-top:1px solid #e5e7eb;display:flex;font-size:11px;color:#4b5563}.tabs div{flex:1;text-align:center;padding-top:28px}</style>
<div class=hd>${t}</div><div class=bd>${body}</div>${tabs ? '<div class=tabs><div style=color:#6d5bd0>홈</div><div>친구</div><div>채팅</div><div>내 정보</div></div>' : ''}`;
const seg = '<div class=seg data-n=1><div class=s>친구찾기</div><div>소개팅/맞선</div></div>';
const NEW = [
 ['APP-N1','모드 선택','(신규) 가입·마이페이지', M('이용 모드', `<div class=card data-n=1><b>☑ 친구찾기</b><div class=sub>동호회·술모임·번개에서 직접 친구를 찾아요.</div></div><div class=card data-n=2><b>☑ 소개팅/맞선</b><div class=sub>하루 최대 3명을 소개받아요.</div></div><div class=btn data-n=3>저장</div>`, false),
  [['친구찾기','켜면 모임 화면을 쓴다. 회원 추천은 없다.'],['소개팅/맞선','기존 소개 기능. 나이에 따라 소개팅·맞선.'],['저장','하나 이상 골라야 한다. 두 모드의 친구·채팅은 분리.']]],
 ['APP-N2','친구찾기 홈 · 모임 목록','(신규) 홈 탭', M('NOVA', `${seg}<div class=chips data-n=2><span class="chip on">전체</span><span class=chip>동호회</span><span class=chip>술모임</span><span class=chip>번개</span></div><div class=in data-n=3>지역 전체 ▾</div><div class=card data-n=4><span class=tag>번개</span><span class=tag>동성(여)</span><div style="margin-top:8px"><b>퇴근 후 맥주 한 잔</b></div><div class=sub>마포 · 오늘 19:00</div><div class=sub>2/4명 · 선착순</div></div><div class=card><span class=tag>동호회</span><div style="margin-top:8px"><b>주말 등산 모임</b></div><div class=sub>서울 전체 · 상시</div><div class=sub>12/30명 · 승인제</div></div><div class=btn data-n=5>+ 모임 만들기</div>`),
  [['모드 전환','친구찾기와 소개팅/맞선을 바꾼다. 하단 탭은 그대로.'],['종류 필터','전체·동호회·술모임·번개.'],['지역 필터','시·구로 거른다.'],['모임 카드','종류, 성별 조건, 제목, 지역, 일시, 인원, 참여 방식. 누르면 APP-N4.'],['모임 만들기','APP-N3']]],
 ['APP-N3','모임 만들기','(신규)', M('모임 만들기', `<div data-n=1>종류<div class=chips><span class=chip>동호회</span><span class=chip>술모임</span><span class="chip on">번개</span></div></div><div data-n=2>제목<div class=in>제목을 입력하세요</div></div><div data-n=3>지역<div class=in>시·구 선택</div>일시<div class=in>날짜·시간</div></div><div data-n=4>정원<div class=in>4</div></div><div data-n=5>참여 방식<div class=chips><span class="chip on">선착순</span><span class=chip>승인제</span></div></div><div data-n=6>참여 성별<div class=chips><span class="chip on">제한 없음</span><span class=chip>동성만</span></div></div><div data-n=7>설명<div class=in>어떤 모임인지 적어 주세요</div></div><div data-n=8>정확한 장소 (확정자에게만)<div class=in>선택 입력</div></div><div class=btn data-n=9>등록</div>`, false),
  [['종류','필수.'],['제목','필수.'],['지역·일시','필수. 동호회는 일시 생략 가능.'],['정원','필수. 최대 인원 미정(추천: 번개 8, 동호회 50).'],['참여 방식','선착순 또는 승인제. 모임장이 고른다.'],['참여 성별','동성만이면 모임장과 같은 성별만 신청. 성별이 기타·없음이면 선택 불가.'],['설명','필수.'],['정확한 장소','참여 확정자에게만 공개.'],['등록','만 19세 이상. 금전 모금 기능 없음.']]],
 ['APP-N4','모임 상세','(신규)', M('모임', `<div class=card data-n=1><span class=tag>번개</span><span class=tag>동성(여)</span><div style="margin-top:8px;font-size:18px"><b>퇴근 후 맥주 한 잔</b></div><div class=sub>마포 · 오늘 19:00 · 2/4명 · 선착순</div></div><div class=card data-n=2><b>설명</b><div class=sub>가볍게 한 잔 하실 분!</div></div><div class=card data-n=3><b>모임장</b><div class=sub>지우 · 29 · 여행, 카페</div></div><div class=card data-n=4><b>정확한 장소</b><div class=sub>🔒 참여가 확정되면 보여요</div></div><div class=btn data-n=5>참여 신청</div><div class="btn line" data-n=6>신고하기</div>`, false),
  [['모임 정보','종류·성별 조건·지역·일시·인원·참여 방식.'],['설명','모임장이 쓴 글.'],['모임장','공개 범위 미정(추천: 닉네임·사진·관심사).'],['정확한 장소','확정자·모임장에게만.'],['상태별 버튼','신청 전: 참여 신청 / 대기: 신청 취소 / 확정: 참여 취소 / 모임장: 신청자 관리·마감 / 조건 안 맞음·마감: 비활성과 이유.'],['신고하기','ADM-N1로 접수. 모임장 본인에게는 안 보인다.']]],
 ['APP-N5','신청자 관리','(신규) 모임장', M('신청자 관리', `<div class=card data-n=1><b>하린 · 27</b><div class=sub>여행, 와인</div><div style="display:flex;gap:8px"><div class=btn style=flex:1 data-n=2>승인</div><div class="btn line" style=flex:1 data-n=3>거절</div></div></div><div class=card data-n=4><b>확정 2명</b><div class=sub>지우(모임장), 서연</div></div>`, false),
  [['신청자','닉네임·나이·관심사.'],['승인','정원 안에서만. 신청자에게 알림.'],['거절','신청자에게 알림.'],['확정 목록','선착순 모임은 이 목록만. 내보내기는 미정(추천: 가능).']]],
 ['APP-N6','내 모임','(신규)', M('내 모임', `<div class=seg data-n=1><div class=s>만든 모임</div><div>신청한 모임</div></div><div class=card data-n=2><span class=tag>승인 대기</span><div style="margin-top:8px"><b>보드게임 모임</b></div><div class=sub>성수 · 12/27 14:00</div></div>`, false),
  [['탭','만든 모임 / 신청한 모임.'],['모임 상태','대기·확정·마감. 지난 모임 표시는 미정.']]],
];
const ADMIN_NEW = [['ADM-N1','모임 글 관리','(신규) 고객센터·회원 메뉴', `<style>${CSS}body{width:1180px;height:760px;background:#f9fafb;font-size:14px}.hd{height:56px;background:#fff;border-bottom:1px solid #e5e7eb;padding:18px 16px;color:#6d5bd0;font-weight:700}.nav{position:absolute;top:56px;bottom:0;width:180px;background:#fff;border-right:1px solid #e5e7eb;padding:16px;line-height:2.6}.main{margin-left:180px;padding:24px}.box{background:#fff;border:1px solid #e5e7eb;border-radius:8px;padding:16px;margin-top:14px}.in{display:inline-block;border:1px solid #d1d5db;border-radius:6px;padding:7px 40px 7px 10px;margin-right:10px}table{width:100%;border-collapse:collapse}td,th{border-bottom:1px solid #e5e7eb;padding:10px;text-align:left}.b{display:inline-block;background:#6d5bd0;color:#fff;border-radius:6px;padding:6px 14px}</style><div class=hd>Nova Admin</div><div class=nav>홈<br>회원 관리<br>신고 관리<br><b style=color:#6d5bd0>모임 글 관리</b><br>문의 관리</div><div class=main><h2>모임 글 관리</h2><div class=box data-n=1><span class=in>종류: 전체 ▾</span><span class=in>상태: 전체 ▾</span><span class=in>신고: 전체 ▾</span><span class=b>검색</span></div><div class=box data-n=2><table><tr><th>번호<th>종류<th>제목<th>모임장<th>인원<th>신고<th>상태<th>관리</tr><tr><td>1<td>번개<td>퇴근 후 맥주 한 잔<td>지우<td>2/4<td data-n=3>1건<td>모집 중<td><span class=b data-n=4>숨김</span></tr></table></div></div>`,
  [['검색','종류·상태·신고 여부.'],['목록','모임 글 전체.'],['신고 수','누르면 신고 상세(ADM-07). 신고 관리에 "모임 글" 대상 추가 필요.'],['숨김/삭제','운영자가 글을 내린다. 활동 기록에 남긴다.']]]];
const esc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;');
const badge = (n, x, y) => `<i style="position:absolute;left:${Math.max(0, x - 11)}px;top:${Math.max(0, y - 11)}px;width:24px;height:24px;border-radius:12px;background:#e11d48;color:#fff;border:2px solid #fff;font:bold 12px/20px sans-serif;text-align:center">${n}</i>`;
const ALL = '전체', MGR = '매니저 이상', ADM = '관리자 이상', SYS = '최고관리자';
// 화면별 [조회, 변경·처리] (기준: nova-web-admin permissions.ts)
const ACCESS = { '00': [ALL, '-'], '01': [ALL, '-'], '02': ['전체 (할 일은 매니저 이상)', '-'], '03': [ALL, '-'], '04': [MGR, '-'], '05': [MGR, '메모·기기·승인: 매니저 이상 / 정지·해제: 관리자 이상'],
  '06': [MGR, '-'], '07': [MGR, '1차: 매니저 이상 / 2차: 관리자 이상'], '08': [MGR, '취소: 관리자 이상 / 영구 정지: 최고관리자'], '09': [MGR, ADM], '10': [MGR, '-'], '11': [MGR, MGR], '12': [MGR, '-'], '13': [MGR, MGR],
  '14': [MGR, ADM], '15': [ADM, ADM], '16': [MGR, ADM], '17': [ADM, ADM], '18': [MGR, ADM], '19': [ADM, ADM], '20': [MGR, ADM], '21': [SYS, SYS], '22': [SYS, SYS], '23': [SYS, '-'], '24': [ALL, '본인'] };
(async () => {
  const b = await chromium.launch();
  for (const [which, title] of [['app', '사용자 앱'], ['admin', '관리자 사이트'], ['web', '광고(소개) 사이트']]) {
    const pages = JSON.parse(fs.readFileSync(D + which + '.pages.json'));
    for (const [id, name, path, html, desc] of which === 'app' ? NEW : which === 'admin' ? ADMIN_NEW : []) {
      const size = which === 'app' ? { width: 390, height: 844 } : { width: 1180, height: 760 };
      const p = await b.newPage({ viewport: size, deviceScaleFactor: 2 });
      await p.setContent(html);
      const h = await p.evaluate(() => Math.max(innerHeight, ...[...document.querySelectorAll('[data-n]')].map((e) => e.getBoundingClientRect().bottom + 70)));
      await p.setViewportSize({ width: size.width, height: Math.ceil(h) });
      const found = [];
      for (let i = 0; i < desc.length; i++) found.push({ title: desc[i][0], desc: desc[i][1], b: await p.locator(`[data-n="${i + 1}"]`).first().boundingBox() });
      pages.push({ section: '5. 친구찾기 (신규 · 제안)'.replace('5.', which === 'app' ? '5.' : '6.'), id, name, path, img: (await p.screenshot({ type: 'jpeg', quality: 85 })).toString('base64'), vw: size.width, vh: Math.ceil(h), found, isNew: true });
      await p.close();
    }
    const access = (x) => which === 'admin' && ACCESS[x.id.slice(4)] ? `<div style="border:1px solid #6d5bd0;border-radius:6px;padding:7px 9px;margin-bottom:8px"><b>권한</b><br>조회: ${ACCESS[x.id.slice(4)][0]}<br>변경: ${ACCESS[x.id.slice(4)][1]}</div>` : '';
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
    await print(`<h1 style="margin:60px 0 8px">Nova 화면기획서</h1><h2 style=color:#6d5bd0>${title}</h2><p style=margin-top:16px>작성일 2026-12-25 · 초안 v0.1</p>
      <div style="margin-top:28px"><b>읽는 법</b><br>왼쪽 화면의 빨간 번호와 오른쪽 설명이 짝입니다.<br><b>(신규·제안)</b> 화면은 아직 구현되지 않은 시안입니다.<br>나머지는 지금 코드의 화면을 <b>브라우저 미리보기 + 가짜 데이터</b>로 찍은 것입니다.<br>실제 기기·서버에서는 확인하지 않았습니다.</div>`);
    for (let i = 0; i < pages.length; i += 24) await print(`<h2 style=margin-bottom:10px>화면 목록</h2><table><tr><th>ID<th>화면명<th>구역</tr>${pages.slice(i, i + 24).map((x) => `<tr><td>${x.id}<td>${esc(x.name)}<td>${x.section}</tr>`).join('')}</table>`);
    if (which === 'admin') await print(`<h2 style=margin-bottom:8px>역할별 권한</h2><p style=margin-bottom:10px>상위 역할은 하위 역할의 일을 모두 할 수 있습니다(분석가는 통계 전용). 화면에서 숨기는 것은 편의이고, 실제로 막는 것은 서버입니다.</p><table><tr><th>기능<th>조회<th>변경·처리</tr>${[['홈 통계·매칭 통계', ALL, '-'], ['홈 할 일', MGR, '-'], ['회원 목록·상세', MGR, '승인·기기: 매니저 이상 / 정지: 관리자 이상'], ['신고', MGR, '1차: 매니저 이상 / 2차: 관리자 이상(1차를 하지 않은 사람)'], ['제재', MGR, '취소: 관리자 이상 / 영구 정지: 최고관리자'], ['가입 인원·승인제', MGR, ADM], ['문의·비회원 문의', MGR, MGR], ['FAQ·공지·팝업·배너', MGR, ADM], ['공통 코드', MGR, ADM], ['관리자 계정·인원 제한', SYS, SYS], ['활동 기록', SYS, '-'], ['내 설정', ALL, '본인']].map((r) => `<tr><td>${r[0]}<td>${r[1]}<td>${r[2]}</tr>`).join('')}</table>`);
    for (const x of pages) {
      const s = imgW / x.vw;
      await print(`<div style="background:#1f2937;color:#fff;border-radius:8px;padding:10px 14px;margin-bottom:12px"><b style=font-size:17px>${x.id} · ${esc(x.name)}</b>${x.isNew ? ' <span style="background:#e11d48;border-radius:4px;padding:2px 6px;font-size:12px">신규·제안</span>' : ''}<div style="font-size:12px;opacity:.8">${x.section} · ${esc(x.path)}</div></div>
      <div style="display:flex;gap:16px;align-items:flex-start"><div style="position:relative;width:${imgW}px;border:1px solid #9ca3af"><img style="display:block;width:100%" src="data:image/jpeg;base64,${x.img}">${x.found.map((m, i) => (m.b ? badge(i + 1, m.b.x * s, m.b.y * s) : '')).join('')}</div>
      <div style=width:${descW}px>${access(x)}<table><tr><th style=width:36px>No<th>설명</tr>${x.found.map((m, i) => `<tr><td style="color:#e11d48;font-weight:700;text-align:center">${i + 1}<td><b>${esc(m.title)}</b><br>${esc(m.desc)}${m.b ? '' : ' <i>(화면에 표시 안 됨)</i>'}</tr>`).join('')}</table></div></div>`);
    }
    execFileSync('pdfunite', [...out, `${D}nova-screen-spec-${which}.pdf`]);
    console.log(which, out.length, 'pages', (fs.statSync(`${D}nova-screen-spec-${which}.pdf`).size / 1e6).toFixed(1), 'MB');
  }
  await b.close();
})();
