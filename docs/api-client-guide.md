# 프론트(API 요청자) 연동 안내

앱·웹이 API를 부를 때 **보내야 하는 헤더**, **요청 본문 형식**, **응답을 읽는 방법**을 정리한 문서입니다.
모든 요청은 **게이트웨이(8080)** 로 보냅니다. 서비스(9000~)를 직접 부르지 않습니다.

> ⚠️ **주소 변경:** 회원 기능(프로필·소개·친구·채팅·알림·신고·문의·설문, 회원 관리자 API)이 `/api/auth/v1/...`에서 `/api/member/v1/...`로 옮겨졌습니다. 예전 주소도 당분간 받지만 곧 지웁니다. 가입·로그인·토큰·비밀번호·약관 동의·탈퇴·관리자 계정은 `/api/auth` 그대로입니다. 회원 기능의 오류 코드는 `MEMBER-xxx`로 바뀌었습니다.

---

## 1. 보내야 하는 헤더

| 헤더 | 언제 | 값 | 없으면 |
|---|---|---|---|
| `X-Nova-Secret` | **모든 요청** | 앱 구분 값 (환경별 값은 백엔드 담당자에게 받습니다). 앱에 들어가는 값이라 비밀이 아니며 보안 장치도 아닙니다 | 403 `COMMON-403-00` |
| `X-Device-Id` | **로그인·회원가입** (모든 요청 권장) | 기기 고유 ID. 앱 설치·브라우저마다 한 번 만들어 저장해 두고 계속 씁니다 (최대 128자). 로그인 세션을 기기별로 구분합니다 (계정당 최대 5대) | 로그인 400 `COMMON-400-*` |
| `Authorization` | 로그인 후 | `Bearer <액세스 토큰>` | 로그인이 필요한 API는 401 |
| `Accept-Language` | 권장 | 사용자가 고른 언어 (아래 2장) | 한국어로 응답 |
| `Content-Type` | 본문이 있을 때 | `application/json` | 415 `COMMON-415-00` |

### 기기·앱 정보 (선택, 로그에 남습니다)

기기 정보는 **HTTP 헤더로만** 보냅니다. 요청 본문에 넣지 않습니다.

| 헤더 | 예 |
|---|---|
| `X-Device-Type` | `IOS`, `ANDROID`, `WEB` |
| `X-Os-Type` | `iOS`, `Android`, `Windows` |
| `X-Os-Version` | `17.4` |
| `X-App-Version` | `1.2.0` |

장애를 추적할 때 큰 도움이 되니 가능하면 보내 주세요.

> 헤더는 이 장에 있는 것만 보내면 됩니다. 나머지 필요한 값은 서버가 직접 만듭니다.

---

## 2. 언어 (`Accept-Language`)

- 지원 언어는 4개입니다: **한국어 `ko`(기본)**, **영어 `en`**, **일본어 `ja`**, **중국어 간체 `zh`**
- 게이트웨이가 받은 값에서 지원 언어 하나를 골라 서비스에 넘깁니다.
- 서비스 오류와 게이트웨이 오류(`GATEWAY-*`) 모두 이 언어로 `error.message`를 보냅니다.
- 공통 코드(`/api/system/v1/codes/**`)의 표시 이름(`title`, `desc`, `codeName`)도 이 언어로 보냅니다. 저장·전송에 쓰는 `code` 값은 언어와 관계없이 같습니다. 사용자가 언어를 바꾸면 목록을 다시 받으세요.

| 보낸 값 | 응답 언어 |
|---|---|
| (없음) | 한국어 |
| `en-US`, `en-GB,en;q=0.9` | 영어 |
| `ja-JP` | 일본어 |
| `zh-CN`, `zh-Hans-CN`, `zh-TW` | 중국어 간체 |
| `fr-FR,ja;q=0.8` | 일본어 (지원하는 언어 중 우선순위가 가장 높은 것) |
| `fr`, `de` (지원하지 않는 언어뿐) | 한국어 |

- **브라우저**는 `Accept-Language`를 자동으로 보냅니다. 사용자가 앱에서 언어를 직접 고르면 그 값(`ko`, `en`, `ja`, `zh`)으로 바꿔 보내세요.
- **모바일 앱**은 기기 언어나 사용자가 고른 언어를 직접 넣어야 합니다.
- 예전 헤더 `X-Lang`, `X-Locale`, `N-Lang`은 더 이상 읽지 않습니다.

---

## 3. 요청 본문

`POST`·`PUT`·`PATCH` 요청 본문은 `body`(실제 데이터)로 감쌉니다. 기기 정보는 본문이 아니라 헤더(1장)로 보냅니다.

```json
{
  "body": {
    "email": "user@example.com",
    "password": "********"
  }
}
```

| 필드 | 필수 | 설명 |
|---|---|---|
| `body` | ✅ | 실제 데이터 |
| `header` | | 예전 형식 호환용. 보내도 서버가 읽지 않습니다 |

로그인 예: 헤더 `X-Device-Id: 6F1C2B9A-...` + 본문 `{"body": {"email": ..., "password": ...}}`

> 토큰 재발급(`POST /api/auth/v1/token/refresh`)은 리프레시 토큰을 **요청 본문**으로 보냅니다.

### 회원가입 (두 단계)

| 단계 | 주소 | 보내는 것 |
|---|---|---|
| 1. 계정 | `POST /api/auth/v1/signup` (로그인 없이) | 이메일, 비밀번호, 이름, 휴대폰, CI, 사는 곳, 생년월일, 성별, 약관 |
| 2. 프로필 | `POST /api/member/v1/members/me/profile` (로그인 필요) | 닉네임, 사진 3~5장, 관심사(선택). **multipart/form-data** |

1. 계정을 만듭니다. 헤더 `X-Device-Id`가 필요합니다. 응답 `data`는 **로그인 응답과 같습니다**(이메일, 이름, 성별, `tokenInfo`). 저장해 두고 로그인한 것처럼 씁니다.
2. 그 토큰으로 프로필을 저장합니다. 응답 `data`는 `GET /members/me`와 같습니다.
3. 가입이 끝납니다. **친구찾기만 켜져 있고** 키·직업·MBTI·자기소개 같은 나머지 항목은 비어 있습니다(`null`). `PATCH /members/me/profile`로 채운 뒤 `PUT /members/me/modes/DATING`으로 소개팅/맞선을 켭니다.

- **프로필을 저장하기 전에는** 내 정보·소개·친구·채팅·신고 같은 회원 기능이 403 `MEMBER-403-04`입니다. 비밀번호 변경·탈퇴·약관·알림함은 쓸 수 있습니다.
- **중간에 나간 회원:** 로그인한 뒤 `GET /api/member/v1/members/me`를 불러 403 `MEMBER-403-04`이면 2단계 화면을 여세요.
- 성별은 `M`(남성)·`F`(여성)만 받습니다. 기타(`O`)는 400입니다. 전에 기타로 가입한 회원은 친구찾기만 쓸 수 있습니다.
- 생년월일·성별은 1단계에서 정하고 바꿀 수 없습니다. 2단계에 보내도 무시합니다. 가입할 수 없는 나이면 1단계에서 403 `AUTH-403-09`입니다.
- 이미 프로필이 있으면 2단계는 409 `MEMBER-409-18`입니다. 고칠 때는 `PUT`·`PATCH /members/me/profile`을 씁니다.

2단계 항목:

| 항목 | 규칙 |
|---|---|
| `nickname` | 2~10자, 한글·영문·숫자. 다른 회원과 같으면 409 `MEMBER-409-01` |
| `photos` | 필수. 프로필 사진 3~5장(JPEG·PNG, 장당 10MB). 같은 이름으로 여러 번 보냅니다. 첫 장이 대표. 사진이 아니거나 깨졌으면 400 `MEMBER-400-02`이고 프로필도 저장되지 않습니다 |
| `hobbies` | 선택. 관심사 코드 최대 5개. 같은 이름으로 여러 번 보냅니다(`hobbies=TRAVEL`, `hobbies=MOVIE`). 같은 값은 한 번만 저장합니다 |

1단계에서 토큰 발급만 실패하면 가입은 된 상태이므로, 로그인 API로 다시 로그인하면 됩니다.

#### 가입 승인

**모든 새 회원은 승인을 받아야 합니다.** 승인받을 때까지 로그인·내 정보·프로필 사진만 쓸 수 있습니다.

| 메서드 | 주소 | 내용 |
|---|---|---|
| GET | `/api/member/v1/members/me/approval` | 내 승인 상태 `{approval, rejectedReason, rejectedAt, rejectType, reapplyAvailableOn, appealStatus}` |
| POST | `/api/member/v1/members/me/approval` | 반려됐을 때 다시 신청. 본문 없음, 응답은 조회와 같음 |
| POST | `/api/member/v1/members/me/approval/appeal` | 영구 반려 이의. 본문 `{content}`(1000자) |

1. 프로필까지 저장한 뒤 상태를 조회합니다. 관리자는 프로필을 저장한 회원만 심사합니다. `APPROVED`면 평소대로 진행합니다.
2. `WAITING`이면 "승인을 기다리는 중" 화면을 보여 줍니다. 프로필과 사진은 이때도 고칠 수 있습니다.
3. `REJECTED`면 `rejectedReason`을 글자로 보여 주고 `rejectType`에 따라 나눕니다.
   - `RETRY`: 고친 뒤 바로 다시 신청합니다.
   - `DAYS30`: `reapplyAvailableOn`부터 다시 신청합니다. 그 전에는 409 `MEMBER-409-23`입니다.
   - `PERMANENT`: 다시 신청할 수 없고, 30일 안에 한 번 이의를 낼 수 있습니다(`appealStatus`: `WAITING`, `ACCEPTED`, `DECLINED`). 낼 수 없으면 409 `MEMBER-409-24`입니다.

- 대기·반려 중에 소개·친구·차단·신고 API를 부르면 403 `MEMBER-403-02`입니다.
- 승인되면 모든 기기에서 로그아웃됩니다. 다음 요청이 401이면 다시 로그인하게 하세요. 메일·푸시 알림은 보내지 않습니다.

#### 사는 곳(시·도, 구·군)

- 목록: `GET /api/system/v1/codes/regions` (로그인 없이). `{"서울": ["종로구", …], …}` 형태이고 기준일은 2026-07-01입니다(행정안전부 행정구역).
- 시·도의 긴 이름(`서울특별시`, `광주광역시`)은 서버가 목록 이름(`서울`, `전남광주`)으로 바꿔 저장합니다. 이상형 `cities`와 관리자 회원 검색 `city`도 같습니다. 응답은 목록 이름입니다.
- 가입·프로필 수정은 목록에 있는 값만 받습니다. 아니면 400(`district` 항목)입니다.
- 내 정보의 `regionRequired`가 `true`면 저장된 값이 목록에 없으므로 다시 고르게 해 주세요.

#### 회사명·학교 공개·특기

- 직업 묶음(`job`)에 `companyName`(100자), `companyPublic`(Y/N, 기본 N)이 있습니다. 회사명 없이 `Y`면 400 `MEMBER-400-21`입니다.
- 학력 묶음(`education`)에 `kindergarten`, `graduateSchool`, `graduateMajor`, `schoolPublic`(Y/N, 기본 N)이 있습니다.
- 묶음을 저장할 때는 그 묶음의 값을 모두 보냅니다. 빠진 값은 지워집니다.
- 관심사 묶음(`hobby`)의 `specialties`는 최대 3개이고, 보내지 않으면 그대로입니다. 코드(임시): `COOKING, LANGUAGE, INSTRUMENT, SPORTS, PHOTO, DRAWING, SINGING, DANCE, WRITING, IT` 이름은 `/codes/enums/specialty` 로 받습니다.
- 다른 회원의 프로필에는 `specialties`가 보이고, `companyName`과 유치원~대학원 이름은 본인이 공개했을 때만 값이 있습니다(아니면 `null`). 전공(`major`, `graduateMajor`)도 학교 공개 설정을 따릅니다.

#### 소개팅 신청

만 30세까지의 회원이 소개팅을 켜려면 신청해서 승인받아야 합니다. 맞선(만 31세 이상, 또는 맞선을 고른 회원)은 지금처럼 모드를 바로 켭니다.

| 메서드 | 주소 | 내용 |
|---|---|---|
| GET | `/api/member/v1/members/me/dating-application` | `{status, approved, rejectType, rejectedReason, appliedAt, reapplyAvailableOn, appealStatus}` |
| POST | `/api/member/v1/members/me/dating-application` | 신청. 본문 없음. 사진 3장(증명사진 1장) 등 필수 항목이 비면 400 `MEMBER-400-14`, 이상형 묶음을 모두 고르지 않았으면 400 `MEMBER-400-22` |
| DELETE | `/api/member/v1/members/me/dating-application` | 심사 중인 신청 취소 |
| POST | `/api/member/v1/members/me/dating-application/appeal` | 영구 반려 이의 `{content}` |
| GET·POST·DELETE | `/api/member/v1/members/me/match-application` | 맞선 신청 상태·신청·취소. 응답·이의(`/appeal`)는 소개팅과 같음. 신청하면 소개팅이 바로 멈춤. **서류·보증금 기능 전까지 신청은 닫혀 있음**(409 `MEMBER-409-30`). 승인 없이 맞선을 켜면 409 `MEMBER-409-29`, 심사 중에 소개팅/맞선을 켜면 409 `MEMBER-409-31` |

- `approved`가 `true`면 신청 없이 `PUT /members/me/modes/DATING`으로 켭니다(끈 지 6개월 안). `false`인데 켜면 409 `MEMBER-409-27`입니다.
- 신청할 수 없는 상태(가입 승인 전, 이미 승인, 맞선 나이)면 409 `MEMBER-409-26`입니다.
- 알림: `DATING_APPROVED`, `DATING_REJECTED`

#### 가입 인원 제한

| 메서드 | 주소 | 응답 `data` |
|---|---|---|
| GET | `/api/auth/v1/signup/availability` (로그인 없이) | `{maleAvailable, femaleAvailable, dailyAvailable}` |

- 가입 화면을 열 때 먼저 조회해, `false`인 성별은 "마감"으로 안내하세요. `dailyAvailable`이 `false`면 오늘은 아무도 가입할 수 없습니다.
- 조회한 뒤에 자리가 찰 수 있어 가입할 때 서버가 다시 검사합니다. 정원이 찼으면 409 `AUTH-409-05`, 오늘 가입자 수가 찼으면 409 `AUTH-409-06`입니다.
- 하루는 한국 시간 0시에 다시 셉니다. 제한은 관리자가 정하며, 처음에는 제한이 없습니다.

#### 가입 이메일 인증

| 메서드 | 주소 | 본문 | 응답 `data` |
|---|---|---|---|
| POST | `/api/auth/v1/signup/email/code` | `{email}` | 없음 |
| POST | `/api/auth/v1/signup/email/verify` | `{email, code}` | `{emailVerificationToken}` |

1. 이메일을 보내면 숫자 6자리 인증번호가 메일로 갑니다(5분 유효).
2. 번호를 확인하면 확인증(`emailVerificationToken`)을 받습니다(1시간 유효).
3. 가입 요청 본문에 `emailVerificationToken`을 함께 보냅니다. 인증한 이메일과 가입 이메일이 같아야 합니다.

- 서버 설정 `nova.auth.signup.email-verification-required`가 `true`일 때만 확인증이 필수입니다(기본 `false`). 없거나 만료됐거나 다른 이메일의 것이면 `AUTH-400-10`이고, 처음부터 다시 인증합니다.
- 이미 가입한 이메일이면 `AUTH-409-01`, 탈퇴 후 다시 가입할 수 없는 이메일이면 `AUTH-403-01`, 가입 자리가 없으면 `AUTH-409-05`·`AUTH-409-06`이고 메일을 보내지 않습니다.
  - 재가입 대기 기간이 설정돼 있고 아직 지나지 않았으면 `AUTH-403-10`이며, 메시지에 다시 가입할 수 있는 일시가 들어 있습니다. 영구 정지·영구 반려는 `AUTH-403-01`입니다.
- 번호 오류와 요청 횟수 제한은 아래 "비밀번호 찾기"와 같습니다(`AUTH-400-04`, `AUTH-400-05`, `AUTH-429-01`).
- 가입이 다른 이유(휴대폰 중복 등)로 실패하면 확인증은 그대로 남아 있어, 고쳐서 다시 보내면 됩니다.

### 비밀번호 찾기 (로그인 없이)

| 메서드 | 주소 | 본문 |
|---|---|---|
| POST | `/api/auth/v1/password/reset/code` | `{email}` |
| POST | `/api/auth/v1/password/reset` | `{email, code, newPassword, newPasswordConfirm}` |

1. 이메일을 보내면 숫자 6자리 인증번호가 메일로 갑니다(5분 유효).
2. 인증번호와 새 비밀번호를 보냅니다. 성공하면 **모든 기기가 로그아웃**되고 로그인 잠금이 풀립니다. 토큰은 주지 않으므로 로그인 화면으로 보냅니다.

- **가입하지 않은 이메일도 같은 200 응답**입니다. "가입한 이메일이면 인증번호를 보냈습니다"처럼 안내하세요. 관리자 계정에는 메일을 보내지 않습니다.
- 번호가 틀리면 `AUTH-400-04`, 만료됐거나 5번 넘게 입력했으면 `AUTH-400-05`(다시 요청), 예전 비밀번호와 같으면 `AUTH-400-07`(같은 번호로 다시 보낼 수 있음).
- 60초 안에 다시 요청하거나 이메일 하나로 하루 5번을 넘게 요청하면 429 `AUTH-429-01`. "다시 받기" 버튼은 60초 뒤에 켜세요.

### 내 정보·회원정보 변경 (로그인 필요)

| 메서드 | 주소 | 내용 |
|---|---|---|
| GET | `/api/member/v1/members/me` | 내 정보: `account`(이메일·이름·휴대폰·사는 곳·약관 동의) + 프로필 + 관심사 + 자기소개. 수정 화면을 채울 때 씁니다 |
| PUT | `/api/member/v1/members/me/profile` | 프로필 **전체 교체**. `nickname`, `city`, `district`만 필수이고, 보내지 않은 항목은 비워집니다. 소개팅/맞선을 켠 회원이 채워 둔 필수 항목을 비우면 400 `MEMBER-400-16`입니다. 바뀐 내 정보를 돌려줍니다 |
| PATCH | `/api/member/v1/members/me/profile` | 프로필 **묶음별 수정**. 보낸 묶음만 바뀜. 모양은 아래 "프로필 묶음". 응답은 바뀐 내 정보 |
| PUT | `/api/auth/v1/members/me/password` | `{currentPassword, newPassword, newPasswordConfirm}` + `X-Device-Id` 헤더 |
| PUT | `/api/auth/v1/members/me/agreements` | `{isLocationAgreed, isMarketingAgreed}` (선택 약관만) |
| POST | `/api/auth/v1/members/me/withdraw` | 탈퇴. `{password, reason(선택, 200자)}` |
| POST | `/api/member/v1/reports` | 다른 회원 신고. **`multipart/form-data`**로 `reportedUserUuid`, `reasonCode`, `description`(선택, 1000자), `files`(증거 파일 1~5개) |
| GET | `/api/member/v1/members/me/preference` | 내 이상형. 모양은 아래 "이상형 조건". `undecidedGroups`에 아직 정하지 않은 묶음 이름 |
| PUT | `/api/member/v1/members/me/preference` | 내 이상형 변경. 보낸 값으로 모두 바꿈. 화면에 보이는 항목을 모두 골라야 함 |
| PATCH | `/api/member/v1/members/me/preference` | 내 이상형 **묶음별 변경**. 보낸 묶음만 바뀜. 모양은 아래 "이상형 묶음". 응답은 이상형 전체 |
| GET | `/api/member/v1/members/me/service-mode` | 내 이용 서비스 `{serviceMode, selectable}` |
| PUT | `/api/member/v1/members/me/service-mode` | 내 이용 서비스 변경 `{serviceMode}` (`DATE` 소개팅, `MATCH` 맞선). 응답은 조회와 같음. 모드를 켜거나 끄지는 않음. 소개팅/맞선을 켠 회원이 바꿀 때 필수 항목이 모자라면 400 `MEMBER-400-14` |
| GET | `/api/member/v1/members/me/modes` | 내 모드 `{friendEnabled, datingEnabled, datingAvailable, serviceMode, selectable, requirements}`. `datingAvailable`이 `false`면 성별 때문에 소개팅/맞선을 켤 수 없음. `requirements`는 고를 수 있는 서비스마다 더 채워야 하는 항목 `[{serviceMode, missingItems}]`(아래 "소개팅/맞선 필수 항목") |
| PUT | `/api/member/v1/members/me/modes/{mode}` | 모드 켜기·끄기. `mode`는 `FRIEND`(친구찾기), `DATING`(소개팅/맞선). 요청 `{enabled, serviceMode}`이고 `serviceMode`는 소개팅/맞선을 켤 때만 쓰는 선택 값. 응답은 조회와 같음. 필수 항목이 모자라면 400 `MEMBER-400-14`이고 켜지지 않음. 끄면 새 소개만 멈추고 친구·채팅은 남음. 둘 중 하나는 켜 두어야 하므로 마지막 모드를 끄면 400 `MEMBER-400-15` |
| GET | `/api/member/v1/surveys/today` | 오늘의 맞선 설문 `{submitted, nextOpensAt, questions}` |
| POST | `/api/member/v1/surveys/today` | 오늘의 설문 제출 `{answers: [{questionId, choiceNo}]}`. 주관식 문항은 `choiceNo` 대신 `text`(200자까지). 응답은 조회와 같음 |
| GET | `/api/member/v1/surveys/answers?page=&size=` | 내 설문 답변 (최근 순). 한 줄은 `{question, choiceNo, text, surveyDate}` (`question.type` 이 `TEXT` 면 `choiceNo` 는 null) |
| GET | `/api/member/v1/members/me/sanctions` | 내가 받은 경고·정지 `{currentPoints, sanctions}` |

- 프로필 묶음: `{"job": {"jobCategory": "…", "jobDetail": "…", "incomeRange": "…"}}`처럼 바꿀 묶음만 보냅니다. **묶음 안의 항목은 모두 보내야 합니다.** 뺀 항목은 비워집니다. 묶음이 하나도 없으면 400입니다.
  - `basic`: `nickname`, `city`, `district`(모두 필수)
  - `hobby`: `hobbies`(5개까지) / `introduction`: `introductions`(3개까지, `{title, content}`)
  - `appearance`: `height`, `bodyType`, `mbti`, `bloodType`. MBTI `NONE`과 혈액형 `UNK`는 "모름"입니다. 필수 항목을 채운 것으로 보지만 **다른 회원에게는 보여 주지 마세요.** 이상형 조건에서는 맞는 것으로 세지 않습니다
  - `job`: `jobCategory`, `jobDetail`, `incomeRange`
  - `lifestyle`: `isSmoker`, `smokingAmount`, `smokeType`, `isDrinker`, `drinkingAmount`, `drinkingType`, `religion`
  - `education`: `educationLevel`, `elementarySchool`, `middleSchool`, `highSchool`, `university`, `major`
  - `family`: `maritalStatus`, `hasChildren`, `marriagePlan`, `siblingOrder`
  - 소개팅/맞선을 켠 회원이 채워 둔 필수 항목을 비우면 400 `MEMBER-400-16`이고 아무것도 바뀌지 않습니다.
- 이상형 묶음: 프로필과 같은 방식입니다. 한 묶음만 저장해도 필수 항목 `PREFERENCE`는 채운 것으로 봅니다.
  - `basic`: `minAge`, `maxAge`, `minHeight`, `maxHeight`, `cities` / `hobby`: `hobbies`
  - `appearance`: `bodyTypes`, `mbtis`, `bloodTypes` / `career`: `jobCategories`, `incomeRanges`, `educationLevels`
  - `lifestyle`: `smoker`, `drinker`, `religions` / `family`: `maritalStatuses`, `hasChildren`, `marriagePlans`, `siblingOrders`
- 소개팅/맞선 필수 항목: 다 채운 회원만 켤 수 있고 소개됩니다. 이미 켠 회원이 모자라면 모드는 켜진 채 소개만 멈추고, 채우면 다시 소개됩니다.
  - 소개팅과 맞선 공통: `PHOTO`(사진 3장), `ID_PHOTO`(증명사진 1장), `HOBBY`(관심사), `INTRODUCTION`(자기소개), `HEIGHT`(키), `JOB`(직업), `EDUCATION`(최종 학력), `RELIGION`(종교), `SMOKING`(흡연), `DRINKING`(음주), `PREFERENCE`(이상형. 묶음 하나라도 저장하면 됨)
  - 맞선만: `INCOME`(소득), `BODY_TYPE`(체형), `MARITAL_STATUS`(결혼 여부), `CHILDREN`(자녀), `MARRIAGE_PLAN`(결혼 계획), `SIBLING`(형제 관계), `MBTI`, `BLOOD_TYPE`(혈액형)
  - 가입할 때 `serviceMode`를 보낸 회원은 모드가 켜지지만, 사진과 이상형을 채울 때까지 소개되지 않습니다.
- 이름·휴대폰·생년월일·성별·이메일은 바꿀 수 없습니다(보내도 무시). 다른 회원과 같은 닉네임이면 409 `MEMBER-409-01`.
- 비밀번호를 바꾸면 **다른 기기는 모두 로그아웃**되고, 응답 `data.tokenInfo`의 새 토큰으로 이 기기의 로그인을 이어 갑니다(저장된 토큰을 바꿔 두세요).
- 탈퇴: 바로 상태가 탈퇴로 바뀌고 **모든 기기가 로그아웃**됩니다(저장된 토큰을 지우세요). 이후 로그인은 410 `AUTH-410-01`, 같은 이메일·휴대폰·CI로 가입하면 403 `AUTH-403-01`. 재가입 허용 기간은 서버 설정 `nova.auth.withdrawal.rejoin-after`(예: `30d`, 비우면 재가입 불가)로 정합니다.
  - 재가입 대기 기간이 설정돼 있고 아직 지나지 않았으면 `AUTH-403-10`이며, 메시지에 다시 가입할 수 있는 일시가 들어 있습니다. 영구 정지·영구 반려는 `AUTH-403-01`입니다.
  - 서버 설정 `nova.auth.withdrawal.purge-after`(예: `6m` = 6개월, 비우면 지우지 않음)가 지나면 매일 새벽에 이름·연락처·프로필·사진·채팅·알림·문의·설문 답변을 **되돌릴 수 없게 지웁니다**. 그 뒤에는 같은 정보로 새로 가입할 수 있습니다. 단, 영구 정지이거나 제재 점수가 유효하면(2년) 가입할 수 없습니다. 신고 기록과 증거는 남습니다.
- 비밀번호 오류: 지금 비밀번호가 틀리면 `AUTH-400-06`(로그인 실패 횟수에 들어가 5번이면 `AUTH-423-01`), 새 비밀번호가 지금과 같으면 `AUTH-400-07`.

### 회원 소개·친구·차단 (로그인 필요)

| 메서드 | 주소 | 내용 |
|---|---|---|
| GET | `/api/member/v1/recommendations` | 오늘 소개된 회원. 보통 3명이고 더 많을 수 있음 `[{userUuid, nickname, age, city, mainImage, commonHobbies, score, similarCategories, lastActive}]`. `lastActive`는 `TODAY`·`WITHIN_3_DAYS`·`WITHIN_WEEK`, 더 오래됐으면 null |
| GET | `/api/member/v1/recommendations/{userUuid}` | 소개된 회원의 프로필 `{summary, images, hobbies, introductions, educationLevel, religion, matchInfo, basicInfo, matchedConditions, answerRate, photoReviewed, canRequest}`. `basicInfo`는 `{height, bodyType, mbti, bloodType, jobCategory, smoker, drinker}`(없으면 null), `matchedConditions`는 내 이상형 조건 중 맞는 수(조건이 없으면 null), `answerRate`는 최근 90일 친구 요청에 답한 비율 %(5개 미만이면 null), `canRequest`는 지금 친구 요청을 보낼 수 있는지(false면 버튼을 막으세요. 이유는 알려 주지 않음) |
| POST | `/api/member/v1/friend-requests` | 친구 요청 보내기. `{userUuid, mode}` → `{requestId, status}` |
| GET | `/api/member/v1/friend-requests?direction=&mode=` | 친구 요청 목록. `RECEIVED`(받은 것) 또는 `SENT`(보낸 것) `[{requestId, mode, member, status, requestedAt, expiresAt}]` |
| POST | `/api/member/v1/friend-requests/{requestId}/accept` | 수락 (받은 사람) |
| POST | `/api/member/v1/friend-requests/{requestId}/reject` | 거절 (받은 사람) |
| DELETE | `/api/member/v1/friend-requests/{requestId}` | 요청 취소 (보낸 사람) |
| GET | `/api/member/v1/friends?mode=` | 친구 목록 `[{mode, member, friendsSince}]` |
| DELETE | `/api/member/v1/friends/{userUuid}?mode=` | 친구 삭제 (이 모드만) |
| GET | `/api/member/v1/chat-rooms?mode=` | 채팅방 목록 `[{roomId, mode, member, lastMessage, lastActiveAt, unreadCount, sendable, endsAt, myTurn}]`. `endsAt`은 소개팅·맞선에서 친구인 동안만(말이 없으면 끝나는 시각), `myTurn`은 내가 답할 차례 |
| GET | `/api/member/v1/chat-rooms/{roomId}/messages?before=&after=&size=` | 대화 보기와 새 대화 확인 `{messages, hasMore, partnerReadMessageId, sendable, endsAt, myTurn}` |
| POST | `/api/member/v1/chat-rooms/{roomId}/messages` | 보내기. `{content}` → `{messageId, mine, content, imageUrl, sentAt}` |
| POST | `/api/member/v1/chat-rooms/{roomId}/images` | 사진 보내기. **`multipart/form-data`**로 `file` 한 장. 응답은 보내기와 같음 |
| GET | `/api/member/v1/chat-rooms/{roomId}/messages/{messageId}/image` | 대화의 사진 보기. 응답 본문이 JPEG 파일 |
| POST | `/api/member/v1/chat-rooms/{roomId}/read` | 읽음 처리. `{messageId}` |
| 웹소켓 | `/api/member/v1/chat-socket` | 채팅 신호 받기. 새 대화와 읽음이 생기면 `{type, roomId}`를 보냄 |
| GET | `/api/member/v1/notifications?before=&size=&mode=` | 알림함 `{notifications: [{notificationId, type, mode, member, referenceId, read, notifiedAt}], unreadCount, nextBefore}` |
| POST | `/api/member/v1/notifications/read` | 알림 읽음 처리. `{notificationId, mode}`의 번호까지 모두 읽음 |
| GET·PUT | `/api/member/v1/notifications/settings` | 알림 받기 설정 `{meeting, friendChat, introduction, notice}` (PUT 은 네 개 모두). 끈 종류는 알림함에도 안 쌓임. 계정 알림은 끌 수 없음 |
| POST | `/api/member/v1/inquiries` | 고객센터에 문의하기. **`multipart/form-data`**로 `category`, `title`(100자), `content`(2000자), `files`(선택, 3개까지) |
| GET | `/api/member/v1/inquiries?page=&size=` | 내 문의 목록 (최근 순). 한 줄은 `{inquiryId, category, title, status, inquiredAt, answeredAt}` |
| GET | `/api/member/v1/inquiries/{inquiryId}` | 내 문의 상세 `{summary, content, files, answer}` |
| GET | `/api/member/v1/inquiries/{inquiryId}/files/{fileId}` | 내 문의의 첨부 파일. 응답 본문이 파일 |
| GET | `/api/member/v1/blocks` | 내가 차단한 회원 `[{userUuid, nickname, blockedAt}]` |
| POST | `/api/member/v1/blocks` | 회원 차단. `{userUuid}` |
| DELETE | `/api/member/v1/blocks/{userUuid}` | 차단 해제 |

- 소개된 회원의 프로필: `educationLevel`(최종 학력)과 `religion`(종교)은 소개팅·맞선 모두 옵니다. `matchInfo`(`{incomeRange, maritalStatus, hasChildren, marriagePlan, siblingOrder}`)는 **나와 상대가 모두 맞선 회원일 때만** 오고 아니면 `null`입니다. 아직 서류 확인이 없으므로 모두 "본인 입력"으로 표시해 주세요.
- 이성 회원만 소개합니다. 한국 시간으로 날짜가 바뀌기 전에는 같은 회원이 나오고, 한 번 소개한 회원은 다시 소개하지 않습니다.
- **같은 서비스를 쓰는 회원끼리만** 소개합니다. 만 19~23세는 소개팅(`FRIEND`), 31세부터는 맞선(`MATCH`)이고, 24~30세는 둘 중 하나를 고릅니다(고르지 않으면 소개팅).
  - 나이 구간은 서버 설정이라 바뀔 수 있으므로 화면에서 계산하지 말고 `selectable`을 쓰세요. 하나뿐이면 고르는 화면을 숨깁니다.
  - 생일이 지나 구간이 바뀌면 서비스가 자동으로 바뀝니다. 이미 맺은 친구와 오늘의 소개는 그대로입니다.
- 맞선 설문: 맞선(`MATCH`) 회원에게 매일 질문을 최대 3개 합니다(서버 설정 `nova.auth.survey.daily-count`, 1~3). 맞선 회원이 아니면 403 `MEMBER-403-03`이므로 부르지 마세요.
  - 한국 시간 13시에 새로 열려 다음 날 13시까지입니다. 다음에 열리는 때는 `nextOpensAt`입니다.
  - **`questions`가 비어 있지 않을 때만** 설문을 띄우세요. 문항의 `type`이 `TEXT`면 보기 대신 글 입력창을 보여 주세요. 제출했거나 물을 질문이 없으면 빈 목록입니다. 닫아도 되고, 닫은 질문은 다음에 다시 나옵니다.
  - 답한 질문은 1년 동안 다시 나오지 않습니다. 1년이 지나면 새 질문이 모자란 날에만 다시 나옵니다. 다시 답하면 예전 답은 새 답으로 바뀌고, 답하기 전까지는 예전 답을 소개 점수에 씁니다.
  - `questions`는 `[{questionId, category, question, choices: [{choiceNo, text}]}]`이고 글자는 `Accept-Language` 언어로 옵니다. 답변 목록의 `question`도 같은 모양입니다.
  - 받은 질문에 모두 답해야 하고, 낸 뒤에는 고칠 수 없으니 먼저 알려 주세요. 이미 냈으면 409 `MEMBER-409-14`, 답하는 동안 질문이 바뀌었으면 409 `MEMBER-409-19`이므로 다시 조회하세요.
  - 답변은 본인만 볼 수 있습니다. 다른 회원이나 관리자에게 누가 무엇을 골랐는지 보여 주지 않습니다.
- 이상형 조건. **화면에 보이는 항목은 모두 골라야 저장됩니다**("상관없음" 없음)
  - 빈 항목이 있으면 400(`MEMBER-400-22`), 나이가 범위 밖이면 400(`MEMBER-400-23`). 소개팅 19~30세, 맞선 24~49세, 키 140~200cm(5cm 단위)
  - 직업군·최종 학력은 목록에 하나만 담습니다
  - 소개팅에서는 연 소득과 결혼·가족 조건을 검사하지 않습니다
  - PATCH는 보낸 묶음만 검사합니다
  - 범위: `minAge`·`maxAge`(소개팅 만 19~30세, 맞선 만 24~49세), `minHeight`·`maxHeight`(140~200cm, 5cm 단위)
  - 여러 개 고르기: `cities`(최대 3곳, 가입할 때 보내는 `city`와 같은 값), `mbtis`, `bloodTypes`, `educationLevels`, `jobCategories`, `religions`, `bodyTypes`, `incomeRanges`, `maritalStatuses`, `marriagePlans`, `siblingOrders`, `hobbies`. 가입할 때 쓰는 코드를 그대로 보냅니다.
  - 하나 고르기(`Y`/`N`): `smoker`, `drinker`, `hasChildren`
- **나이만 꼭 지키고**, 나머지는 맞는 조건이 많은 회원부터 소개합니다. 조건에 맞지 않는 회원도 나올 수 있으므로 화면에 "먼저 소개해 드려요"처럼 안내해 주세요.
- 소개팅에서는 연 소득·결혼·가족 조건(`incomeRanges`, `maritalStatuses`, `marriagePlans`, `siblingOrders`, `hasChildren`)을 소개 순서에 쓰지 않습니다. 저장된 값은 그대로 남아 맞선으로 돌아가면 다시 씁니다.
- 이상형을 바꿔도 이미 나온 오늘의 소개는 바뀌지 않습니다. 다음 날 소개부터 반영됩니다.
- 하루 3명이 기본이고, 따로 추가된 소개가 있으면 4명 이상일 수 있으니 받은 만큼 모두 보여 주세요. 소개할 회원이 모자라면 3명보다 적거나 빈 배열입니다. 성별이 기타(`O`)인 회원에게는 아직 소개하지 않으므로 빈 배열입니다.
- `score`(0~100)는 관심사, 나이, 사는 곳, 생활 습관을 더한 "잘 맞는 정도"입니다. 성사 확률이 아니므로 "매칭 확률"로 표시하지 마세요.
  - 맞선에서 두 회원이 함께 답한 설문 문항이 5개 이상이면 설문으로 점수를 올리거나 내립니다. 답이 반보다 많이 비슷하면 오르고, 적게 비슷하면 내려갑니다. 바뀌는 폭은 5개면 최대 10%, 30개부터 최대 40%입니다. 5개보다 적으면 설문은 빼고 계산합니다.
  - `similarCategories`는 설문에서 생각이 비슷한 분류 코드(최대 3개, 비슷한 것부터)입니다. "돈에 대한 생각이 비슷해요"처럼 보여 주세요. 상대가 고른 답은 알려 주지 않습니다. 함께 답한 문항이 분류마다 3개 이상일 때만 나오고, 없으면 빈 목록입니다. 분류 이름은 아래 맞선 설문 문항의 `category`와 같습니다.
- 프로필은 **나에게 소개된 회원(지난 소개 포함), 나에게 친구 요청을 보낸 회원, 친구만** 볼 수 있습니다. 그 밖이거나 정지·탈퇴했거나 차단·신고한 사이면 404 `AUTH-404-01`입니다.
- **친구·채팅·알림은 모드별로 나뉩니다.** `mode`는 `FRIEND`(친구찾기), `DATING`(소개팅/맞선)이고, 같은 회원과 두 모드에서 따로 친구가 되고 채팅방도 따로 생깁니다.
  - 친구 요청·친구·채팅방 목록에 `mode`를 넣지 않으면 `DATING`입니다. 이미 맺은 친구와 채팅방은 모두 `DATING`입니다. 요청 수락·거절·취소와 대화는 번호로 하므로 `mode`가 필요 없습니다.
  - 알림함은 `mode`를 넣으면 그 모드의 알림과 계정 알림(제재·문의·가입 승인, `mode`가 `null`)만 주고, 넣지 않으면 전부 줍니다. 읽음 처리도 같습니다.
  - 친구 삭제는 그 모드만 끝냅니다. 차단과 신고는 두 모드를 모두 끝냅니다.
  - 친구찾기 친구 요청은 아직 보낼 수 없습니다(404 `AUTH-404-01`). 모임 참여 기능이 생기면 같은 모임의 확정자끼리 보냅니다.
  - 프로필 보기(`/recommendations/{userUuid}`)는 소개팅/맞선용입니다. 친구찾기에서만 친구인 회원은 404입니다.
- 친구 요청은 나에게 소개된 회원에게 **한 번만** 보낼 수 있습니다. 취소하거나 거절당한 뒤에는 다시 보낼 수 없습니다(409 `MEMBER-409-06`). 상대가 먼저 보낸 요청이 있으면 `status`가 `ACCEPTED`이고 바로 친구가 됩니다.
  - **친구를 삭제하면 두 회원 모두 다시 한 번 요청할 수 있습니다.** 소개 기록이 없어도 됩니다. 다시 친구가 되면 예전 채팅방(`roomId`)과 대화를 이어서 씁니다. 상대에게는 삭제를 알리지 않습니다. 차단·신고로 끝난 사이는 차단을 풀어도 요청할 수 없습니다(409 `MEMBER-409-06`).
  - 다시 요청하면 `requestId`가 예전 요청과 같을 수 있습니다. 요청 목록은 요청한 시각(`requestedAt`)이 최근인 순서입니다.
  - 7일(`expiresAt`) 안에 답하지 않으면 끝납니다. 이미 끝난 요청에 수락·거절·취소하면 409 `MEMBER-409-07`, 내 요청이 아니면 404 `MEMBER-404-06`입니다.
  - 받은 요청은 아직 답할 수 있는 것만 옵니다. 푸시 알림이 없으므로 앱을 열 때 조회해 **개수를 표시**해 주세요.
  - 보낸 요청의 `status`는 `PENDING`(대기 중), `ACCEPTED`(친구), `ENDED`(종료)입니다. **거절당해도 7일 동안 `PENDING`으로 옵니다.** 거절됐다고 표시하지 마세요.
  - `member`는 소개 카드와 같은 모양입니다. 정지된 회원은 요청과 친구 목록에서 숨기고, 풀리면 다시 나옵니다.
- 알림함(`/notifications`)은 종류만 주고 문장은 주지 않습니다. `type`을 보고 앱이 언어에 맞게 문장을 만드세요.
  - `NEW_CHAT`(referenceId=채팅방, member 없음): 방마다 안 읽은 알림 하나. `TODAY_RECOMMENDATION`(오전 9시), `TODAY_SURVEY`(오후 1시)는 전날 것을 지우고 새로 생김. **모르는 `type`은 무시하세요.**

  | `type` | 뜻 | `referenceId` |
  |---|---|---|
  | `FRIEND_REQUEST_RECEIVED` | 친구 요청을 받음 | 친구 요청 번호 |
  | `FRIEND_ACCEPTED` | 내 요청이 수락됨 | 채팅방 번호 |
  | `MATCH_APPROVED`, `MATCH_REJECTED` | 맞선 승인·반려 | 없음(`null`) |
  | `DATING_ENDING_SOON`, `DATING_AGE_ENDED` | 만 30세 매달 1일 종료 예정 안내, 만 31세 소개팅 종료 | 없음(`null`) |
  | `CHAT_ENDING`, `CHAT_ENDED` | 소개팅·맞선 대화가 곧 끝남(7일째, 하루 전), 말이 없어 끝남 | 채팅방 번호 |
  | `INACTIVITY` | 미접속 안내. `referenceId`가 며칠째(5, 7, 23, 30) | 며칠째 |
  | `MODE_ENDED` | 관리자가 모드를 끝냄 | 없음(`null`) |
  | `DATING_APPROVED`, `DATING_REJECTED` | 소개팅 승인·반려. 사유는 `/members/me/dating-application` | 없음(`null`) |
  | `SIGNUP_APPROVED`, `SIGNUP_REJECTED` | 가입 승인·반려. 반려 사유는 `/members/me/approval` | 없음(`null`) |
  | `SANCTIONED` | 제재를 받음. 내용은 `/members/me/sanctions` | 제재 번호 |
  | `INQUIRY_ANSWERED` | 내 문의에 답변이 달림 | 문의 번호 |
  | `NEW_RECOMMENDATION` | 새로운 회원이 소개됨. `member`의 프로필을 열 수 있음 | 없음(`null`) |

  - `member`는 친구 알림과 소개 알림에만 있습니다. 정지·탈퇴했거나 차단·신고한 회원의 알림은 목록과 `unreadCount`에서 빠집니다.
  - 더 보려면 `nextBefore`를 `before`에 넣습니다. `null`이면 끝입니다. 빠진 알림 때문에 한 번에 `size`보다 적게 올 수 있으므로 개수로 끝을 판단하지 마세요.
  - 새 채팅은 알림함에 없습니다. 채팅방 목록의 `unreadCount`를 쓰세요. 친구 요청 거절도 알리지 않습니다.
  - 모르는 `type`이 오면 그 알림만 건너뛰세요. 나중에 종류가 늘어납니다. 90일이 지난 알림은 지워집니다.
- 고객센터 문의: 종류(`category`)는 `ACCOUNT`(계정), `MATCHING`(매칭·채팅), `REPORT`(신고·제재), `ERROR`(오류), `OTHER`(기타)이고, 상태(`status`)는 `RECEIVED`(접수), `ANSWERED`(답변 완료)입니다.
  - 가입 승인을 기다리는 회원도 문의할 수 있습니다. 로그인하지 못하는 회원은 아직 문의할 수 없습니다.
  - 하루에 5개까지이고(한국 시간 0시부터) 넘으면 429 `MEMBER-429-01`입니다. 추가 질문은 새 문의로 받습니다. 고치거나 지울 수 없습니다.
  - 첨부 파일은 선택이고 3개까지, 개당 10MB까지입니다. 넘으면 400 `MEMBER-400-10`, 받을 수 없는 형식이면 400 `MEMBER-400-07`입니다. 형식은 회원 신고의 증거 파일과 같습니다.
  - `files`는 `[{fileId, fileName, image, size, url}]`이고, `url`은 토큰을 함께 보내 받습니다. 제목·내용·답변은 원래 글자이므로 **HTML로 넣지 말고 글자로만** 보여 주세요.
  - 답변이 달리면 알림함에 `INQUIRY_ANSWERED`가 옵니다. 내 문의가 아니거나 없으면 404 `MEMBER-404-09`입니다.
- 채팅방은 친구가 되면 그 모드에 자동으로 생깁니다. 만드는 API는 없습니다.
  - 대화 보기: 처음에는 조건 없이 최근 50개, 위로 올리면 `before`에 가장 오래된 `messageId`, 새 대화는 `after`에 가장 최근 `messageId`(대화가 없으면 0)를 보냅니다. `messages`는 항상 오래된 것부터입니다.
  - 새 대화는 아래 "채팅 신호"가 오면 `after`로 받습니다. **신호 연결이 끊겨 있을 때만** 채팅 화면이 보이는 동안 3초마다 `after`로 확인하세요. `hasMore`가 `true`면 바로 이어서 조회합니다.
  - 화면에 보인 마지막 `messageId`로 읽음 처리합니다. 내가 보낸 대화의 번호가 `partnerReadMessageId`보다 크면 상대가 아직 읽지 않은 것입니다.
  - 내용은 1,000자까지이고, `&`, `<` 등을 바꾸지 않은 원래 글자입니다. **HTML로 넣지 말고 글자로만** 보여 주세요.
  - 사진은 한 장이 대화 하나입니다. JPEG·PNG, 10MB까지이고 아니면 400 `MEMBER-400-02`입니다. 사진 대화는 `content`가 `null`이고 `imageUrl`이 있으므로, 목록의 `lastMessage`에는 "사진"이라고 보여 주세요. `imageUrl`은 토큰을 함께 보내 받고, 없으면 404 `MEMBER-404-08`입니다.
  - 친구를 삭제하면 `sendable`이 `false`입니다. 지난 대화는 볼 수 있지만 보내면 409 `MEMBER-409-10`입니다. 다시 친구가 되면 `true`로 돌아옵니다.
  - 차단하거나 신고하면 양쪽 모두에게서 사라지고, 차단을 풀어도 돌아오지 않습니다. 내 채팅방이 아니거나 사라졌으면 404 `MEMBER-404-07`입니다.
- 채팅 신호: 앱이 화면에 있는 동안 웹소켓 연결을 하나 유지합니다. 주소는 `wss://{게이트웨이}/api/member/v1/chat-socket`(로컬은 `ws://`)입니다.
  - 연결할 때 다른 API처럼 `Authorization: Bearer {accessToken}`과 `X-Nova-Secret` 헤더를 보냅니다. 토큰을 주소에 넣지 마세요. 브라우저는 웹소켓에 헤더를 붙일 수 없으므로 앱의 웹 버전은 3초마다 확인하는 방식을 그대로 씁니다.
  - 받는 내용은 `{"type":"NEW_MESSAGE","roomId":12}`(새 대화)와 `{"type":"READ","roomId":12}`(읽음)입니다. **대화 내용은 오지 않습니다.** 그 방을 보고 있으면 대화 보기를 `after`로, 아니면 채팅방 목록을 다시 조회합니다. `READ`면 응답의 `partnerReadMessageId`로 읽음 표시를 바꿉니다.
  - 내가 보내거나 읽은 것도 나의 모든 기기에 옵니다. 같은 `messageId`를 두 번 그리지 않게 합니다. 모르는 `type`은 무시합니다.
  - 앱에서 보내는 것은 없습니다. 보내기와 읽음 처리는 지금의 API를 씁니다. 1KB보다 큰 글을 보내면 끊깁니다.
  - 연결 중에 access token이 만료돼도 끊기지 않습니다. 다시 연결할 때는 새 토큰을 보냅니다.
  - 끊긴 값(close code)이 `4001`이면 로그아웃·정지된 것이므로 다시 연결하지 않고 로그인 상태를 확인합니다(최대 30초쯤 늦게 옵니다). `4002`는 같은 기기가 새로 연결해 예전 연결을 끊은 것이므로 무시합니다. 그 밖에는 1초, 2초, 4초처럼 간격을 늘려(최대 30초) 다시 연결합니다.
  - 연결되면(다시 연결 포함) 그사이 놓친 신호가 있을 수 있으므로 채팅방 목록과 보고 있는 방의 `after`를 한 번 조회합니다. 앱이 뒤로 가면 연결을 끊고, 돌아오면 다시 연결합니다.
  - 연결이 거절되면: 토큰 문제 401, `X-Nova-Secret` 오류·승인 대기 회원·관리자 계정 403, 너무 잦은 연결 429입니다.
- 차단하거나 신고하면 친구와 대기 중인 요청이 끝납니다. 차단을 풀어도 되살아나지 않습니다.
- 차단하면 서로 소개되지 않고 서로의 프로필도 볼 수 없습니다. 상대에게 알리지 않습니다. 본인은 400 `MEMBER-400-05`입니다.
- 신고한 사이도 양쪽 모두 똑같이 막힙니다. 기각된 신고도 포함하고, 차단과 달리 풀 수 없습니다. 상대의 카드는 오늘 소개 목록에서도 빠지므로 신고한 뒤에는 목록을 다시 조회해 주세요.
- 사진은 아래 "프로필 사진"처럼 토큰을 함께 보내 받습니다.

### 비회원 1:1 문의 (광고 사이트용, 로그인 없이)

| 메서드 | 주소 | 내용 |
|---|---|---|
| POST | `/api/member/v1/guest-inquiries` | 문의하기. `{category, name, email, title, content, password, privacyAgreedYn}`. 응답 `{inquiryNo, inquiredAt}` |
| POST | `/api/member/v1/guest-inquiries/lookup` | 답변 확인. `{inquiryNo, password}`. 응답 `{category, title, content, status, inquiredAt, answer, answeredAt}` |

- `category`: `SERVICE`(서비스 이용), `SIGNUP`(가입), `PARTNERSHIP`(제휴·광고), `OTHER`(기타). 이름 50자, 이메일 100자, 제목 100자, 내용 2,000자, 조회 비밀번호 6~20자이고 `privacyAgreedYn`은 `"Y"`만 받습니다.
- **답변을 메일로 보내지 않습니다.** 접수 번호(`7KQ2-M9XD-R4TA` 모양)와 조회 비밀번호로만 볼 수 있고 다시 찾을 수 없으니, 접수 화면에서 번호를 크게 보여 주고 보관하라고 안내하세요. 확인할 때는 소문자이거나 `-`가 없어도 됩니다.
- 접수 번호나 비밀번호가 틀리면 404 `MEMBER-404-11`이고 어느 쪽이 틀렸는지는 알려 주지 않습니다. 한 접수 번호에 10분 안에 5번 틀리면 429 `MEMBER-429-02`입니다.
- 같은 IP에서 하루 5건(한국 시간 0시부터)을 넘으면 429 `MEMBER-429-01`입니다. 파일은 붙일 수 없습니다.
- 답변하고 서버 설정 `nova.auth.guest-inquiry.purge-after`(예: `1y` = 1년, 비우면 지우지 않음)가 지나면 매일 새벽에 지웁니다. 답변하지 않은 문의는 지우지 않습니다. 개인정보 동의 문구의 보관 기간과 같아야 합니다.
- 제목·내용·답변은 원래 글자이므로 **HTML로 넣지 말고 글자로만** 보여 주세요. 접수 번호와 비밀번호를 주소(URL)에 넣지 마세요.

### 관리자 (관리자 화면용)

| 메서드 | 주소 | 내용 |
|---|---|---|
| POST | `/api/auth/v1/login/admin` | 관리자 로그인 (인증 없이). 본문 `{loginId, password}`, 응답 `{loginId, name, tokenInfo}`. `X-Device-Id`는 일반 로그인과 같음 |
| GET | `/api/auth/v1/admin/accounts` | 관리자 목록 (최고관리자만). `[{userUuid, loginId, name, role, status, passwordChangeRequired, lastLoginAt, createdAt}]` |
| POST | `/api/auth/v1/admin/accounts` | 관리자 계정 추가 (최고관리자만). 본문 `{loginId(선택), name, role}`, 응답 `{userUuid, loginId, name, role, initialPassword}` |
| POST | `/api/auth/v1/login/admin/password` | 초기 비밀번호를 바꾸고 로그인 (인증 없이). 본문 `{loginId, currentPassword, newPassword, newPasswordConfirm}` + `X-Device-Id` 헤더. 응답은 관리자 로그인과 같음 |
| POST | `/api/auth/v1/admin/accounts/{loginId}/password/reset` | 다른 관리자의 비밀번호 초기화 (최고관리자만). 본문 없음, 응답 `{loginId, initialPassword}` |
| POST | `/api/auth/v1/admin/accounts/{loginId}/suspend` | 다른 관리자 사용 중지 (최고관리자만). 본문 없음 |
| POST | `/api/auth/v1/admin/accounts/{loginId}/resume` | 다른 관리자 다시 사용 (최고관리자만). 본문 없음 |
| PUT | `/api/auth/v1/admin/accounts/{loginId}/role` | 다른 관리자 권한 변경 (최고관리자만). 본문 `{role}` |
| DELETE | `/api/auth/v1/admin/accounts/{loginId}` | 다른 관리자 삭제 (최고관리자만). 본문 없음 |
| POST | `/api/auth/v1/admin/me/withdraw` | 관리자 본인 탈퇴 (관리자 토큰 필요). `{password, reason(선택)}` |
| GET | `/api/member/v1/admin/members` | 회원 목록. `nickname`은 일부 일치, `name`은 이름 전체 일치. 조건(모두 선택) `nickname, name, status, gender, serviceMode, memberType, approval, joinedFrom, joinedTo, minAge, maxAge, city, reported, lastLoginFrom, lastLoginTo, inactiveDays, dormant, sort, page(0부터), size(기본 20, 최대 100)` |
| POST | `/api/member/v1/admin/members/search` | 이메일·휴대폰으로 회원 찾기. 본문 `{contact}`, 응답은 목록 한 줄의 배열 |
| GET | `/api/member/v1/admin/members/{userUuid}` | 회원 상세 `{summary, suspendedReason, suspendedAt, suspendedUntil, withdrawnAt, purgedAt, rejectedReason, rejectedAt, info, images}`. `purgedAt`이 있으면 개인정보를 지운 탈퇴 회원 |
| GET | `/api/member/v1/admin/members/{userUuid}/memos?page=&size=` | 회원 메모 목록 (매니저 이상, 최근 순). 한 줄은 `{memoId, content, writtenBy, writtenAt, deletable}` |
| POST | `/api/member/v1/admin/members/{userUuid}/memos` | 회원 메모 쓰기 (매니저 이상). `{content}`(500자). 응답은 목록의 한 줄과 같음 |
| DELETE | `/api/member/v1/admin/members/{userUuid}/memos/{memoId}` | 회원 메모 삭제 (쓴 사람과 최고관리자만) |
| GET | `/api/member/v1/admin/members/{userUuid}/matching-candidates?page=&size=` | 수동 매칭 후보 (관리자 이상, 점수가 높은 순서). 한 줄은 `{userUuid, nickname, age, city, score: {total, hobby, age, region, lifestyle, survey, surveyCount}, introduced}` |
| POST | `/api/member/v1/admin/manual-matchings` | 두 회원 소개 (관리자 이상). `{userUuid, targetUserUuid, reason}`(이유 500자). 응답은 기록의 한 줄과 같음 |
| GET | `/api/member/v1/admin/manual-matchings?page=&size=` | 수동 매칭 기록 (관리자 이상, 최근 순). 한 줄은 `{manualMatchingId, members: [{userUuid, nickname, introduced, viewed, requested}], score, reason, friends, matchedBy, matchedAt}` |
| POST | `/api/member/v1/admin/members/{userUuid}/suspend` | 회원 정지 (관리자 이상). 본문 `{reason}` |
| POST | `/api/member/v1/admin/members/{userUuid}/resume` | 회원 정지 해제 (관리자 이상). 본문 없음 |
| POST | `/api/member/v1/admin/members/{userUuid}/modes/{FRIEND,DATING}/end` | 모드 끝내기 `{reason}` (관리자 이상). 소개팅/맞선은 승인도 거두고 친구찾기가 켜짐. 남은 모드가 없으면 400 `MEMBER-400-15` |
| POST | `/api/member/v1/admin/members/{userUuid}/approve` | 가입 승인 (매니저 이상). 본문 없음 |
| POST | `/api/member/v1/admin/members/{userUuid}/reject` | 가입 반려 (매니저 이상). 본문 `{reason, type, opinion}`. `type`은 `RETRY`(기본)·`DAYS30`·`PERMANENT`. 매니저가 30일·영구를 고르면 `opinion`(500자)이 필수이고 관리자에게 올라감 |
| POST | `/api/member/v1/admin/members/{userUuid}/reject/decision` | 올라온 반려 결정 (관리자 이상). 본문 `{decision, type, note}`. `UPHOLD`·`CHANGE`·`APPROVE`·`RETURN`, `UPHOLD`가 아니면 `note` 필수 |
| POST | `/api/member/v1/admin/members/{userUuid}/application/open` | 가입 심사 열기 `{editable, applications, changedItems}`. `changedItems`는 지난번 반려 때와 달라진 항목(`PHOTO`, `NICKNAME` 등, 처음 신청이면 `null`). 승인·반려 결과는 회원 이메일로도 보냄. `assignee`는 담당자 "이름(아이디)". **담당자와 최고관리자만 처리**(403 `MEMBER-403-05`), 연 사람은 30분 동안 잠금. 올라온 30일·영구 반려는 관리자 이상 |
| GET | `/api/member/v1/admin/signup-applications/assignees`, `/dating-applications/assignees` | 담당자 후보 `[{loginId, name, role}]` (최고관리자) |
| PUT | `/api/member/v1/admin/members/{userUuid}/application/assignee`, `/dating-application/assignee` | 담당자 변경 `{loginId}` (최고관리자). 후보가 아니면 400 `MEMBER-400-24` |
| GET | `/api/member/v1/admin/members/{userUuid}/activities` | 회원 활동 정보: `preference`, `preferenceRequired`, `signupApplications`, `datingApplications`, `counts`, `reportsMade`, `reportsReceived`, `sanctions`, `inquiries`, `surveyAnswers`(매니저에게는 null. 객관식은 `choiceNo`와 보기 글 `choiceText`). 맞선 회원은 관리자 이상 |
| GET | `/api/member/v1/admin/members/{userUuid}/status-history` | 상태 이력(최신 순) `[{changedAt, from, to, reason, actorLoginId}]`. 이 기능 이후의 변경만 있음. 맞선 회원은 관리자 이상 |
| GET | `/api/member/v1/admin/members/{userUuid}/access-days` | 로그인한 날짜(최신 순, 기본 5개씩) `[{date, count, lastAt}]`. 이 기능 이후의 기록만 있음 |
| GET | `/api/member/v1/admin/members/{userUuid}/access-days/{date}` | 그날의 접속 기록 `[{loggedAt, deviceId, deviceType, appVersion, ipAddress}]`. IP 는 관리자 이상만(매니저 null) |
| POST | `/api/member/v1/admin/members/{userUuid}/name` | 이름 보기 `{reason}` → `{name}`. 활동 기록에 남음. 맞선 회원은 관리자 이상. 신고·문의·제재 응답의 회원에는 가린 이름 `name` 이 함께 옴 |
| POST | `/api/auth/v1/admin/users/{userUuid}/password/reset` | 회원 비밀번호 초기화 `{reason}` (관리자 이상). 전체 로그아웃·잠금 해제·메일. 회원은 비밀번호 찾기로 새로 정함 |
| GET | `/api/member/v1/admin/signup-applications` | 신청 목록 `?status=&appealOnly=&assignee=&attempt=&minAge=&maxAge=&page=&size=` → `{counts, totalElements, content}`. `attempt`는 `FIRST`·`AGAIN`(다시 신청), 줄에 `attemptNo`, `age`(만 나이). `assignee`는 `ME`·`NONE`·`OTHER`(건수 `counts`에는 적용 안 됨). 줄의 `inReview`가 true 면 "심사 중" |
| POST | `/api/member/v1/admin/members/{userUuid}/appeal` | 영구 반려 이의 처리 (관리자 이상). 본문 `{accept}`. 처음 결정한 사람은 불가(다른 관리자·최고관리자가 없는 최고관리자만 가능) |
| GET | `/api/member/v1/admin/dating-applications` | 소개팅 신청 목록. 조건·응답은 가입 신청 목록과 같음 |
| POST | `/api/member/v1/admin/members/{userUuid}/dating-application/{approve, reject, reject/decision, open, appeal}` | 소개팅 심사. 본문·권한은 가입 심사와 같음 |
| GET·POST | `/api/member/v1/admin/match-applications`, `/members/{userUuid}/match-application/…` | 맞선 심사. 모양은 소개팅과 같고 **관리자 이상**(매니저 403). 담당자는 관리자 중에서 뽑음 |
| GET | `/api/member/v1/admin/todos` | 지금 처리할 일의 개수 (매니저 이상). 처리할 수 없는 일은 항목이 없음 `{receivedReports, reviewedReports, waitingApprovals, permanentReviews, unansweredInquiries, unansweredGuestInquiries, applications}`. `applications`는 `[{stage, waiting, overdue, targetHours, processedToday}]`(`SIGNUP`, `DATING`, 관리자 이상은 `MATCH`) |
| GET | `/api/member/v1/admin/reports?status=&reasonCode=&reportedUserUuid=&nickname=&name=&source=&page=&size=` | 신고 목록 (매니저 이상). 조건은 모두 선택. `nickname`(일부)·`name`(전체)은 신고당한 회원. `source`는 `FRIEND`·`DATE`·`MATCH` |
| GET | `/api/member/v1/admin/reports/{reportId}` | 신고 상세. 내용, 증거 파일, 1차 검토, 2차 확인, 받은 제재, 증거를 지운 일시(`evidencePurgedAt`) (매니저 이상) |
| GET | `/api/member/v1/admin/reports/{reportId}/files/{fileId}` | 신고 증거 파일 (매니저 이상). 응답 본문이 파일 |
| GET | `/api/member/v1/admin/reports/{reportId}/messages` | 신고된 대화 (매니저 이상) `[{messageId, fromReported, content, imageUrl, sentAt}]` |
| GET | `/api/member/v1/admin/reports/{reportId}/messages/{messageId}/image` | 신고된 대화의 사진 (매니저 이상). 응답 본문이 JPEG 파일 |
| POST | `/api/member/v1/admin/reports/{reportId}/handle` | 신고 1차 검토 (매니저 이상). `{accepted, memo, violationCode, points, sameIncidentReportId, source}`. `source`(선택)는 신고 출처를 바로잡을 때 |
| POST | `/api/member/v1/admin/reports/{reportId}/confirm` | 신고 2차 확인 (관리자 이상, 1차 검토한 사람은 안 됨). `{approved, memo, serious}`. `serious: true`면 바로 기간 없이 정지하고 최고관리자가 영구 정지를 결정 |
| GET | `/api/member/v1/admin/sanctions?userUuid=&nickname=&name=&type=&page=&size=` | 제재 목록 (매니저 이상). 조건은 모두 선택. `nickname`(일부)·`name`(전체)은 제재받은 회원 |
| POST | `/api/member/v1/admin/sanctions/{sanctionId}/cancel` | 제재 취소 (관리자 이상, 영구 정지는 최고관리자만). `{reason}` |
| POST | `/api/member/v1/admin/sanctions/{sanctionId}/permanent` | 영구 정지 결정 (최고관리자만). `{permanent, reason}` |
| GET | `/api/member/v1/admin/inquiries?status=&category=&from=&to=&page=&size=` | 고객센터 문의 목록 (매니저 이상). 조건은 모두 선택. 한 줄은 `{inquiry, member, overdue}` |
| GET | `/api/member/v1/admin/inquiries/{inquiryId}` | 문의 상세 (매니저 이상) `{inquiry, member, overdue, answeredBy}` |
| GET | `/api/member/v1/admin/inquiries/{inquiryId}/files/{fileId}` | 문의 첨부 파일 (매니저 이상). 응답 본문이 파일 |
| POST | `/api/member/v1/admin/inquiries/{inquiryId}/answer` | 문의 답변 (매니저 이상). `{answer}`(2000자). 응답은 상세와 같음 |
| GET | `/api/member/v1/admin/guest-inquiries?status=&category=&from=&to=&page=&size=` | 비회원 문의 목록 (매니저 이상). 조건은 모두 선택. 한 줄은 `{inquiryId, inquiryNo, category, title, name, status, inquiredAt, answeredAt, overdue}` |
| GET | `/api/member/v1/admin/guest-inquiries/{inquiryId}` | 비회원 문의 상세 (매니저 이상). 목록의 한 줄에 `email, content, answer, answeredBy` 추가 |
| POST | `/api/member/v1/admin/guest-inquiries/{inquiryId}/answer` | 비회원 문의 답변 (매니저 이상). `{answer}`(2000자). 응답은 상세와 같음 |
| GET | `/api/member/v1/admin/survey-questions?category=&visible=&type=&page=&size=` | 맞선 설문 문항 목록 (숨긴 것 포함, 최고관리자). 조건은 모두 선택, 회원에게 묻는 순서 |
| GET | `/api/member/v1/admin/survey-questions/{questionId}` | 설문 문항 상세 (매니저 이상) |
| POST | `/api/member/v1/admin/survey-questions` | 설문 문항 등록 (관리자 이상). **숨긴 상태로 맨 뒤에** 등록 |
| PUT | `/api/member/v1/admin/survey-questions/{questionId}` | 설문 문항 수정 (관리자 이상). 순서, 공개 여부, 매칭 설정만 빼고 통째로 바뀜 |
| PUT | `/api/member/v1/admin/survey-questions/{questionId}/order` | 설문 문항 순서 변경 (관리자 이상). `{sortOrder}` |
| PUT | `/api/member/v1/admin/survey-questions/{questionId}/matching` | 설문 문항 매칭 설정 변경 (관리자 이상). `{importance, compare}` |
| PUT | `/api/member/v1/admin/survey-questions/{questionId}/visibility` | 설문 문항 숨김·공개 (관리자 이상). `{visible}` |
| GET | `/api/auth/v1/admin/account-limit` | 관리자 인원 제한과 지금 인원 (최고관리자만) `{maxSystem, maxAdmin, maxManager, maxAnalyst, currentSystem, currentAdmin, currentManager, currentAnalyst}` |
| PUT | `/api/auth/v1/admin/account-limit` | 관리자 인원 제한 변경 (최고관리자만) `{maxSystem, maxAdmin, maxManager, maxAnalyst}`. 응답은 조회와 같음 |
| GET | `/api/system/v1/admin/codes?groupCode=` | DB 공통 코드 조회 (숨긴 것 포함, 매니저 이상). `groupCode`를 비우면 모든 그룹 |
| POST | `/api/system/v1/admin/codes` | 공통 코드 추가 (최고관리자). `{codeId, groupCode, parentCodeId, name, nameEn, nameJa, nameZh, sortOrder}` |
| PUT | `/api/system/v1/admin/codes/{codeId}` | 공통 코드 이름·순서 수정 (최고관리자). `{name, nameEn, nameJa, nameZh, sortOrder}` |
| PUT | `/api/system/v1/admin/codes/{codeId}/visibility` | 공통 코드 숨김·다시 표시 (최고관리자). `{visible}` |
| GET | `/api/system/v1/admin/displays?site=&shape=&status=&contentType=&page=&size=` | 팝업·배너 목록 (매니저 이상). 조건은 모두 선택. `contentType`은 `TEXT`(글)·`IMAGE`(이미지) |
| GET | `/api/system/v1/admin/displays/{displayId}` | 팝업·배너 상세 (매니저 이상) |
| POST | `/api/system/v1/admin/displays` | 팝업·배너 등록 (관리자 이상). **꺼진 상태로** 등록 |
| PUT | `/api/system/v1/admin/displays/{displayId}` | 팝업·배너 수정 (관리자 이상). 켜짐 여부만 빼고 통째로 바뀜 |
| PUT | `/api/system/v1/admin/displays/{displayId}/visibility` | 팝업·배너 끄기·다시 켜기 (관리자 이상). `{visible}` |
| PUT | `/api/system/v1/admin/displays/{displayId}/images/{lang}` | 이미지 올리기·바꾸기 (관리자 이상). multipart 항목 `file`, `lang`은 ko·en·ja·zh, JPG·PNG 2MB 까지 |
| DELETE | `/api/system/v1/admin/displays/{displayId}/images/{lang}` | 이미지 지우기 (en·ja·zh). 지우면 한국어 이미지 |
| GET | `/api/system/v1/admin/notices?site=&status=&page=&size=` | 공지사항 목록 (숨긴 것 포함, 매니저 이상). 조건은 모두 선택 |
| GET | `/api/system/v1/admin/notices/{noticeId}` | 공지사항 상세 (매니저 이상) |
| POST | `/api/system/v1/admin/notices` | 공지사항 등록 (관리자 이상). **숨긴 상태로** 등록 |
| PUT | `/api/system/v1/admin/notices/{noticeId}` | 공지사항 수정 (관리자 이상). 공개 여부만 빼고 통째로 바뀜 |
| PUT | `/api/system/v1/admin/notices/{noticeId}/visibility` | 공지사항 숨김·공개 (관리자 이상). `{visible}` |
| DELETE | `/api/system/v1/admin/notices/{noticeId}` | 공지사항 삭제 (관리자 이상). 공개 중이어도 바로 지워지고 되돌릴 수 없음 |
| GET | `/api/system/v1/admin/faqs?site=&category=&visible=&page=&size=` | FAQ 목록 (숨긴 것 포함, 매니저 이상). 조건은 모두 선택, 화면에 보이는 순서 |
| GET | `/api/system/v1/admin/faqs/{faqId}` | FAQ 상세 (매니저 이상) |
| POST | `/api/system/v1/admin/faqs` | FAQ 등록 (관리자 이상). **숨긴 상태로** 등록 |
| PUT | `/api/system/v1/admin/faqs/{faqId}` | FAQ 수정 (관리자 이상). 공개 여부만 빼고 통째로 바뀜 |
| PUT | `/api/system/v1/admin/faqs/{faqId}/visibility` | FAQ 숨김·공개 (관리자 이상). `{visible}` |
| DELETE | `/api/system/v1/admin/faqs/{faqId}` | FAQ 삭제 (관리자 이상). 공개 중이어도 바로 지워지고 되돌릴 수 없음 |
| GET | `/api/auth/v1/admin/activity-logs` | 관리자 활동 기록 (최고관리자만). 조건(모두 선택) `loginId, action, target, nickname, name, from, to, page(0부터), size(기본 20, 최대 100)`. `nickname`(일부)·`name`(전체)은 대상 회원 |
| GET | `/api/auth/v1/admin/activity-logs/export` | 활동 기록 CSV 파일 (최고관리자만). 조건은 조회와 같고 `page`·`size`는 없음 |
| GET | `/api/member/v1/admin/statistics/friend` | 친구찾기 통계 `{activeMembers, genders, ageGroups, inactiveEnded}`. 5 미만은 `null`("5명 미만") |
| GET | `/api/member/v1/admin/statistics/reviews?days=30` | 심사 통계 `[{stage, approved, rejected, approvalRate, averageHours, rejectCategories, waiting, overdue}]`. 5 미만은 `null` |
| GET | `/api/member/v1/admin/statistics/member-types` | 회원 종류별 현황 `[{type: GENERAL·DATE·MATCH, total, normal, dormantSoon, dormant, suspended, todayStarted, todayStopped, todayWithdrawn}]`. 분석가에게는 5 미만이 `null` |
| GET | `/api/member/v1/admin/statistics/approvals` | 승인 대기 현황 `[{stage, waiting, overdue, todayApplied, todayApproved, todayRejected}]`. 분석가에게는 5 미만이 `null` |
| - | `/admin/statistics/matching*` 공통 | `service=DATE\|MATCH`를 붙이면 그 서비스만 셉니다 |
| GET | `/api/member/v1/admin/statistics/members` | 회원 현황 (분석가 포함 모든 관리자) `{todaySignups, yesterdaySignups, totalMembers, suspendedMembers, recentLoginMembers, genders, ageGroups, serviceModes}`. **분석가에게는 5명보다 적은 수가 `null`**(화면에는 "5명 미만") |
| GET | `/api/member/v1/admin/statistics/signups?days=30` | 일별 가입 추이 (분석가 포함 모든 관리자). `days`는 `7, 30, 90` 중 하나(기본 30). `[{date, count}]`, 오래된 날부터. 분석가에게는 5명 미만이 `null` |
| GET | `/api/member/v1/admin/statistics/matching?days=30` | 매칭 현황 (분석가 포함 모든 관리자). `{recommendations, manualRecommendations, friendRequests, scores}` |
| GET | `/api/member/v1/admin/statistics/matching/daily?days=30` | 일별 매칭 추이 (분석가 포함 모든 관리자). `[{date, recommendations, requests, friends}]`, 오래된 날부터 |
| GET | `/api/member/v1/admin/statistics/matching/weights?days=30` | 점수 비율별 매칭 결과 (분석가 포함 모든 관리자). `[{weight, recommendations, viewed, requests, friends, viewRate, requestRate, friendRate}]`, 최근 비율부터 |
| GET | `/api/member/v1/admin/statistics/surveys?category=&visible=&page=&size=` | 설문 문항별 통계 (분석가 포함 모든 관리자). 조건은 모두 선택, 회원에게 묻는 순서 |
| GET | `/api/member/v1/admin/statistics/surveys/{questionId}/texts?page=&size=` | 주관식 답 `{text}` 목록 (**관리자 이상**, 이름 없음). 답변한 회원이 5명보다 적으면 빈 목록 |
| GET | `/api/auth/v1/admin/signup-limit` | 가입 인원 제한과 지금 인원 (최고관리자) `{maxMale, maxFemale, maxDaily, currentMale, currentFemale, todayCount}` |
| PUT | `/api/auth/v1/admin/signup-limit` | 가입 인원 제한 변경 (최고관리자) `{maxMale, maxFemale, maxDaily}`. 응답은 조회와 같음 |
| GET | `/api/member/v1/admin/matching-weights` | 소개 점수 비율 (매니저 이상) `{weightId, hobby, age, region, lifestyle, startedAt}` |
| PUT | `/api/member/v1/admin/matching-weights` | 소개 점수 비율 변경 (관리자 이상) `{hobby, age, region, lifestyle}`. 응답은 조회와 같음 |

- 심사 상세의 `previousPhotos`: 지난 반려 때의 사진 파일 이름. `GET /api/member/v1/admin/members/{userUuid}/previous-images/{fileName}` 로 봅니다. 승인되면 지워집니다.
- 심사 상세의 `pastAccounts`: 같은 본인인증으로 만들었던 다른 계정의 `{joinedAt, withdrawnAt, applications}`. 없으면 빈 목록. 이 기능 전에 재가입한 계정은 나오지 않습니다.

- 회원 목록·상세의 기본 정보에 `introductionState`(`RECEIVING` 받는 중, `INACTIVE` 7일 이상 미접속, `INCOMPLETE` 필수 항목 부족, 대상이 아니면 null)와 `acceptRate`(받은 요청 수락률 %, 없으면 null)가 있습니다.
- 목록·상세에 `lastAccessAt`(마지막 접속)과 `dormantAt`(휴면이면 일시)가 있습니다. 조건 `inactiveDays=5|7|23|30`(그 날수 이상 미접속), `dormant=true|false`. "휴면 예정"은 `inactiveDays=23&dormant=false`.

- 반려 요청(가입·소개팅)에 사유 분류 `category`(선택)를 보내면 신청 기록에 남고 `rejectCategory`로 돌려줍니다: `FACE_NOT_VISIBLE`, `NICKNAME`, `INTRODUCTION_SHORT`, `PHOTO_REQUIREMENT`, `INFO_MISMATCH`, `FALSE_INFO`, `CONTACT_AD`, `INAPPROPRIATE_PHOTO`, `STOLEN_PHOTO`, `BANNED_HISTORY`, `FORGED_DOCUMENT`, `MARRIED`, `OTHER`.

- 문항에는 설명 글 `content`·`contentEn`·`contentJa`·`contentZh`(각 200자, 선택)를 넣을 수 있습니다. 앱의 오늘의 설문에는 요청 언어의 `content`(없으면 null)가 나옵니다.

- 회원 통계는 일반 회원만 셉니다. 가입자 수는 가입하고 탈퇴한 사람도 세고, 나머지 숫자는 탈퇴한 회원을 뺍니다. 하루는 한국 시간 0시부터입니다.
- 매칭 통계는 탈퇴한 회원의 기록도 셉니다. `days`는 오늘을 포함해 `7, 30, 90` 중 하나(기본 30)입니다.
  - `recommendations`: `{total, viewed, requested, viewRate, requestRate}`. 기간 안에 자동으로 소개한 것 중 프로필을 본 수와 친구 요청을 보낸 수입니다. `scores`와 점수 비율별 결과도 자동 소개만 셉니다.
  - `manualRecommendations`: 관리자가 이어 준 소개이고 모양은 `recommendations`와 같습니다. 두 회원에게 소개하면 2로 셉니다. 일별 추이의 `recommendations`는 자동과 수동을 더한 수입니다.
  - `friendRequests`: `{total, accepted, rejected, pending, expired, cancelled, separated, acceptanceRate}`. 기간 안에 보낸 요청의 지금 결과이고, 6가지를 더하면 `total`입니다. 친구를 삭제한 뒤 같은 회원이 다시 요청하면 예전 요청은 세지 않고 다시 요청한 결과만 셉니다. 수락률은 `pending`을 빼고 계산합니다.
  - `scores`: 점수 구간 10개 `[{from, to, recommendations, requests, friends}]`. 구간은 0~9, 10~19, … 90~100입니다.
  - 비율은 퍼센트(소수 첫째 자리)이고, 계산할 기록이 없으면 `null`입니다. 0%로 표시하지 마세요.
  - `friendRequests.total`과 `recommendations.requested`는 다를 수 있습니다. 앞은 요청을 보낸 날, 뒤는 소개한 날이 기준입니다.
  - 점수 비율별 결과의 `weight`는 소개 점수 비율 조회와 같은 모양입니다. 기간 안에 쓰지 않은 비율은 나오지 않습니다. 소개한 수가 적으면 우연히 차이가 날 수 있으니 수도 함께 보여 주세요.
- 수동 매칭은 두 회원을 서로의 오늘 소개에 넣고 알림을 보냅니다. 친구 요청과 수락은 회원이 직접 합니다.
  - 후보는 자동 소개와 같은 조건(같은 서비스, 이성, 만 19세 이상, 정지·승인 대기·차단·신고·친구 요청 없음)에 맞고 **두 회원이 원하는 나이에도 서로 맞는** 회원입니다. 최근에 로그인한 500명 안에서 고릅니다.
  - `introduced`가 `true`인 후보는 한쪽에게 이미 소개된 사이라, 소개받지 못한 쪽에만 새로 소개됩니다. 서로 소개된 사이는 후보에 없습니다.
  - 고른 회원 자체를 소개할 수 없으면(정지, 승인 대기, 만 19세 미만, 성별 기타) 409 `MEMBER-409-16`, 후보가 아닌 회원과 이으면 409 `MEMBER-409-17`입니다.
  - 기록의 `introduced`는 이번에 소개받았는지, `viewed`는 이번 소개로 프로필을 봤는지, `requested`는 친구 요청을 보냈는지, `friends`는 친구가 된 적이 있는지입니다. `reason`과 `nickname`은 탈퇴 후 개인정보를 지우면 `null`입니다.
- 소개 점수 비율은 회원을 소개할 때 관심사(`hobby`), 나이(`age`), 사는 곳(`region`), 생활 습관(`lifestyle`)을 얼마나 볼지 정합니다. **네 값을 모두 보내고 더해서 100**이어야 합니다. 아니면 400 `MEMBER-400-12`입니다. 처음 값은 40, 25, 20, 15입니다.
  - 다음 소개부터 적용되고 이미 나온 소개의 점수는 바뀌지 않습니다. 0으로 정한 항목은 점수에 넣지 않습니다. 맞선 설문은 이 점수를 올리거나 내리는 방식이라 비율에 들어 있지 않습니다.
- `genders`·`ageGroups`·`serviceModes`는 `[{code, count}]`이고 회원이 없는 항목도 0으로 들어 있습니다. 연령대 코드는 `UNDER_20, 20S, 30S, 40S, 50S, OVER_60`(만 나이)입니다. 값을 정하지 않은 회원이 있을 때만 끝에 `UNKNOWN`이 붙습니다. `serviceModes`는 `NONE`(가입 승인 전), `DATE`(소개팅), `MATCH_PENDING`, `MATCH`(맞선)이고 소개팅/맞선을 켜지 않은 회원은 세지 않아 합계가 `totalMembers`보다 작을 수 있습니다.
- `recentLoginMembers`는 최근 7일 안에 **직접 로그인한** 회원 수입니다. 자동 로그인(토큰 재발급)은 세지 않으므로 실제 이용자보다 적을 수 있습니다. 화면에는 "활성 회원"이 아니라 "최근 로그인 회원"으로 적으세요.
- 할 일 개수(`/admin/todos`)는 관리자 홈에 씁니다. `reviewedReports`는 관리자 이상, `permanentReviews`는 최고관리자에게만 있습니다. 분석가는 403이므로 부르지 마세요. 부를 때마다 활동 기록이 남으니 몇 초마다 다시 부르지 마세요.
  - `receivedReports`는 1차 검토, `reviewedReports`는 2차 확인(관리자 이상)을 기다리는 신고입니다. 목록은 `/admin/reports?status=RECEIVED`, `REVIEWED`입니다.
  - `waitingApprovals`는 가입 승인 대기 회원이고 반려한 회원은 뺍니다. 목록은 `/admin/members?approval=WAITING`입니다.
  - `permanentReviews`는 최고관리자의 영구 정지 결정을 기다리는 제재입니다. 취소한 제재는 세지 않으므로 `/admin/sanctions?type=PERMANENT_REVIEW` 목록보다 적을 수 있습니다.
  - `unansweredInquiries`는 답변하지 않은 고객센터 문의입니다. 목록은 `/admin/inquiries?status=RECEIVED`입니다. `unansweredGuestInquiries`는 비회원 문의이고 목록은 `/admin/guest-inquiries?status=RECEIVED`입니다.
- 신고 증거 보관: 처리가 끝나고 서버 설정 `nova.auth.report-evidence.purge-after`(예: `2y` = 2년, 비우면 지우지 않음)가 지나면 매일 새벽에 신고 내용, 증거 파일, 복사한 대화를 **되돌릴 수 없게 지웁니다**.
  - 지운 신고는 상세의 `evidencePurgedAt`에 일시가 있고 `description`은 `null`, `files`는 빈 배열, `chatMessageCount`는 0입니다. "보관 기간이 지나 삭제됨"으로 안내해 주세요. 처리 결과와 판단 근거, 회원 정보는 남습니다.
  - 처리하지 않은 신고는 지우지 않습니다. 확정한 신고는 신고당한 회원에게 유효한 제재(2년 안에 받은 제재, 영구 정지, 영구 정지 검토)가 하나라도 있으면 남깁니다.
- 문의 목록은 답변하지 않은 것이 오래 기다린 순서로 먼저 나오고, 그 뒤에 답변한 것이 최근 순서로 나옵니다. `from`·`to`는 문의한 날짜이고 그날을 포함합니다.
  - 24시간이 지나도록 답변하지 않으면 `overdue`가 `true`입니다. `inquiry`는 회원 화면의 목록 한 줄(목록)이나 상세(상세)와 같은 모양입니다.
  - 답변은 **한 번만 할 수 있고 고칠 수 없으므로** 보내기 전에 확인 창을 띄워 주세요. 다른 관리자가 먼저 답했으면 409 `MEMBER-409-11`입니다.
- 비회원 문의는 광고 사이트에서 온 문의이고 회원 문의와 따로 관리합니다. 정렬, `overdue`, 답변 규칙은 회원 문의와 같습니다. 이메일은 상세에만 있습니다.
- 맞선 설문 문항의 값은 `{category, question, questionEn, questionJa, questionZh, type, choices}`입니다. `type`은 `CHOICE`(객관식, 비우면 객관식)이면 `choices` `[{text, textEn, textJa, textZh}]` 2~4개, `TEXT`(주관식)이면 `choices`를 비웁니다. 주관식 답은 소개 점수에 쓰지 않습니다. 응답에는 `questionId`, `categoryName`, `sortOrder`, `importance`, `compare`, `visible`, `answered`가 더 있습니다.
  - 질문은 200자, 보기는 50자까지입니다. 한국어와 영어는 필수이고, 일본어와 중국어를 비우면 한국어로 보입니다. 같은 보기가 있으면 400 `MEMBER-400-11`, 없는 번호면 404 `MEMBER-404-12`입니다.
  - `category`: `MARRIAGE`(결혼관), `DATING`(연애), `MONEY`(돈), `FAMILY`(가족과 자녀), `CONFLICT`(갈등과 대화), `LIFESTYLE`(생활 습관), `LEISURE`(여가와 취미), `WORK`(일과 목표), `PERSONALITY`(성격과 마음), `LIFE`(살고 싶은 삶)
  - `sortOrder`(0~999999)는 작은 수를 먼저 묻습니다. 새 문항은 마지막 수보다 10 큰 수로 들어가므로, 10과 20 사이로 옮기려면 15를 보내면 됩니다. 같은 수면 먼저 등록한 것부터입니다.
  - `importance`(1~3)는 소개 점수에 반영하는 중요도이고 클수록 크게 반영합니다. `compare`는 비교 방법입니다. `SAME`은 같은 보기를 골라야 맞고, `CLOSE`는 가까운 보기일수록 맞습니다. `CLOSE`는 "매우 아낀다, 아끼는 편, 쓰는 편"처럼 **보기에 순서가 있는 문항에만** 쓰세요. 새 문항은 중요도 2, `SAME`입니다.
  - 매칭 설정을 바꾸면 다음 소개부터 반영되고, 이미 나온 소개의 점수는 바뀌지 않습니다. 숨긴 문항도 두 회원의 답이 있으면 점수에 들어갑니다.
  - `answered`가 `true`이면(답변한 회원이 있으면) 수정할 수 없고 409 `MEMBER-409-15`입니다. 순서, 매칭 설정, 공개 여부는 바꿀 수 있습니다. 내용을 바꾸려면 숨기고 새로 등록하세요.
  - 삭제는 없습니다. 쓰지 않을 문항은 숨기세요.
- 설문 문항별 통계의 한 줄은 `{questionId, category, categoryName, question, visible, answers, hidden, type, choices: [{choiceNo, text, count, rate}]}`이고 글자는 한국어입니다. `answers`는 답변한 회원 수, `rate`는 비율(%)입니다. 탈퇴했지만 아직 지우지 않은 회원의 답도 셉니다.
  - 답변한 회원이 5명보다 적으면 누가 골랐는지 짐작할 수 있어 `hidden`이 `true`이고 `count`와 `rate`가 `null`입니다. "답변이 5개가 되면 볼 수 있어요"처럼 보여 주세요.
- 관리자 권한은 4단계입니다. 모자라면 403이고, 분석가는 통계 조회(`/v1/admin/statistics/**`)와 본인 비밀번호 변경만 됩니다(나머지 `/v1/admin/**`는 403).

  | 권한 | 코드 | 할 수 있는 일 |
  |---|---|---|
  | 최고관리자 | `ROLE_SYSTEM` | 전부. 관리자 계정·관리자 인원 제한·활동 기록은 최고관리자만 |
  | 관리자 | `ROLE_ADMIN` | 회원 정지·해제, 신고 2차 확인, 제재 취소, 소개 점수 비율 변경, 팝업·배너 등록·수정·끄기, 공지사항 등록·수정·숨김·삭제, 매니저가 하는 일 |
  | 매니저 | `ROLE_MANAGER` | 회원 조회, 가입 승인·반려, 회원의 로그인 기기 조회·강제 로그아웃, 수동 매칭, 소개 점수 비율 조회, 팝업·배너 조회, 공지사항 조회, 신고 조회·1차 검토, 제재 조회, 고객센터 문의 조회·답변 |
  | 분석가 | `ROLE_ANALYST` | 통계 조회 |

- 관리자 계정의 로그인 기기 조회·강제 로그아웃은 최고관리자만 할 수 있습니다(403).
- 가입 승인: 회원 목록 한 줄의 `approval`은 `WAITING`(승인 대기), `REJECTED`(반려), `APPROVED`(승인됨, 승인 없이 가입한 회원 포함)입니다. 대기 목록은 `approval=WAITING`으로 조회합니다.
  - 승인 방식이 되기 전에 가입한 회원은 승인된 것으로 봅니다. 대기·반려 중인 회원도 가입 정원에 들어갑니다.
  - 대기 중이 아닌 회원을 승인·반려하면 409 `MEMBER-409-08`, 대기 중인 회원을 정지하면 409 `MEMBER-409-09`입니다. 반려한 회원도 승인할 수 있습니다.
- 가입 인원 제한은 **통째로 바뀝니다.** 보내지 않거나 `null`인 항목은 제한이 없어지고, `0`이면 가입을 받지 않습니다.
- 정원은 탈퇴한 회원만 빼고 세고(정지 포함), 하루 가입자 수는 그날 가입하고 탈퇴한 사람도 셉니다. 계정만 만들고 프로필을 저장하지 않은 회원도 들어갑니다. 회원 목록과 회원 통계에는 프로필을 저장한 회원만 나오므로 두 수가 다를 수 있습니다. 지금 인원보다 작게 줄여도 기존 회원은 그대로입니다.
- 일반 로그인(`/v1/login`)은 일반 회원만, 관리자 로그인은 관리자 권한(SYSTEM·ADMIN·MANAGER·ANALYST) 계정만 받습니다. 다른 쪽 계정이면 비밀번호가 맞아도 `AUTH-400-03`입니다(계정 종류를 알려 주지 않음).
- 관리자 아이디(`loginId`)는 이메일이 아닙니다. 영문으로 시작하는 영문·숫자 4~20자이고 대소문자를 구분하지 않습니다. 형식이 틀리면 400입니다. 5번 틀리면 그 아이디가 잠깁니다(423).
- 관리자 계정은 최고관리자만 추가할 수 있습니다. 다른 권한이 부르면 403입니다. `role`은 위 네 권한 중 하나입니다. `loginId`를 보내지 않으면 서버가 만들고, 이미 쓰는 아이디면 409 `AUTH-409-07`입니다.
- `initialPassword`(초기 비밀번호)는 **추가·초기화 응답에서 한 번만** 볼 수 있습니다. 화면에 바로 보여 주고 저장하지 마세요.
- 초기 비밀번호로 관리자 로그인을 하면 토큰 없이 403 `AUTH-403-05`입니다. 새 비밀번호 입력 화면을 띄우고 `POST /api/auth/v1/login/admin/password`를 부르면 비밀번호가 바뀌면서 로그인됩니다. 지금 비밀번호가 틀리면 `AUTH-400-03`, 새 비밀번호가 지금과 같으면 `AUTH-400-07`입니다.
- 비밀번호를 초기화하면 그 관리자는 모든 기기에서 로그아웃되고 로그인 잠금이 풀립니다. 다른 권한이 부르거나 본인 아이디면 403, 없는 아이디면 404 `AUTH-404-01`입니다. 본인 비밀번호는 `PUT /api/auth/v1/members/me/password`로 바꿉니다.
- 관리자 목록은 탈퇴한 관리자를 빼고 먼저 만든 순서로 한 번에 줍니다. `status`는 `NORMAL`(사용 중), `SUSPENDED`(사용 중지)입니다.
- 사용 중지하면 그 관리자는 모든 기기에서 바로 로그아웃되고, 다시 로그인하면 비밀번호가 맞아도 `AUTH-400-03`입니다. 다시 사용으로 풀면 쓰던 비밀번호로 로그인합니다. 본인 아이디면 403, 없는 아이디면 404 `AUTH-404-01`입니다.
- 권한을 바꾸면 그 관리자는 모든 기기에서 바로 로그아웃되고, 다시 로그인하면 새 권한이 됩니다(비밀번호는 그대로). 같은 권한이면 아무것도 바뀌지 않습니다. 자리가 없으면 409 `AUTH-409-08`이고, 사용 중지한 관리자는 다시 사용할 때 자리를 확인합니다.
- 삭제하면 바로 로그아웃되고 목록에서 사라집니다. **되돌릴 수 없고** 같은 아이디로 다시 만들 수도 없습니다(409 `AUTH-409-07`). 권한 변경·삭제 모두 본인 아이디면 403, 없는 아이디면 404 `AUTH-404-01`입니다.
- 회원 메모는 관리자끼리만 보는 응대 기록입니다. 회원에게는 보이지 않습니다.
  - 고칠 수 없으므로 잘못 쓰면 지우고 새로 씁니다. 삭제 버튼은 `deletable`이 `true`일 때만 보여 주세요. 지울 수 없는데 부르면 403입니다.
  - 회원마다 100개까지이고 넘으면 409 `MEMBER-409-12`입니다. 오래된 메모를 자동으로 지우지 않습니다.
  - 개인정보를 지운 탈퇴 회원은 메모도 함께 지워지고, 새로 쓰면 409 `MEMBER-409-13`입니다. 없는 메모는 404 `MEMBER-404-10`입니다.
- 회원 구분 `memberType`: `GENERAL`(일반회원, 소개팅/맞선을 켜지 않은 회원), `DATE`(소개팅 회원), `MATCH`(맞선 회원). 서로 겹치지 않습니다. 가입 승인을 기다리는 회원은 어느 구분에도 나오지 않으니 `approval=WAITING`으로 찾습니다. 탈퇴한 회원은 나오므로 필요하면 `status`와 함께 씁니다.
- **맞선 회원 목록은 관리자 이상만 봅니다.** 매니저가 `memberType=MATCH`나 `serviceMode=MATCH`를 보내면 403이고, 조건 없이 조회하면 맞선 회원은 빠집니다. 회원 찾기(`/search`)와 회원 상세는 신고·문의 처리에 필요해 매니저도 그대로 씁니다.
- 개인정보를 지운 탈퇴 회원(`purgedAt`이 있는 회원)은 회원 목록과 `totalElements`에서 매니저에게는 빠지고 관리자 이상에게만 나옵니다. 회원 상세와 신고 화면은 매니저도 그대로 볼 수 있습니다.
- 회원 목록은 정렬을 정하지 않으면 최근 가입 순이고 한 줄은 `{userUuid, nickname, name, status, serviceMode, gender, birthDate, joinedAt, lastLoginAt, reportCount}`입니다. `joinedFrom`·`joinedTo`는 `2026-12-24` 모양이고 그날을 포함합니다. 닉네임은 일부만 보내도 됩니다. `serviceMode`는 소개팅/맞선을 켠 회원만 `DATE`·`MATCH`이고, 켜지 않은 회원은 `null`입니다. 검색 조건도 같은 기준입니다.
  - `minAge`·`maxAge`는 만 나이(0~120)이고 그 나이를 포함합니다. `city`는 사는 시/도이고 **가입할 때 보내는 `city`와 똑같은 값**이어야 찾습니다(긴 이름 `서울특별시`·`서울시`는 `서울`로 바꿔 찾음).
  - `reported`가 `true`면 신고받은 적 있는 회원, `false`면 없는 회원입니다. 기각된 신고도 셉니다.
  - `lastLoginFrom`·`lastLoginTo`는 **로그인한** 날짜이고 그날을 포함합니다. 자동 로그인(토큰 재발급)도 하루 한 번 기록하고, 로그인한 적 없는 회원은 이 조건을 쓰면 빠집니다.
  - `sort`는 `JOINED`(최근 가입 순, 기본), `LAST_LOGIN`(최근 로그인 순), `REPORT_COUNT`(신고 많은 순)입니다. 다른 값은 400입니다.
- 이메일·휴대폰은 주소에 넣지 말고 `/members/search`의 본문으로 보내세요(주소는 접속 로그에 남음). 전체가 정확히 같아야 하고, 없으면 빈 배열입니다. 실명으로는 찾을 수 없습니다.
- 회원의 실명·이메일·휴대폰은 `홍*동`처럼 가린 값입니다. 상세의 `info`는 내 정보(`/members/me`)와 모양이 같습니다. 탈퇴 후 같은 정보로 다시 가입한 예전 계정은 이메일·휴대폰이 `null`입니다.
- 회원을 정지하면 모든 기기에서 바로 로그아웃되고, 로그인하면 비밀번호가 맞을 때만 403 `AUTH-403-04`입니다. 해제하면 쓰던 비밀번호로 로그인합니다. 매니저는 조회만 할 수 있습니다(정지·해제는 403). 없거나 탈퇴한 회원은 404 `AUTH-404-01`입니다.
- 신고 사유(`reasonCode`)는 `SPAM`(스팸·광고), `ABUSE`(욕설·비속어), `THREAT`(위협), `SEXUAL_HARASSMENT`(성희롱), `FAKE_PROFILE`(가짜 프로필), `MONEY_SCAM`(금전 요구·사기), `SOLICITATION`(영업·종교 권유), `OTHER`(기타)입니다. `OTHER`는 `description`이 필수입니다(없으면 400 `MEMBER-400-03`).
  - 증거 파일(`files`)은 **1~5개 필수**이고 개당 10MB까지입니다. 이미지(jpg·png·gif·webp·heic), 음성(mp3·m4a·wav·ogg·aac·amr), 영상(mp4·mov·3gp·webm), pdf, txt만 받습니다. 개수가 틀리면 400 `MEMBER-400-06`, 받을 수 없는 파일이면 400 `MEMBER-400-07`, 너무 크면 `COMMON-413-00`입니다. `Content-Type`은 직접 정하지 말고 `FormData`로 보냅니다.
  - 관리자 상세의 `files`는 `[{fileId, fileName, image, size, url}]`입니다. `image`가 `true`면 이미지로 보여 주고, 모든 파일에 내려받기 버튼을 둡니다. 둘 다 `url`을 토큰과 함께 `fetch`로 받아 `URL.createObjectURL(blob)`으로 쓰고, 내려받는 이름은 `fileName`입니다. heic는 브라우저가 보여 주지 못해 `image`가 `false`입니다. 없는 파일은 404 `MEMBER-404-04`입니다.
  - 신고하면 두 사람의 **최근 대화 50개까지** 증거로 함께 저장되어 관리자가 볼 수 있습니다. 신고 화면에 이 내용을 안내해 주세요. 증거 파일은 여전히 필요합니다.
  - 관리자 화면: 상세의 `chatMessageCount`가 0보다 크면 대화 보기를 보여 줍니다. `content`는 원래 글자이므로 글자로만 보여 주세요. 볼 때마다 활동 기록이 남습니다.
  - 같은 회원은 앞 신고가 처리된 뒤에 다시 신고할 수 있습니다(처리 전이면 409 `MEMBER-409-02`). 본인은 400 `MEMBER-400-04`, 없거나 탈퇴한 회원은 404 `AUTH-404-01`입니다. 신고한 사실은 상대에게 알리지 않습니다.
  - 관리자 목록의 한 줄은 `{reportId, status, reasonCode, reported, reporter, reportedAt, handledAt}`이고 최근 접수 순입니다. `reported`·`reporter`는 `{userUuid, nickname, status, reportCount}`입니다. `status`: `RECEIVED`(접수), `REVIEWED`(확정 대기), `ACCEPTED`(확정), `REJECTED`(기각)
  - **1차 검토**(`handle`): `accepted`가 `false`면 기각으로 끝나고, `true`면 `REVIEWED`가 되어 2차 확인을 기다립니다. `memo`(판단 근거, 1000자)는 항상 필수, `violationCode`(위반 항목)는 `true`일 때 필수입니다(없으면 400 `MEMBER-400-08`). `OTHER`는 `points`(1~3)도 필요합니다(`MEMBER-400-09`).
  - 같은 사건을 여러 명이 신고했으면 먼저 하나를 확정하고, 나머지는 `sameIncidentReportId`에 그 번호를 넣습니다. 확정해도 점수를 더하지 않습니다. 같은 회원의 확정된 신고가 아니면 400 `MEMBER-400-19`입니다.
  - **2차 확인**(`confirm`): `approved`가 `true`면 확정하고 바로 제재합니다. `false`면 `RECEIVED`로 돌아가고 이유가 상세의 `confirmedMemo`에 남습니다. 1차 검토한 사람이면 403 `MEMBER-403-01`, 1차 검토 전이면 409 `MEMBER-409-04`, 이미 끝났으면 409 `MEMBER-409-03`, 없는 번호는 404 `MEMBER-404-03`입니다.
- 위반 점수는 스팸·욕설 1점, 가짜 프로필 2점, 성희롱·위협 3점, 기타 1~3점입니다. **최근 2년 합계**로 제재(`type`)가 정해집니다. 점수마다 받은 날부터 2년 뒤에 따로 사라집니다.
  - 1~2점 `WARNING`(경고), 3~5점 `SUSPENSION`(15일 정지), 6~9점 `SUSPENSION`(30일 정지), 10점 이상 `PERMANENT_REVIEW`(30일 정지하고 최고관리자의 결정을 기다림). 영구 정지로 결정하면 `PERMANENT`, 아니면 `SUSPENSION`이 됩니다.
  - 정지하면 모든 기기에서 로그아웃되고, 로그인하면 403 `AUTH-403-06`입니다. 기간이 끝나면 자동으로 풀립니다. 관리자가 직접 건 회원 정지는 기간이 없고 직접 풀어야 합니다.
  - 제재를 취소하면 점수가 빠지고, 뒤에 받은 제재와 정지 기간도 다시 계산합니다. 이미 취소했거나 결정할 수 없는 제재면 409 `MEMBER-409-05`, 없는 번호는 404 `MEMBER-404-05`입니다. 영구 정지한 회원은 회원 정지 해제도 최고관리자만 할 수 있습니다.
  - 회원은 `/members/me/sanctions`로 자기 경고·정지를 봅니다. 경고는 따로 알림이 가지 않으므로 앱을 열 때 조회해 새 `sanctionId`가 있으면 안내해 주세요.
  - `reportCount`(누적 신고 횟수)는 접수할 때 늘고, 기각해도 줄지 않습니다. 이 횟수로는 제재하지 않고, 확정된 신고의 점수만 셉니다.
  - 상세의 `description`·`handledMemo`·`confirmedMemo`는 `&`, `<` 등을 바꾸지 않은 원래 글자입니다. HTML로 넣지 말고 글자로만 보여 주세요.
- 관리자 인원 제한은 **통째로 바뀝니다.** `maxSystem`은 꼭 보내야 하고 1~10만 됩니다. 나머지는 0 이상이고, 보내지 않거나 `null`이면 제한이 없어집니다. 처음 값은 최고관리자 10, 관리자 20, 매니저 30, 분석가 10명입니다. 탈퇴하거나 사용 중지한 관리자는 세지 않습니다. 자리가 없으면 관리자 추가·권한 변경·다시 사용이 409 `AUTH-409-08`입니다. 지금 인원보다 작게 줄여도 기존 관리자는 그대로입니다.
- 공통 코드 관리는 DB 코드(`/codes/groups/{그룹}`)만 바꿉니다. 서버에 고정된 코드(`/codes/enums`, 성별·취미 등)는 바꿀 수 없습니다.
  - 한 개는 `{codeId, groupCode, parentCodeId, name, nameEn, nameJa, nameZh, sortOrder, visible, children}`이고 `children`에 하위 코드가 들어갑니다. 추가·수정·숨김 응답도 바뀐 코드를 같은 모양으로 줍니다.
  - `codeId`·`groupCode`는 대문자로 시작하는 대문자·숫자·`_` 20자 이하이고 **만든 뒤 바꿀 수 없습니다.** `parentCodeId`는 같은 그룹의 코드여야 하고, 최상위 코드면 비웁니다.
  - 한국어(`name`)·영어(`nameEn`) 이름은 필수, 일본어·중국어는 비우면 한국어로 보입니다. 이름은 50자 이하, `sortOrder`는 0~9999입니다. 수정은 **통째로 바뀝니다.** 일본어·중국어를 보내지 않으면 지워집니다.
  - 삭제는 없습니다. `visible: false`로 숨기면 하위 코드까지 공개 조회에서 빠지고, 이미 저장된 값은 그대로입니다.
  - 오류: 이미 있는 코드 409 `SYSTEM-409-01`, 상위 코드가 없거나 다른 그룹 400 `SYSTEM-400-02`, 없는 코드 404 `SYSTEM-404-01`
- 팝업·배너의 값은 `{site, shape, audience, title, titleEn, titleJa, titleZh, content, contentEn, contentJa, contentZh, buttonText, buttonTextEn, buttonTextJa, buttonTextZh, linkUrl, startAt, endAt, sortOrder}`입니다. 응답에는 `displayId`, `siteName`(예: `Nova앱`), `status`, `visible`이 더 있습니다.
  - `site`: `NOVA_APP`(Nova앱), `NOVA_WEB`(Nova 광고 사이트). 공지사항·FAQ도 같은 값을 씁니다. 사이트마다 자기 값으로 조회하면 그 사이트 것만 옵니다. `shape`: `CENTER_POPUP`(가운데 팝업), `BOTTOM_POPUP`(아래 팝업), `TOP_BANNER`(띠 배너). `audience`: `ALL`(전체), `GUEST`(로그인 전), `MEMBER`(로그인 후)
  - `status`: `HIDDEN`(꺼짐), `SCHEDULED`(예약), `ACTIVE`(노출 중), `ENDED`(종료). 서버가 켜짐 여부와 기간으로 계산합니다.
  - 제목(100자)은 한국어·영어 필수, 본문(1,000자)은 팝업만 한국어·영어 필수입니다. 일본어·중국어는 비우면 한국어로 보입니다. HTML은 쓸 수 없고 본문에 줄바꿈만 됩니다.
  - `sortOrder`는 **1~10**입니다. 작은 수가 먼저이고, 같으면 최근에 등록한 것이 먼저입니다. 범위 밖으로 저장돼 있던 것은 수정할 때 1~10으로 바꿔야 합니다.
  - 버튼(30자)은 선택입니다. 쓰려면 한국어·영어 글자와 `linkUrl`을 모두 넣습니다. 링크는 `/`로 시작하는 사이트 안의 주소나 `https://` 주소만 됩니다.
  - 일시는 **한국 시간** `2026-12-24 10:00:00` 모양입니다. 시작 시각부터 보이고 종료 시각에 내려갑니다. 삭제는 없고 끄기만 있습니다.
  - 오류: 종료가 시작보다 늦지 않음 400 `SYSTEM-400-03`, 팝업 본문 없음 400 `SYSTEM-400-04`, 버튼 일부만 입력 400 `SYSTEM-400-05`, 없는 번호 404 `SYSTEM-404-03`
- 화면에 띄울 것은 `GET /api/system/v1/displays?site=NOVA_APP&loggedIn=true`로 받습니다(로그인 없이 호출). 응답은 `{popups: [], banners: []}`이고 한 개는 `{displayId, shape, title, content, buttonText, linkUrl, contentType, imageUrl}`입니다.
- **이미지 팝업·배너** (`contentType: "IMAGE"`): `imageUrl`을 보여 주고, 누르면 `linkUrl`로 갑니다. `title`은 화면 읽기용 글입니다. 이미지 주소는 로그인 없이 부를 수 있지만 **`X-Nova-Secret` 헤더는 필요**하므로, 웹에서는 `<img src>`에 바로 넣지 말고 헤더를 붙여 받아서 보여 줍니다.
- 관리자: 등록 때 `contentType`(TEXT·IMAGE, 비우면 TEXT)을 정하고 바꿀 수 없습니다(400 `SYSTEM-400-06`). 이미지 종류는 등록 → 이미지 올리기 → 켜기 순서입니다. 한국어 이미지 없이 켜면 400 `SYSTEM-400-09`.
  - 팝업은 최대 3개, 띠 배너는 최대 2개이고 보여 줄 순서대로 옵니다. 팝업은 앞에서부터 하나씩 띄웁니다. 글자는 `Accept-Language` 언어로 옵니다.
  - 서버는 로그인 여부를 확인하지 않으므로 화면이 `loggedIn`으로 알려 줍니다. 누구나 볼 수 있으니 비밀 내용은 넣지 않습니다.
  - 다른 응답과 달리 팝업·배너의 글자와 링크는 `&`, `<` 등을 바꾸지 않은 원래 글자입니다. **HTML로 넣지 말고 글자로만** 보여 주세요. "오늘 하루 보지 않기"는 `displayId`로 브라우저에 저장합니다.
- 공지사항의 값은 `{site, title, titleEn, titleJa, titleZh, content, contentEn, contentJa, contentZh, pinned, publishAt}`입니다. 관리자 응답에는 `noticeId`, `siteName`, `status`, `visible`이 더 있습니다.
  - 제목(100자)·본문(5,000자)은 한국어·영어 필수, 일본어·중국어는 비우면 한국어로 보입니다. 글자 규칙(HTML 불가, 글자로만 보여 주기)은 팝업·배너와 같습니다.
  - `publishAt`은 **한국 시간** `2026-12-24 10:00:00` 모양입니다. 미래로 넣으면 그 시각부터 보입니다(예약). `status`: `HIDDEN`(숨김), `SCHEDULED`(예약), `ACTIVE`(게시 중). 삭제는 없고 숨김만 있습니다.
- 화면에서는 로그인 없이 `GET /api/system/v1/notices?site=NOVA_APP&page=&size=`(목록: `{noticeId, title, pinned, publishAt}`, 고정한 것 먼저 → 최근 게시 순)와 `GET /api/system/v1/notices/{noticeId}`(상세: `content` 추가)를 씁니다. 글자는 `Accept-Language` 언어로 옵니다. 없거나 숨겼거나 게시 전이면 404 `SYSTEM-404-04`입니다.
- FAQ의 값은 `{site, category, question, questionEn, questionJa, questionZh, answer, answerEn, answerJa, answerZh, sortOrder}`입니다. 관리자 응답에는 `faqId`, `siteName`, `visible`이 더 있습니다.
  - `category`: `SERVICE`(서비스 소개), `ACCOUNT`(가입·계정), `MATCHING`(매칭), `SAFETY`(안전·신고), `OTHER`(기타). 질문은 200자, 답변은 2,000자, `sortOrder`는 0~9999이고 작은 수가 먼저입니다.
  - 한국어·영어는 필수, 일본어·중국어는 비우면 한국어로 보입니다. 글자 규칙(HTML 불가, 글자로만 보여 주기)은 팝업·배너와 같습니다. 없는 번호는 404 `SYSTEM-404-05`입니다.
- 화면에서는 로그인 없이 `GET /api/system/v1/faqs?site=NOVA_WEB&category=`로 FAQ를 받습니다. `category`는 선택입니다. 공개한 것이 보여 줄 순서대로 페이지 없이 모두 오고, 한 개는 `{faqId, category, question, answer}`입니다. 글자는 `Accept-Language` 언어로 옵니다.
- 활동 기록은 관리자 API를 부르면 서버가 자동으로 남깁니다. 조회와 거절된 요청(403 등), 관리자 로그인 성공·실패도 남습니다. 화면에서 따로 보낼 것은 없습니다. 고치거나 지우는 API는 없습니다.
  - 한 줄은 `{id, occurredAt, loginId, userUuid, role, action, actionName, target, reason, changes, success, httpStatus, errorCode, method, path, ipAddress}`이고 최신 순입니다. `from`·`to`는 `2026-12-24` 모양이고 그날을 포함합니다. 최고관리자가 아니면 403입니다.
  - `target`은 회원 uuid, 관리자 아이디, 공통 코드 ID, 팝업·배너·공지사항·FAQ·신고·제재·설문 문항 번호입니다. 비밀번호·토큰·회원 찾기에 입력한 이메일과 휴대폰은 남기지 않습니다. 아이디 모양이 아닌 값으로 한 로그인 시도도 남기지 않습니다.
  - `changes`는 바꾸기 전/후 값 `[{field, before, after}]`입니다(예: `상태`, `정상 이용 중`, `이용 정지`). 바꾼 것이 없거나 실패했으면 빈 배열입니다. 비밀번호를 바꾼 일은 값 없이 `action`으로만 남습니다.
  - CSV는 한 번에 10,000건까지입니다. 넘으면 400 `AUTH-400-11`이니 기간을 줄이라고 안내하세요. 토큰이 필요하므로 링크가 아니라 요청으로 받아 파일로 저장합니다.
  - 1년이 지난 기록은 매일 새벽 4시 30분(한국 시간)에 지웁니다. 기간은 서버 설정 `nova.auth.admin-activity.retention`(기본 `365d`, 30일 이상)으로 바꿉니다.
  - `action` 코드: `ACTIVITY_LOG_VIEW`(활동 기록 조회), `ACTIVITY_LOG_EXPORT`(활동 기록 CSV 다운로드), `MEMBER_LIST`(회원 목록 조회), `MEMBER_SEARCH`(이메일·휴대폰으로 회원 찾기), `MEMBER_VIEW`(회원 상세 조회), `MEMBER_MEMO_LIST`(회원 메모 목록 조회), `MEMBER_MEMO_CREATE`(회원 메모 쓰기), `MEMBER_MEMO_DELETE`(회원 메모 삭제), `MANUAL_MATCHING_CANDIDATES`(수동 매칭 후보 조회), `MANUAL_MATCHING_CREATE`(두 회원 소개), `MANUAL_MATCHING_LIST`(수동 매칭 기록 조회), `GUEST_INQUIRY_LIST`(비회원 문의 목록 조회), `GUEST_INQUIRY_VIEW`(비회원 문의 상세 조회), `GUEST_INQUIRY_ANSWER`(비회원 문의 답변), `SURVEY_QUESTION_LIST`(설문 문항 목록 조회), `SURVEY_QUESTION_VIEW`(설문 문항 상세 조회), `SURVEY_QUESTION_CREATE`(설문 문항 등록), `SURVEY_QUESTION_UPDATE`(설문 문항 수정), `SURVEY_QUESTION_ORDER_CHANGE`(설문 문항 순서 변경), `SURVEY_QUESTION_MATCHING_CHANGE`(설문 문항 매칭 설정 변경), `SURVEY_QUESTION_VISIBILITY_CHANGE`(설문 문항 숨김·공개), `SURVEY_STATISTICS_VIEW`(설문 통계 조회), `MATCHING_STATISTICS_VIEW`(매칭 통계 조회), `MATCHING_DAILY_STATISTICS_VIEW`(일별 매칭 추이 조회), `TODO_VIEW`(할 일 개수 조회), `MEMBER_SUSPEND`(회원 정지), `MEMBER_RESUME`(회원 정지 해제), `MEMBER_APPROVE`(가입 승인), `MEMBER_REJECT`(가입 반려), `MEMBER_REJECT_DECIDE`(올라온 반려 결정), `MEMBER_REVIEW_OPEN`(가입 심사 열기), `MEMBER_APPEAL_DECIDE`(반려 이의 처리), `MEMBER_ASSIGNEE_CHANGE`, `DATING_ASSIGNEE_CHANGE`(담당자 변경), `DATING_APPROVE`, `DATING_REJECT`, `DATING_REJECT_DECIDE`, `DATING_REVIEW_OPEN`, `DATING_APPEAL_DECIDE`(소개팅 심사), `REPORT_LIST`(신고 목록 조회), `REPORT_VIEW`(신고 상세 조회), `REPORT_FILE_VIEW`(신고 증거 파일 보기), `REPORT_CHAT_VIEW`(신고된 대화 보기), `REPORT_CHAT_IMAGE_VIEW`(신고된 대화의 사진 보기), `REPORT_HANDLE`(신고 1차 검토), `REPORT_CONFIRM`(신고 2차 확인), `SANCTION_LIST`(제재 목록 조회), `SANCTION_CANCEL`(제재 취소), `SANCTION_PERMANENT`(영구 정지 결정), `SIGNUP_LIMIT_VIEW`(가입 인원 제한 조회), `SIGNUP_LIMIT_CHANGE`(가입 인원 제한 변경), `MATCHING_WEIGHT_VIEW`(소개 점수 비율 조회), `MATCHING_WEIGHT_CHANGE`(소개 점수 비율 변경), `MATCHING_WEIGHT_STATISTICS_VIEW`(점수 비율별 매칭 결과 조회), `ADMIN_LOGIN`(관리자 로그인), `INITIAL_PASSWORD_CHANGE`(초기 비밀번호 변경 후 로그인), `LOGOUT`(로그아웃), `LOGOUT_ALL`(모든 기기 로그아웃), `PASSWORD_CHANGE`(본인 비밀번호 변경), `ADMIN_WITHDRAW`(관리자 본인 탈퇴), `ADMIN_ROLE_CHANGE`(관리자 권한 변경), `ADMIN_DELETE`(관리자 삭제), `ADMIN_PASSWORD_RESET`(관리자 비밀번호 초기화), `SESSION_LIST`(로그인 기기 목록 조회), `SESSION_LOGOUT_ALL`(모든 기기 강제 로그아웃), `SESSION_LOGOUT`(특정 기기 강제 로그아웃), `ADMIN_LIST`(관리자 목록 조회), `ADMIN_SUSPEND`(관리자 사용 중지), `ADMIN_RESUME`(관리자 다시 사용), `ADMIN_LIMIT_VIEW`(관리자 인원 제한 조회), `ADMIN_LIMIT_CHANGE`(관리자 인원 제한 변경), `ADMIN_CREATE`(관리자 계정 추가), `CODE_LIST`(공통 코드 조회), `CODE_CREATE`(공통 코드 추가), `CODE_UPDATE`(공통 코드 수정), `CODE_VISIBILITY_CHANGE`(공통 코드 숨김·다시 표시), `DISPLAY_LIST`(팝업·배너 목록 조회), `DISPLAY_VIEW`(팝업·배너 상세 조회), `DISPLAY_CREATE`(팝업·배너 등록), `DISPLAY_UPDATE`(팝업·배너 수정), `DISPLAY_VISIBILITY_CHANGE`(팝업·배너 끄기·다시 켜기), `NOTICE_LIST`(공지사항 목록 조회), `NOTICE_VIEW`(공지사항 상세 조회), `NOTICE_CREATE`(공지사항 등록), `NOTICE_UPDATE`(공지사항 수정), `NOTICE_VISIBILITY_CHANGE`(공지사항 숨김·공개), `FAQ_LIST`(FAQ 목록 조회), `FAQ_VIEW`(FAQ 상세 조회), `FAQ_CREATE`(FAQ 등록), `FAQ_UPDATE`(FAQ 수정), `FAQ_VISIBILITY_CHANGE`(FAQ 숨김·공개), `FAQ_DELETE`(FAQ 삭제), `NOTICE_DELETE`(공지사항 삭제)
  - 공통 코드, 팝업·배너, 공지사항 관리의 기록은 다른 서비스에서 보내므로 보통 1~2초 늦게 보입니다
- 로그인할 수 있는 마지막 최고관리자는 탈퇴·삭제·사용 중지·권한 변경을 할 수 없습니다(사용 중지한 최고관리자는 세지 않음): 409 `AUTH-409-04`.
- 첫 관리자 계정은 서버가 켜질 때 환경 변수 `NOVA_ADMIN_LOGIN_ID`, `NOVA_ADMIN_PASSWORD`로 한 번만 만들어집니다. 비밀번호는 가입 규칙과 같습니다. 값은 저장소에 넣지 말고 실행 환경(IntelliJ 실행 설정, `.env`)에만 두세요.
- 이메일로 만든 예전 관리자가 한 명뿐이면, `NOVA_ADMIN_LOGIN_ID`를 넣고 서버를 켤 때 그 계정에 아이디가 붙습니다(비밀번호는 그대로). 아이디 없는 관리자가 여러 명이면 붙이지 않고 경고 로그를 남기므로 `tb_user.login_id`를 직접 넣습니다.

### 프로필 사진 (로그인 필요)

| 메서드 | 주소 | 내용 |
|---|---|---|
| PUT | `/api/member/v1/members/me/profile-images` | `multipart/form-data`의 `files`로 3~5장을 보내 **전체 교체**. 보낸 순서가 노출 순서, 첫 장이 대표. `idPhotoOrder`로 증명사진이 몇 번째인지(1부터) 보냄 |
| PUT | `/api/member/v1/members/me/profile-images/{imageId}/id-photo` | 이미 올린 사진 중 한 장을 증명사진으로 정하기. 전에 정한 사진은 풀림. 응답은 내 사진 목록 |
| GET | `/api/member/v1/members/me/profile-images` | 내 사진 목록 `[{imageId, sortOrder, isMain, isIdPhoto, url}]` |
| GET | 목록의 `url` | 사진 파일(JPEG) |

- JPEG·PNG만, 장당 10MB까지 받습니다. 서버가 긴 변 1280px JPEG로 줄이고, 휴대폰 회전 정보대로 세우며, 위치 정보 같은 메타데이터는 지웁니다.
- 증명사진은 최대 1장이고 다른 회원에게도 보입니다. **소개팅/맞선을 켰으면 꼭 있어야** 하므로 `idPhotoOrder` 없이 바꾸면 400 `MEMBER-400-17`입니다(사진 수를 벗어난 값도 같음). 친구찾기만 쓰면 생략할 수 있습니다. 대표 사진은 증명사진이 아니어도 됩니다.
- 오류: 개수가 맞지 않으면 `MEMBER-400-01`, 사진이 아니거나 깨졌으면 `MEMBER-400-02`, 너무 크면 `COMMON-413-00`. 하나라도 잘못되면 아무것도 바뀌지 않습니다.
- 사진 보기에도 로그인 토큰이 필요합니다. `<img src>`에는 헤더를 넣을 수 없으므로 `fetch`로 받아 `URL.createObjectURL(blob)`으로 표시합니다. 같은 주소는 하루 동안 브라우저가 다시 받지 않습니다(사진을 바꾸면 주소가 바뀝니다).

```javascript
const form = new FormData();
photos.forEach(file => form.append('files', file));        // 순서대로, 첫 장이 대표
await api.put('/api/member/v1/members/me/profile-images', form); // Content-Type 은 직접 정하지 않는다 (boundary 자동)
```

---

## 4. 응답 형식

성공과 실패 모두 같은 형식입니다.

```json
{
  "success": false,
  "message": null,
  "data": null,
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "spanId": "00f067aa0ba902b7",
  "path": "/api/auth/v1/login",
  "error": {
    "code": "AUTH-400-03",
    "message": "The ID or password is incorrect.",
    "displayType": "TOAST",
    "violations": []
  },
  "timestamp": "2026-12-11T10:15:30"
}
```

| 필드 | 설명 |
|---|---|
| `success` | 성공 여부 |
| `data` | 성공 시 결과 (없으면 `null`) |
| `traceId` | 요청 추적 ID. 응답 헤더 `X-Trace-Id`에도 있습니다. **문의·버그 신고 때 함께 전달해 주세요.** 서버 로그를 바로 찾을 수 있습니다 |
| `error.code` | 오류 코드 (`{모듈}-{HTTP 상태}-{순번}`). **화면 분기는 이 값으로 합니다** |
| `error.message` | 사용자에게 보여 줄 문구. 요청 언어로 옵니다 |
| `error.displayType` | 문구를 보여 주는 방식 (아래 표) |
| `error.violations` | 입력값 오류 목록 `[{ "field": "email", "message": "..." }]`. 입력칸 아래 표시용 |

### `displayType` 처리

| 값 | 화면 처리 |
|---|---|
| `TOAST` | 잠깐 떴다 사라지는 안내 |
| `ALERT` | 확인 버튼이 있는 경고창 |
| `CONFIRM` | 확인·취소를 고르는 창 |
| `PAGE` | 오류 페이지로 이동 |
| `LOG` / `NONE` | 화면에 보여 주지 않음 |

### 자주 처리해야 하는 오류

| 코드 | 상황 | 프론트 처리 |
|---|---|---|
| `GATEWAY-401-04` | 액세스 토큰 만료 | 리프레시 토큰으로 재발급 후 원래 요청 재시도 |
| `GATEWAY-401-02`, `GATEWAY-401-03` | 토큰이 잘못됐거나 없음 | 로그인 화면으로 |
| `AUTH-401-03` ~ `AUTH-401-06` | 재발급 실패 (세션 만료, 다른 기기 등) | 저장된 토큰을 지우고 로그인 화면으로 |
| `GATEWAY-403-04`, `AUTH-403-04` | 이용 정지 회원 | 안내 후 로그아웃 |
| `AUTH-403-06` (403) | 기간이 정해진 이용 정지. `message`에 종료일과 사유가 들어 있음 | `message`를 그대로 안내 |
| `MEMBER-403-02` (403) | 가입 승인을 기다리는 회원이 소개·친구·차단·신고를 씀 | 승인 상태 화면으로 이동 |
| `AUTH-403-09` (403) | 가입할 수 없는 나이 (지금은 만 19~49세만 가능). `message`에 나이 범위가 들어 있음 | `message`를 그대로 안내 |
| `AUTH-403-05` (403) | 초기 비밀번호를 쓰는 관리자의 로그인 | 새 비밀번호 입력 화면으로 이동 |
| `AUTH-410-01` (410) | 탈퇴한 회원 (비밀번호가 맞을 때만) | 탈퇴 안내. 저장된 토큰 지우기 |
| `AUTH-400-03` | 이메일 또는 비밀번호가 틀림 (없는 이메일도 같은 응답) | 같은 문구로 안내. 어느 쪽이 틀렸는지 알려 주지 않기 |
| `AUTH-423-01` (423) | 비밀번호를 15분 안에 5번 틀려 15분 동안 잠김. 잠긴 동안은 맞는 비밀번호도 거부 | "15분 뒤 다시 시도" 안내. 자동으로 다시 보내지 않기 |
| `AUTH-409-04` (409) | 마지막 남은 최고관리자의 탈퇴·삭제·사용 중지·권한 변경 | 다른 최고관리자를 먼저 만들라고 안내 |
| `AUTH-409-07` (409) | 이미 쓰는 관리자 아이디 | 다른 아이디를 입력하라고 안내 |
| `AUTH-409-08` (409) | 그 권한의 관리자 인원이 가득 참 (추가, 권한 변경, 다시 사용) | 다른 관리자를 사용 중지하거나 제한을 늘리라고 안내 |
| `COMMON-429-00` | 요청이 너무 많음 (로그인·관리자 로그인·가입·가입 이메일 인증·비밀번호 찾기는 IP마다 1분에 10번, 그 밖은 사용자마다 1초에 20번) | 응답 헤더 `Retry-After`(초)만큼 기다린 뒤 재시도. 바로 반복해서 다시 보내지 않기 |
| `GATEWAY-503-02` | 서비스가 불안정해 잠시 끊어 둔 상태 (기본 10초) | 안내 문구를 보여 주고, 10초쯤 뒤 다시 시도 |
| `COMMON-504-00` | 서비스가 10초 안에 응답하지 않음. **서버에서는 처리가 끝났을 수 있음** | 저장·가입 같은 요청은 자동으로 다시 보내지 말고 결과부터 확인 |
| `COMMON-5xx-xx`, `GATEWAY-5xx-xx` | 서버 오류 | 일반 오류 안내 (`traceId`와 함께 신고) |

---

## 5. 요청 예 (JavaScript)

```javascript
const api = axios.create({ baseURL: 'https://<게이트웨이 주소>' });

api.interceptors.request.use((config) => {
  config.headers['X-Nova-Secret'] = APP_SECRET;            // 환경별 값
  config.headers['Accept-Language'] = userLanguage ?? 'ko'; // ko | en | ja | zh
  config.headers['X-Device-Id'] = deviceId;               // 처음 한 번 만들어 localStorage 에 저장
  config.headers['X-Device-Type'] = 'WEB';
  config.headers['X-App-Version'] = APP_VERSION;
  if (accessToken) config.headers['Authorization'] = `Bearer ${accessToken}`;
  return config;
});
```

---

## 6. 앞으로 바뀔 수 있는 것

아래 항목은 보안 개선 단계(로드맵 ③)에서 정리할 예정입니다. 바뀌면 이 문서를 먼저 고칩니다.

- **`X-Nova-Secret`**: 앱 구분용 이름표입니다. 보안이 필요한 부분은 로그인 토큰(JWT)이 맡습니다. 앱 위·변조 확인이 필요해지면 Play Integrity·App Attest 같은 플랫폼 기능을 따로 검토합니다.
