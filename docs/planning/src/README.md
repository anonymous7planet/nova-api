# 화면기획서 원본

`../nova-screen-spec-{app,admin,web}.pdf` 를 만드는 원본입니다.

## 파일

| 파일 | 내용 |
|---|---|
| `app.mts`, `admin.mts`, `web.mts` | 화면 목록과 번호별 설명 (**내용은 여기서 고칩니다**) |
| `render.cjs`, `css.cjs` | PDF 모양, 변경 예정 표시, 권한 표 |
| `mock-app.cjs`, `mock-admin.cjs` | 신규·변경 화면 시안 (앱, 관리자). 여기 있으면 캡처 대신 쓴다 |
| `order.cjs` | 화면 순서와 구역 이름 (메뉴 순서). 화면을 추가하면 여기에도 넣는다 |
| `icons.cjs` | 시안에 쓰는 아이콘 |
| `build.mts`, `lib.mts` | 화면 캡처와 번호 위치 찾기 |
| `admin-sample.json` | 관리자 화면에 넣는 가짜 데이터 |
| `app-capture.patch` | 캡처할 때만 앱에 적용하는 임시 수정 |

## 다시 만들기

`nova-api`, `nova-app-client`, `nova-web-admin`, `nova-web` 이 한 폴더에 나란히 있어야 합니다.
Node, Playwright(Chromium 포함, 전역 설치), `pdfunite`(poppler)가 필요합니다.
Playwright 위치가 다르면 `PLAYWRIGHT_FROM`(그 폴더 안의 파일 경로)으로 알려 줍니다.

```bash
docs/planning/src/run.sh        # 3개 모두
docs/planning/src/run.sh app    # 앱만
```

실행 중 앱 코드 두 파일을 잠깐 고쳤다가 자동으로 되돌립니다.

일부 화면만 다시 찍을 때는 그 저장소의 개발 서버를 켠 뒤, 앞서 쓴 `OUT` 폴더와 함께 `IDS="ADM-25 ADM-26"`처럼 화면 ID를 주고 `build.mts`를 실행합니다.
