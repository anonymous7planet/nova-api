# 요청 흐름: 게이트웨이부터 서비스까지

프론트 요청이 게이트웨이와 서비스에서 어떤 필터를 어떤 순서로 지나는지, 단계마다 어떤 헤더가 붙고 지워지는지 정리한 문서입니다.
프론트 개발자가 보내야 하는 헤더는 [api-client-guide.md](api-client-guide.md)에 따로 정리되어 있습니다.

> 기준: 2026-12-12 `main` (PR #30까지 반영)

## 그림으로 보기

아래 그림 6장에 이 문서 내용을 쉽게 정리했습니다. 그림 원본(HTML)은 `images/request-flow/src/`에 있고, 고친 뒤 `bash render.sh`를 실행하면 PNG를 다시 만듭니다.

| 그림 | 내용 |
|---|---|
| [① 전체 구조](images/request-flow/01-overview.png) | 프론트 → 게이트웨이 → 서비스 |
| [② 로그인 요청](images/request-flow/02-login.png) | 단계별로 하는 일과 실패 응답 |
| [③ 로그인 후 데이터 요청](images/request-flow/03-data-request.png) | 토큰·세션·시크릿·IP 검사 순서 |
| [④ 헤더 변화](images/request-flow/04-headers.png) | 프론트가 보내는 헤더, 게이트웨이가 지우고 넣는 헤더 |
| [⑤ 서비스 직접 접근](images/request-flow/05-direct-access.png) | 지금 상태와 다음 주 목표 |
| [⑥ Swagger](images/request-flow/06-swagger.png) | 문서가 열리는 흐름과 발견한 문제 |

![전체 구조](images/request-flow/01-overview.png)
![로그인 요청](images/request-flow/02-login.png)
![로그인 후 데이터 요청](images/request-flow/03-data-request.png)

## 목차
1. [전체 구조](#1-전체-구조)
2. [게이트웨이 필터 순서](#2-게이트웨이-필터-순서)
3. [서비스 필터 순서](#3-서비스-필터-순서)
4. [로그인 성공](#4-로그인-성공)
5. [로그인 실패](#5-로그인-실패)
6. [로그인 후 데이터 요청](#6-로그인-후-데이터-요청)
7. [단계별 헤더 변화](#7-단계별-헤더-변화)
8. [서비스 직접 접근 현황](#8-서비스-직접-접근-현황)

---

## 1. 전체 구조

```mermaid
flowchart LR
    FE([프론트]) -->|"/api/{서비스}/v1/..."| GW[Gateway :8080]
    GW -->|"lb://서비스 (Eureka)"| AUTH[auth :9002]
    GW --> SYS[system :9000]
    GW --> NOTI[notification :9001]
    GW -. 라우트 없음 .-> USER[user :9003]
    GW <-->|토큰 세션 조회| REDIS[(Redis)]
    AUTH <-->|토큰 세션 저장| REDIS
    AUTH --> DB[(MySQL)]
    EUREKA[Eureka :8761] -.서비스 위치.- GW
```

- **경로 규칙:** 게이트웨이는 `/api/{서비스}/` 두 단계를 잘라서 넘깁니다(`stripPrefix(2)`).
  - 예: `/api/auth/v1/login` → auth 서비스의 `/v1/login`
- **user 서비스:** 게이트웨이 라우트가 아직 없습니다. 주석 처리되어 있어서 프론트에서 게이트웨이로 호출할 수 없습니다.

## 2. 게이트웨이 필터 순서

게이트웨이는 WebFlux 기반입니다. **WebFilter**(Spring Security 포함)가 먼저 돌고, 그다음 라우트가 정해진 뒤 **GlobalFilter**가 순서대로 돕니다.

| 순서 | 필터 | 종류 | 하는 일 | 실패하면 |
|---|---|---|---|---|
| 1 | `InternalHeaderStripFilter` | WebFilter | 클라이언트가 보낸 게이트웨이 전용 헤더 9개를 지움 (`X-User-*`, `X-Gateway-Secret`, `X-Client-IP`, `X-Request-Path`, `X-Span-Id`, `X-Service-Name`) | - (지우고 경고 로그만) |
| 2 | `TraceIdFilter` | WebFilter | `X-Trace-Id`가 있으면 재사용, 없으면 새로 만듦. 게이트웨이 구간용 `X-Span-Id` 생성 | - |
| 3 | Spring Security: `AuthenticationWebFilter` | WebFilter | 공개 경로가 아니면 `Authorization: Bearer` 토큰 검증(`JwtAuthenticationManager`): ① JWT 서명·만료 ② Redis에 로그인 세션(uuid + deviceId)이 있는지 | 401 `GATEWAY-401-*` |
| 4 | Spring Security: 인가 | WebFilter | 공개 경로는 통과, 나머지는 인증된 요청만 통과 | 401 `GATEWAY-401-01` |
| 5 | 라우트 필터 | GatewayFilter | `/api/{서비스}` 자르기, `X-Gateway-Secret`·`X-Service-Name` 추가 | - |
| 6 | `CustomHeaderFilter` (10) | GlobalFilter | `X-Nova-Secret`이 설정 값과 같은지 확인 (고정 시간 비교) | 403 `COMMON-403` |
| 7 | `LocaleGatewayFilter` (20) | GlobalFilter | `Accept-Language`를 ko·en·ja·zh 중 하나로 맞춰 덮어씀 | - (기본 ko) |
| 8 | `UserHeaderFilter` (40) | GlobalFilter | 로그인한 요청이면 `X-User-*` 4개를 넣고, 모든 요청에 `X-Request-Path`·`X-Client-IP`를 넣음 (덮어쓰기) | - |
| 9 | `AccessLogFilter` (100), `SlowLogFilter` (110) | GlobalFilter | 접근 로그, 느린 요청 로그 | - |
| 10 | LoadBalancer → Netty | 내장 | Eureka에서 서비스 위치를 찾아 전달 | 503 `GATEWAY-503-*` |

- **오류 응답:** 모든 단계의 예외는 `GatewayExceptionHandler`가 공통 형식(`RestGatewayResponse`)으로 바꿉니다.
- **`X-Nova-Secret` 검사 시점:** Spring Security보다 뒤에 돕니다. 그래서 공개 경로가 아닌 곳에 토큰 없이 요청하면 403이 아니라 **401**이 먼저 나옵니다.
- **공개 경로(게이트웨이):**
  - 인증 API: `/api/auth/v1/signup`, `/login`, `/token/refresh`, `/logout`
  - 공개 API 규칙: `/api/*/v1/*/public/**`
  - Swagger·헬스체크·관리 엔드포인트(`/nova/management/**`)
  - `nova.security.free-paths` 설정 값

## 3. 서비스 필터 순서

서비스는 Spring MVC(서블릿) 기반입니다.

| 순서 | 필터·처리 | 하는 일 | 실패하면 |
|---|---|---|---|
| 1 | `MdcClearFilter` | 요청 시작과 끝에 로그 문맥(MDC)을 비움 | - |
| 2 | `TraceAndSpanIdFilter` | `X-Trace-Id` 재사용, 서비스 구간용 `X-Span-Id` 생성. **응답 헤더**에 두 값을 넣음 | - |
| 3 | `MdcFilter` | 요청 헤더(`X-User-Id`, `X-Client-IP`, `Accept-Language` 등)를 로그 문맥에 넣음 | - |
| 4 | `SwaggerKeyFilter` | Swagger 문서 요청일 때만 키 확인 (local·dev에서만 켜짐) | 403 |
| 5 | Spring Security: 공개 경로 | 공개 경로는 **보안 필터 전체를 건너뜀** (`web.ignoring()`) | - |
| 6 | `NovaSecurityFilter` | `X-Gateway-Secret`이 설정 값과 같은지 확인. 같으면 `X-User-*`로 `UserContext`(로그인 사용자 정보)를 만듦 | 403 |
| 7 | Spring Security: IP 검사 | 요청 IP가 ① 게이트웨이 IP 목록에 있거나 ② `X-Service-Name`으로 밝힌 서비스가 Eureka에 등록한 IP와 같아야 함 | 403 |
| 8 | `NovaLocaleResolver` | `Accept-Language`로 응답 언어 결정 | - (기본 ko) |
| 9 | `NovaAdminAccessInterceptor` | `/v1/admin/**`는 관리자만 | 401·403 |
| 10 | 컨트롤러 | `@CurrentUserId` 등으로 `UserContext` 사용 | - |
| 11 | `RestExceptionHandler` | 예외를 공통 응답(`NovaResponse`)으로 바꿈. 메시지는 요청 언어로 | - |

서비스가 다른 서비스를 Feign으로 부를 때는 `NovaFeignInterceptor`가 `X-Gateway-Secret`, `X-Service-Name`, `X-User-*`, `X-Trace-Id`, `X-Client-IP`, `Accept-Language`를 붙여 줍니다. 지금은 Feign 클라이언트를 쓰는 서비스가 없습니다.

## 4. 로그인 성공

```mermaid
sequenceDiagram
    autonumber
    participant FE as 프론트
    participant GW as Gateway
    participant AUTH as auth 서비스
    participant DB as MySQL
    participant R as Redis

    FE->>GW: POST /api/auth/v1/login<br/>X-Nova-Secret, Accept-Language: en-US<br/>body: email, password, deviceId
    Note over GW: 1 헤더 제거 (X-User-* 등)<br/>2 X-Trace-Id 생성
    Note over GW: 3 공개 경로라 토큰 검사 건너뜀
    Note over GW: 5 경로 자르기 /v1/login<br/>X-Gateway-Secret, X-Service-Name 추가
    Note over GW: 6 X-Nova-Secret 확인 OK<br/>7 Accept-Language: en<br/>8 비로그인: X-Request-Path, X-Client-IP만 추가
    GW->>AUTH: POST /v1/login (+ 게이트웨이 헤더)
    Note over AUTH: 공개 경로라 보안 필터(시크릿·IP 검사) 건너뜀
    AUTH->>DB: 이메일 해시로 회원 조회
    DB-->>AUTH: 회원 정보
    Note over AUTH: 비밀번호 확인, 로그인 가능한 상태인지 확인
    AUTH->>AUTH: Access 토큰 생성 (uuid, role, deviceId)<br/>Refresh 토큰 생성
    AUTH->>R: 세션 저장 (회원 uuid 키 안에 deviceId별로<br/>userId, 상태, refresh 토큰, 만료 시간)
    AUTH->>DB: 마지막 로그인 시각 갱신
    AUTH-->>GW: 200 NovaResponse<br/>data: email, name, gender, tokenInfo<br/>응답 헤더 X-Trace-Id, X-Span-Id
    GW-->>FE: 200 (그대로 전달)
    Note over FE: accessToken, refreshToken 저장
```

## 5. 로그인 실패

실패는 어느 단계에서 막히느냐에 따라 응답이 다릅니다.

```mermaid
sequenceDiagram
    autonumber
    participant FE as 프론트
    participant GW as Gateway
    participant AUTH as auth 서비스
    participant DB as MySQL

    FE->>GW: POST /api/auth/v1/login

    alt X-Nova-Secret 없음 또는 틀림
        Note over GW: 6 CustomHeaderFilter
        GW-->>FE: 403 COMMON-403 (게이트웨이가 바로 응답)
    else 요청 형식 오류 (이메일 형식, deviceId 없음 등)
        GW->>AUTH: POST /v1/login
        Note over AUTH: @Valid 검사 실패
        AUTH-->>GW: 400 입력값 오류 + 필드별 사유 (요청 언어)
        GW-->>FE: 400
    else 없는 이메일 / 비밀번호 틀림 / 로그인 불가 상태
        GW->>AUTH: POST /v1/login
        AUTH->>DB: 회원 조회
        Note over AUTH: 셋 다 같은 오류로 응답<br/>(어느 것이 틀렸는지 알려 주지 않음)<br/>실제 사유는 서버 로그에만 남김
        AUTH-->>GW: 400 AUTH-400-03 아이디 또는 비밀번호가 올바르지 않습니다
        GW-->>FE: 400
    else auth 서비스가 꺼져 있음
        Note over GW: Eureka에 인스턴스 없음
        GW-->>FE: 503 GATEWAY-503-*
    end
```

## 6. 로그인 후 데이터 요청

예: system 서비스 API를 Access 토큰과 함께 호출하는 경우

```mermaid
sequenceDiagram
    autonumber
    participant FE as 프론트
    participant GW as Gateway
    participant R as Redis
    participant SVC as system 서비스

    FE->>GW: GET /api/system/v1/...<br/>Authorization: Bearer {accessToken}<br/>X-Nova-Secret, Accept-Language
    Note over GW: 1 헤더 제거 (프론트가 넣은 X-User-Id 등 삭제)<br/>2 X-Trace-Id 생성

    alt 토큰 없음
        GW-->>FE: 401 GATEWAY-401-01 로그인이 필요한 서비스입니다
    else 토큰 서명 오류 또는 만료
        GW-->>FE: 401 GATEWAY-401-02 또는 401-04
        Note over FE: 401-04면 refreshToken으로 재발급 요청<br/>POST /api/auth/v1/token/refresh
    else 토큰은 유효
        GW->>R: 세션 조회 (토큰의 uuid + deviceId)
        alt 세션 없음 (로그아웃했거나 만료)
            R-->>GW: 없음
            GW-->>FE: 401 GATEWAY-401-02
        else 세션 있음
            R-->>GW: userId, 회원 상태
            Note over GW: 5 경로 자르기, X-Gateway-Secret 추가<br/>6 X-Nova-Secret 확인<br/>7 Accept-Language 정리<br/>8 X-User-Id, X-User-Uuid, X-User-Role,<br/>X-User-Status, X-Request-Path, X-Client-IP 덮어쓰기
            GW->>SVC: GET /v1/... (+ 게이트웨이 헤더)
            Note over SVC: 6 X-Gateway-Secret 확인 (틀리면 403)<br/>X-User-* 로 UserContext 생성
            Note over SVC: 7 요청 IP가 게이트웨이 IP인지 확인 (아니면 403)
            Note over SVC: 9 /v1/admin/** 이면 관리자인지 확인
            SVC-->>GW: 200 NovaResponse (traceId, spanId 포함)
            GW-->>FE: 200
        end
    end
```

## 7. 단계별 헤더 변화

로그인한 사용자가 데이터를 요청할 때의 헤더 변화입니다.

| 헤더 | ① 프론트가 보냄 | ② 게이트웨이 → 서비스 | 누가 넣나 | 서비스에서 쓰는 곳 |
|---|---|---|---|---|
| `X-Nova-Secret` | ✅ 필수 | 그대로 전달 | 프론트 | 쓰지 않음 |
| `Authorization` | ✅ 로그인 후 | 그대로 전달 | 프론트 | 쓰지 않음 (게이트웨이가 이미 검증) |
| `Accept-Language` | 선택 | ko·en·ja·zh 중 하나로 **덮어씀** | 게이트웨이 | 응답 언어 |
| `X-Trace-Id` | 선택 | 없으면 **새로 생성** | 게이트웨이 | 로그 추적, 응답에 포함 |
| `X-Span-Id` | ❌ 보내도 지움 | 게이트웨이 구간 ID | 게이트웨이 | 서비스가 새 값으로 교체 |
| `X-Gateway-Secret` | ❌ 보내도 지움 | 설정 값 | 게이트웨이 라우트 | `NovaSecurityFilter` 검사 |
| `X-Service-Name` | ❌ 보내도 지움 | `nova-gateway-server` | 게이트웨이 라우트 | IP 검사(서비스 간 호출일 때) |
| `X-User-Id` | ❌ 보내도 지움 | Redis 세션의 회원 번호 | 게이트웨이 | `UserContext`, `@CurrentUserId` |
| `X-User-Uuid` | ❌ 보내도 지움 | 토큰의 uuid | 게이트웨이 | `UserContext` |
| `X-User-Role` | ❌ 보내도 지움 | 토큰의 권한 (`ROLE_USER` 등) | 게이트웨이 | 관리자 확인 |
| `X-User-Status` | ❌ 보내도 지움 | Redis 세션의 회원 상태 | 게이트웨이 | `UserContext` |
| `X-Request-Path` | ❌ 보내도 지움 | 원래 경로 (`/api/system/v1/...`) | 게이트웨이 | 로그 |
| `X-Client-IP` | ❌ 보내도 지움 | 요청자 IP | 게이트웨이 | 로그 |
| `X-Device-Type` 등 | 선택 | 그대로 전달 | 프론트 | 로그 |

- **비로그인 요청:** `X-User-*` 4개가 빠지고 나머지는 같습니다.
- **응답 헤더:** 서비스가 응답 헤더에 `X-Trace-Id`, `X-Span-Id`를 넣고, 응답 본문(`NovaResponse`)에도 `traceId`가 들어갑니다. 문의할 때 이 값을 알려 주면 로그를 바로 찾을 수 있습니다.

## 8. 서비스 직접 접근 현황

게이트웨이를 거치지 않고 서비스 포트(9000–9003)로 바로 요청하면 어떻게 되는지 정리했습니다. **지금은 환경(local·dev·staging·prod)에 따른 차이가 없습니다.**

| 요청 경로 | 검사 | 직접 호출 결과 (모든 환경) |
|---|---|---|
| 공개 경로: 로그인·회원가입·토큰 재발급·로그아웃, `/v1/*/public/**` | 없음 | ⚠️ **누구나 호출 가능** |
| 관리 엔드포인트 `/nova/management/**` (health, metrics, prometheus, refresh 등) | 없음 | ⚠️ **누구나 호출 가능** (shutdown은 꺼져 있음) |
| Swagger | local·dev에서만 Swagger 키 | 키가 있으면 호출 가능 |
| 그 밖의 모든 API | ① `X-Gateway-Secret` ② 요청 IP | 시크릿을 알고, 허용된 IP에서 보내면 통과 |

**허용된 IP**는 아래 둘 중 하나입니다.
1. **게이트웨이 IP:** Eureka에 등록된 게이트웨이 IP, 그리고 코드에 고정된 `172.30.1.96`·`127.0.0.1`. 고정 IP는 모든 환경에 적용되며, `TODO: 수정필요`로 남아 있습니다.
2. **서비스 IP:** `X-Service-Name` 헤더로 밝힌 서비스가 Eureka에 등록한 IP

**그래서 지금은 이렇습니다.**
- **local에서 Postman:** `127.0.0.1`로 호출하고 `X-Gateway-Secret`을 넣으면 됩니다. 로그인 사용자 흉내는 `X-User-*`를 직접 넣으면 됩니다.
  - 주소를 `localhost`로 쓰면 IPv6 주소(`0:0:0:0:0:0:0:1`)로 잡혀서 403이 날 수 있습니다.
- **staging·prod:** 서버 안(`127.0.0.1`)이나 `172.30.1.96`에서 시크릿을 가지고 호출하면 게이트웨이를 거치지 않아도 통과합니다.
- **공개 경로와 관리 엔드포인트:** 서비스 포트에 닿기만 하면 어느 환경에서든 시크릿 없이 호출됩니다.
- **네트워크 차단 없음:** 서비스 포트를 외부에서 막는 네트워크 설정(방화벽, 내부망 전용)은 아직 없습니다. 배포 구성(로드맵 ⑧)이 정해지지 않았기 때문입니다.

개선 계획은 로드맵 ③ 보안 작업에 들어 있습니다.
