# Nova API

**Anonymous Planet**(친구 찾기 / 맞선 매칭 서비스)의 백엔드이자, **새 MSA 프로젝트를 시작할 때 그대로 가져다 쓰는 Spring Cloud 표준 템플릿**입니다.
서비스 도메인(회원·인증·알림 등)은 예시이고, 핵심은 공통 라이브러리와 인프라 구성입니다.

| 항목 | 버전 / 도구 |
|---|---|
| 언어 | Java 25 (Gradle 9.9, JDK는 toolchain으로 자동 설치) |
| 프레임워크 | Spring Boot 4.2.0, Spring Cloud 2026.0.0 (JSON: Jackson 3) |
| 빌드 | Gradle (Groovy DSL) 멀티 프로젝트, 버전 카탈로그(`gradle/libs.versions.toml`) |
| 인프라 | Config Server, Eureka, Spring Cloud Gateway(WebFlux), Spring Cloud Bus |
| 저장소 | MySQL(JPA + QueryDSL), Redis(세션), Kafka(이벤트·설정 갱신) |
| 테스트·CI | JUnit 5, Testcontainers, GitHub Actions(`.github/workflows/ci.yml`) |

---

## 목차

1. [구성](#1-구성)
2. [빠르게 실행하기](#2-빠르게-실행하기)
3. [빌드와 테스트](#3-빌드와-테스트)
4. [공통 라이브러리](#4-공통-라이브러리)
5. [인증 흐름](#5-인증-흐름)
6. [설정](#6-설정)
7. [새 서비스 추가하기](#7-새-서비스-추가하기)
8. [코드 컨벤션: API 주소와 요청 검증](#8-코드-컨벤션-api-주소와-요청-검증)
9. [문서와 규칙](#9-문서와-규칙)

---

## 1. 구성

```mermaid
flowchart LR
    Client([클라이언트]) --> GW[Gateway :8080<br/>JWT 검증 · 헤더 전달]
    GW --> AUTH[auth :9002]
    GW --> MEM[member :9003]
    GW --> SYS[system :9000]
    GW --> NOTI[notification :9001]

    AUTH & MEM & SYS & NOTI -.설정.-> CFG[Config Server :8888]
    AUTH & MEM & SYS & NOTI & GW -.등록.-> EUREKA[Eureka :8761]

    AUTH --> REDIS[(Redis)]
    GW --> REDIS
    AUTH & MEM & SYS & NOTI --> MYSQL[(MySQL)]
    AUTH & MEM & NOTI <--> KAFKA[(Kafka)]
```

### 모듈

```
nova-api/
├── infra/                       # 인프라 서버 (Spring Boot 앱)
│   ├── nova-config-server       # 설정 서버. nova-api-config 저장소(GitHub)를 제공
│   ├── nova-discovery-server    # Eureka (Basic 인증)
│   └── nova-gateway-server      # API 게이트웨이 (WebFlux). JWT 검증, 라우팅, Swagger 통합
├── services/                    # 비즈니스 서비스 (Servlet/MVC) — 도메인은 예시
│   ├── nova-auth-service        # 계정·회원가입·로그인·토큰 재발급·세션 관리
│   ├── nova-member-service      # 회원 기능 (프로필·소개·친구·채팅·알림·신고·문의). DB는 nova_member_db
│   ├── nova-system-service      # 공통 코드 조회·관리
│   └── nova-notification-service# 이메일 등 알림 (Kafka 이벤트 구독)
├── library/                     # 공통 라이브러리 jar (auto-configuration)
│   ├── nova-core  nova-logging  nova-client  nova-web
│   ├── nova-persistence  nova-security  nova-messaging
│   └── nova-sample              # 예시 도메인 코드 (새 프로젝트에서는 빼도 됨)
├── docker/                      # 로컬 인프라 compose, MySQL 초기화 스크립트
├── docker-compose.yml           # 전체 시스템 컨테이너 실행
├── docs/                        # 연동 안내·설계 문서 (기획서는 docs/planning/README.md 참고)
└── nova-naming-convention.md    # 코드 컨벤션
```

### 포트와 게이트웨이 경로

| 앱 | 포트 | 관리 포트 | 게이트웨이 경로 |
|---|---|---|---|
| nova-config-server | 8888 | (같은 포트) | - |
| nova-discovery-server | 8761 | (같은 포트) | - |
| nova-gateway-server | 8080 | 18080 | - |
| nova-system-service | 9000 | 19000 | `/api/system/**` |
| nova-notification-service | 9001 | 19001 | `/api/notification/**` |
| nova-auth-service | 9002 | 19002 | `/api/auth/**` |
| nova-member-service | 9003 | 19003 | `/api/member/**` |

**관리 포트**는 헬스체크·Prometheus 지표 같은 관리 엔드포인트 전용 "직원 출입문"입니다(아래 5장 "관리 포트와 Prometheus").

---

## 2. 빠르게 실행하기

인프라(MySQL·Redis·Kafka)는 Docker로, 서비스는 IntelliJ에서 `local` 프로필로 실행합니다.
자세한 방법은 **[docker/local/README.md](docker/local/README.md)** 를 보세요.
화면 확인용 샘플 회원·관리자를 넣는 방법도 그 문서의 "샘플 데이터 넣기"에 있습니다.

```powershell
# 1) 인프라 실행 (docker/local 폴더)
Copy-Item .env.example .env      # 처음 한 번
docker compose up -d
```

2) IntelliJ에서 아래 순서로 실행합니다(앞 서버가 뜬 뒤 다음 서버).

**config-server → discovery-server → system → notification → auth → member → gateway**

| 확인할 곳 | 주소 |
|---|---|
| 헬스체크 | `http://localhost:{관리 포트}/nova/management/health` (config·discovery는 일반 포트) |
| Eureka 대시보드 | http://localhost:8761 |
| 통합 Swagger (local·dev만, 운영은 항상 꺼짐) | http://localhost:8080/swagger-ui.html |

> 전체를 컨테이너로 띄우려면 루트 `docker-compose.yml`을 사용합니다. 먼저 `bootJar`로 jar를 만들고, `env/.env.docker.example`을 복사해 `env/.env.docker`를 준비합니다.

---

## 3. 빌드와 테스트

Gradle Wrapper를 사용합니다. 프로젝트는 **폴더를 포함한 전체 경로**로 지정합니다(`:services:nova-auth-service`).

```powershell
.\gradlew.bat build                                   # 전체 빌드 + 테스트 (CI와 같음: build -x bootJar)
.\gradlew.bat :services:nova-auth-service:test        # 모듈 테스트
.\gradlew.bat :services:nova-auth-service:bootJar     # 실행 jar
```

- PR과 `main` push마다 GitHub Actions가 전체 빌드·테스트를 실행합니다.
- 코드를 바꿀 때는 JUnit 테스트를 함께 작성합니다. 라이브러리 설정은 `ApplicationContextRunner` 기반 `*AutoConfigurationTest`로 검증합니다.

### 통합 테스트 (진짜 MySQL·Redis)

이름이 `*IntegrationTest`이고 `@Testcontainers`가 붙은 테스트는 테스트하는 동안만 Docker로 진짜 MySQL·Redis를 띄웠다가 지웁니다([Testcontainers](https://testcontainers.com)). `docker/local`의 개발용 DB는 건드리지 않습니다.

| 테스트 | 확인하는 것 |
|---|---|
| `AuthFlowIntegrationTest` (auth) | 가입 → 프로필 저장 → 로그인 → 토큰 재발급 → 로그아웃, 개인정보 암호화 저장, 중복 가입 거절 |
| `RateLimitIntegrationTest` (게이트웨이) | 요청 수 제한 429, 기다리면 다시 통과, Redis가 멈추면 통과 |

- **준비:** Docker Desktop만 켜 두면 됩니다. 처음에는 이미지를 받느라 더 걸립니다.
- **Docker가 꺼져 있으면:** 이 테스트들만 건너뜁니다. GitHub Actions에서는 건너뛰지 않도록 `DockerInCiTest`가 Docker가 없으면 실패시킵니다.
- **Docker를 켠 뒤에도 건너뛴 것으로 나오면:** Gradle이 이전 결과를 다시 쓴 것입니다. `--rerun`을 붙여 실행합니다.

```powershell
.\gradlew.bat :services:nova-auth-service:test --rerun
```

---

## 4. 공통 라이브러리

서비스는 **의존성만 추가하면** 공통 기능이 켜집니다(Spring Boot auto-configuration). 서비스가 같은 빈을 직접 등록하면 그것이 우선합니다.
`services/*`에는 루트 `build.gradle`이 7개 라이브러리를 모두 넣어 줍니다. 게이트웨이는 `nova-core`만 사용합니다.

| 라이브러리 | 하는 일 | 문서 |
|---|---|---|
| nova-core | 공통 응답·예외·ErrorCode, Enum(`BaseEnum`), 유틸, Jackson·Jasypt 설정 | [README](library/nova-core/README.md) |
| nova-logging | 분산 추적(Micrometer Tracing)·MDC 필터, 환경별 logback 설정 | [README](library/nova-logging/README.md) |
| nova-client | Feign 기본값(타임아웃, 조회만 재시도), 원격 오류 변환 | [README](library/nova-client/README.md) |
| nova-web | MVC 공통 예외 처리, 언어(i18n), 비동기, 서비스 Swagger | [README](library/nova-web/README.md) |
| nova-persistence | `BaseEntity`·Auditing, QueryDSL, Enum·JSON 컨버터, 개인정보 암호화 | [README](library/nova-persistence/README.md) |
| nova-security | 게이트웨이 시크릿 검증, `UserContext`, 관리자 권한, XSS, Feign 헤더 전파 | [README](library/nova-security/README.md) |
| nova-messaging | Kafka 발행·구독 공통 설정, 실패 시 재시도·DLT 보관, 이벤트·토픽 정의 | [README](library/nova-messaging/README.md) |
| nova-sample | **예시.** 회원 코드(MBTI·혈액형 등), 회원 이벤트·토픽·메일. 쓰는 서비스만 직접 추가 | [README](library/nova-sample/README.md) |

### 새 프로젝트에 가져갈 것

| 구분 | 모듈 |
|---|---|
| 그대로 가져가기 | `infra/*`, `library/*`(`nova-sample` 제외) |
| 참고하고 바꾸기 | `services/*`. 로그인·토큰·메일 발송은 재사용하고, 회원 항목은 새 프로젝트에 맞게 바꿉니다 |
| 빼도 되는 것 | auth의 `auth.signup`(예시 가입) 패키지, `nova-member-service`(예시 회원), `library/nova-sample`. 빼는 순서는 [README](library/nova-sample/README.md#빼는-방법)에 있습니다 |

공통 라이브러리와 `infra/*`가 `nova-sample`을 쓰면 `SampleDependencyTest`가, auth의 공통 코드가 `auth.signup`을 쓰거나 member가 계정 표를 쓰면 `MemberSeparationTest`가 실패합니다.

---

## 5. 인증 흐름

1. **게이트웨이**가 먼저 클라이언트가 보낸 게이트웨이 전용 헤더(`X-User-*`, `X-Gateway-Secret` 등)를 지웁니다(사용자 위조 방지). 그다음 JWT를 검증하고, Redis에 세션이 살아 있는지 확인합니다. 세션을 지우면 access token도 바로 막힙니다.
2. 사용자 정보(id·uuid·role·status)와 토큰의 기기 ID, trace id, IP를 헤더로 붙이고, 언어(`Accept-Language`)는 지원 언어(ko·en·ja·zh) 하나로 맞춘 뒤 **게이트웨이 시크릿**(`X-Gateway-Secret`)을 추가해 서비스로 넘깁니다.
3. **서비스**에서는 `nova-security`가 시크릿을 검증하고 `UserContext`에 사용자 정보를 담습니다. 서비스는 JWT를 직접 파싱하지 않습니다.
4. 서비스 간 Feign 호출에도 같은 헤더가 자동으로 전파됩니다.
5. `/v1/admin/**`는 매니저 이상(`ROLE_SYSTEM`·`ROLE_ADMIN`·`ROLE_MANAGER`)만 호출할 수 있습니다(없으면 401, 권한 부족은 403).

토큰·세션은 auth가 관리합니다. 세션은 Redis 해시 `refresh:{userUuid}`(필드: 기기 ID)에 저장하고, 계정당 최대 로그인 기기 수는 `nova.auth.jwt.max-device`(기본 5)입니다.

---

## 6. 설정

- 각 앱의 `application.yml`에는 `spring.config.import: optional:configserver:...`만 있습니다. **실제 설정은 별도 비공개 저장소 `nova-api-config`** 에 있고 Config Server가 제공합니다.
- 파일 구성: `<앱이름>.yml`, `<앱이름>-{local,dev,staging,prod,docker}.yml`, 모든 앱이 공유하는 `application.yml`
- 설정 변경은 Kafka 위의 Spring Cloud Bus로 전파됩니다(`/nova/management/busrefresh`).
- 비밀 값은 서버 환경변수로 넣습니다(아래 표). 설정 파일에 꼭 둬야 하면 Jasypt `ENC(...)`로 암호화합니다.
- Actuator 기본 경로는 `/nova/management`입니다.

### 분산 추적 (trace id)

- 요청 하나가 게이트웨이 → 서비스 → Feign·Kafka를 거쳐도 같은 `traceId`로 이어집니다. 로그에서 이 값으로 검색합니다.
- Micrometer Tracing + OpenTelemetry를 쓰고, 표준 헤더 `traceparent`로 전달합니다.
- 추적 기록을 외부 도구(Tempo, Jaeger 등)로 보내는 기능은 **기본으로 꺼져 있습니다.** 아래 주소를 설정하면 보냅니다.

| 키 | 기본값 | 설명 |
|---|---|---|
| `management.opentelemetry.tracing.export.otlp.endpoint` | 없음 (안 보냄) | OTLP 수신 주소. 예: `http://localhost:4318/v1/traces` |
| `management.tracing.sampling.probability` | `0.1` | 보낼 요청의 비율 (`1.0`이면 전부). 로그의 `traceId`는 이 값과 관계없이 항상 찍힘 |

### 요청 수 제한

짧은 시간에 너무 많이 요청하면 게이트웨이가 429로 막습니다(`RateLimitFilter`). 횟수는 Redis에서 세므로 게이트웨이가 여러 대여도 함께 셉니다.

| 설정 (`nova.gateway.rate-limit.*`) | 기본값 | 뜻 |
|---|---|---|
| `enabled` | `true` | `false`면 제한하지 않음 |
| `auth.paths` | 로그인·가입 경로 | IP마다 세는 경로 |
| `auth.requests` / `auth.seconds` | `10` / `60` | 60초에 10번 |
| `api.requests` / `api.seconds` | `20` / `1` | 그 밖의 요청. 1초에 20번 (로그인 사용자마다, 비로그인은 IP마다) |

- **계산 방식:** 표준 `RedisRateLimiter`(토큰 버킷)입니다. 다 쓰면 한꺼번에 풀리지 않고 조금씩 채워집니다. 예: 로그인은 10번을 다 쓰면 6초마다 한 번씩 다시 할 수 있습니다.
- **적용:** 값을 바꾸면 게이트웨이를 다시 시작해야 합니다.
- **⚠️ 로드밸런서 뒤에 둘 때:** `GATEWAY_TRUSTED_PROXIES`에 로드밸런서 IP를 꼭 넣습니다. 비어 있으면 모든 사용자가 같은 IP로 보여 로그인 제한을 다 같이 나눠 씁니다.

### 서킷 브레이커

서비스가 느리거나 멈추면 게이트웨이가 그 서비스로 가는 요청을 잠시 끊고 바로 503으로 안내합니다(Spring Cloud CircuitBreaker + Resilience4j). 서비스마다 따로 끊기므로 다른 서비스는 계속 쓸 수 있습니다.

| 상태 | 뜻 | 다음 상태로 넘어가는 때 |
|---|---|---|
| `CLOSED` | 정상 연결 | 최근 20건 중 50% 이상 실패하면 `OPEN` |
| `OPEN` | 끊김 (503 `GATEWAY-503-02`) | 10초가 지난 뒤 요청이 오면 `HALF_OPEN` |
| `HALF_OPEN` | 3건만 보내 보는 중 | 실패가 50% 미만이면 `CLOSED`, 아니면 `OPEN` |

- **실패로 세는 것:** 연결 실패와 시간 초과(10초)만 셉니다. 서비스가 보낸 500 응답은 세지 않고 그대로 전달합니다.
- **값 바꾸기:** 설정 저장소의 `resilience4j.*`를 고치고 게이트웨이를 다시 시작합니다. 기본값은 게이트웨이 `application.yml`에 있습니다.
- **서비스 하나만 대기 시간 늘리기:** `resilience4j.timelimiter.instances.auth-service.timeout-duration: 30s` (파일 올리기처럼 오래 걸리는 API가 있을 때)
- **확인:** 상태가 바뀌면 게이트웨이 로그에 `[CircuitBreaker]`로 남습니다.
- **여러 대일 때:** 끊김 상태는 게이트웨이마다 따로 판단합니다.

### 채팅 신호 (웹소켓)

앱이 켜져 있는 동안 연결을 하나 유지하고, 새 대화나 읽음이 생기면 바로 알려 주는 "호출 벨"입니다. 벨만 울리고 대화 내용은 보내지 않습니다. 앱이 기존 채팅 API로 내용을 받습니다.

1. 앱이 게이트웨이 `/api/member/v1/chat-socket`에 토큰 헤더로 연결합니다. 이 라우트(`auth-chat-socket`, member로 보냄)에는 서킷 브레이커가 없습니다. 붙이면 시간 제한(10초) 뒤에 끊깁니다.
2. 대화 저장이 끝나면 member가 Redis 채널 `nova:chat:signal`에 신호를 올리고, 모든 member 서버가 받아 자기에게 연결된 회원에게 보냅니다.
3. member가 30초마다 연결을 확인해, 로그인 세션이 사라졌거나 응답이 없는 연결을 끊습니다.

- **⚠️ 로드밸런서 뒤에 둘 때:** 웹소켓 연결을 허용하고, 아무것도 오가지 않을 때 끊는 시간을 30초보다 길게(60초 이상) 둡니다.
- 신호를 놓쳐도 대화는 저장돼 있으므로 앱이 다시 연결할 때 API로 받습니다.

### DB 변경 (Flyway)

Flyway는 DB 변경 일지입니다. 서비스가 켜질 때 `src/main/resources/db/migration`의 SQL 중 아직 실행하지 않은 것을 번호 순서대로 실행하고, DB의 `flyway_schema_history` 표에 기록합니다. JPA는 테이블을 만들지 않고 엔티티와 맞는지 검사만 합니다(`ddl-auto: validate`).

| 서비스 | 테이블 관리 |
|---|---|
| system, notification, auth, member | Flyway |

테이블을 바꾸는 순서:

1. `V2__add_code_description.sql`처럼 다음 번호의 새 SQL 파일을 만듭니다(밑줄 두 개).
2. 엔티티를 같은 모양으로 고칩니다. 서로 다르면 서비스가 켜지지 않습니다.
3. 테스트를 실행합니다(`FlywayMigrationTest`가 빈 MySQL에서 전체 SQL을 실행해 봅니다).

- Kafka를 구독하는 서비스는 중복 처리 기록 표(`tb_processed_event`)도 자기 `V1__init.sql`에 넣습니다. 모양은 nova-messaging의 `processed-event.sql`과 같게 둡니다.

- **이미 실행된 SQL 파일은 고치지 않습니다.** 내용이 바뀌면 Flyway가 실행을 막습니다.
- local·docker는 전에 JPA가 만든 DB도 그대로 이어 쓰도록 `baseline-on-migrate`를 켭니다. 서버 환경(dev·staging·prod)은 켜지 않습니다.
- DB 계정에 테이블을 만들고 바꾸는 권한이 있어야 합니다.

### 관리 포트와 Prometheus

게이트웨이·서비스는 관리 엔드포인트(`/nova/management/**`)를 **관리 전용 포트**(`management.server.port`, 일반 포트 + 10000)에서만 엽니다. 일반 포트에는 관리 엔드포인트가 없습니다.

| 포트 | 누가 오나 | 검사 |
|---|---|---|
| 일반 포트 (8080, 9000~) | 사용자 요청(게이트웨이 경유) | 지금처럼 토큰·게이트웨이 시크릿·출처 검사 |
| 관리 포트 (18080, 19000~) | Prometheus, 헬스체크 | **검사 없음** → 내부망에서만 열고 로드밸런서·인터넷에는 열지 않음 |

- 지표 주소: `http://<인스턴스>:<관리 포트>/nova/management/prometheus`
- 포트는 환경변수 `MANAGEMENT_PORT`로 바꿀 수 있습니다.
- Eureka에 등록할 때 관리 포트가 메타데이터 `management.port`로 함께 올라갑니다. Prometheus는 Eureka에서 대상을 찾습니다.

```yaml
# prometheus.yml 예시
scrape_configs:
  - job_name: nova
    metrics_path: /nova/management/prometheus
    eureka_sd_configs:
      - server: http://<eureka 주소>:8761/eureka
        basic_auth: { username: <eureka 계정>, password_file: /etc/prometheus/eureka-password }
    relabel_configs:
      # 관리 포트를 메타데이터에서 꺼내 접속 주소로 쓴다 (관리 포트가 없는 config·discovery는 제외)
      - source_labels: [__meta_eureka_app_instance_metadata_management_port]
        regex: .+
        action: keep
      - source_labels: [__meta_eureka_app_instance_ip_addr, __meta_eureka_app_instance_metadata_management_port]
        separator: ':'
        target_label: __address__
      - source_labels: [__meta_eureka_app_name]
        target_label: application
```

**비밀 값 원칙**

| 환경 | 비밀 값 |
|---|---|
| `local`, `docker` (개발자 PC) | 환경변수, 없으면 설정 저장소의 로컬 기본값 |
| `dev`, `staging`, `prod` (서버) | **환경변수만.** 기본값이 없어서 등록하지 않으면 앱이 시작하지 않습니다 |

**서버(dev·staging·prod)에 등록할 환경변수**

| 환경변수 | 설정 키 | 쓰는 앱 | 내용 |
|---|---|---|---|
| `X_GATEWAY_SECRET` | `nova.security.x-gateway-secret` | 게이트웨이, 모든 서비스 | 게이트웨이를 거쳤다는 증표. 모든 앱이 같은 값 |
| `NOVA_CLIENT_HEADER_VALUE` | `nova.security.client-header-value` | 게이트웨이 | 앱 구분 값(`X-Nova-Secret` 헤더 값, 보안 장치 아님) |
| `JWT_ACCESS_PRIVATE_KEY` | `nova.auth.jwt.access-token.private-key` | **auth만** | access token 서명용 RSA 개인키. 다른 앱에는 등록하지 않습니다 |
| `JWT_ACCESS_PUBLIC_KEY` | `nova.auth.jwt.access-token.public-key` | 게이트웨이 | access token 검증용 RSA 공개키. 위 개인키와 짝 |
| `JWT_REFRESH_SECRET` | `nova.auth.jwt.refresh-token.secret` | auth | refresh token 서명 키 |
| `DB_PASSWORD` | `nova.datasource.password` | DB를 쓰는 서비스 | 서비스별 DB 계정 비밀번호 |
| `DISCOVERY_ADMIN_PASSWORD` | `nova.discovery.user.password` | 모든 앱 | Eureka 접속 비밀번호. discovery 서버의 계정도 이 값으로 만들어진다 (아이디는 `DISCOVERY_ADMIN_NAME`, 기본 `admin`) |
| `NOVA_ENCRYPTION_KEY`, `NOVA_ENCRYPTION_SALT` | `nova.secret.encryption.*` | 서비스 | 개인정보 암호화 키. ⚠️ 바꾸면 기존 암호화 데이터를 못 읽습니다 |
| `MAIL_PASSWORD` | `nova.notification.email.password` | notification | 메일 계정 비밀번호 |
| `JASYPT_ENCRYPTOR_PASSWORD` | `jasypt.encryptor.password` | 모든 앱 | 설정의 `ENC(...)` 값 복호화 비밀번호 |
| `SWAGGER_HEADER_VALUE` | `nova.swagger.header-value` | dev의 게이트웨이·서비스 | Swagger 접근 키 |

> 비밀번호·키·토큰은 절대 이 저장소에 넣지 않습니다. 비공개 설정 저장소(`nova-api-config`)나 환경 변수로만 관리합니다.

**access token 키 한 쌍 만들기** (환경마다 따로, Git Bash에서 실행)

```bash
# 1. 개인키 파일 만들기
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out jwt-private.pem
# 2. JWT_ACCESS_PRIVATE_KEY 값 (auth에만 등록)
openssl pkcs8 -topk8 -nocrypt -in jwt-private.pem -outform DER | base64 -w0 > private-key.txt
# 3. JWT_ACCESS_PUBLIC_KEY 값 (게이트웨이에 등록)
openssl pkey -in jwt-private.pem -pubout -outform DER | base64 -w0 > public-key.txt
```

- 저장소 **바깥 폴더**에서 실행하고, 환경변수에 등록한 뒤 세 파일을 지웁니다.
- 두 값은 항상 **함께** 바꿉니다. 짝이 맞지 않으면 로그인은 되지만 그다음 요청이 모두 401이 됩니다.
- 키를 바꾸면 이미 발급된 access token은 쓸 수 없습니다.

---

## 7. 새 서비스 추가하기

1. `services/` 아래에 기존 서비스(예: `nova-system-service`)를 복사해 `nova-<이름>-service`를 만듭니다.
2. `settings.gradle`에 모듈을 추가합니다.
   ```groovy
   include 'services:nova-<이름>-service'
   findProject(':services:nova-<이름>-service')?.name = 'nova-<이름>-service'
   ```
3. 패키지를 `com.nova.anonymousplanet.<이름>`으로 바꾸고, `application.yml`의 `spring.application.name`을 수정합니다.
   - `@SpringBootApplication`만 두면 됩니다. `@ComponentScan`·`@EntityScan`은 필요 없습니다.
4. `nova-api-config`에 `nova-<이름>-service*.yml`을 추가합니다(포트, DB 등).
   - config 서버의 `application-local.yml`·`application-docker.yml`에 있는 `search-paths`에도 폴더 이름을 넣습니다. 빠지면 설정을 찾지 못합니다.
5. 게이트웨이에 노출하려면 `GatewayRouteConfiguration`에 라우트를 추가합니다.
6. 로컬 DB가 필요하면 `docker/mysql/init/01-create-databases.sh`, `docker/local/.env.example`, `env/.env.docker.example`에 DB·계정을 추가합니다.
7. 루트 `docker-compose.yml`에 컨테이너를 추가합니다.

---

## 8. 코드 컨벤션: API 주소와 요청 검증

패키지·이름 규칙은 [nova-naming-convention.md](nova-naming-convention.md), 전체 작업 규칙은 [CLAUDE.md](CLAUDE.md)를 봅니다. 여기에는 API를 만들 때 매번 지켜야 하는 규칙만 모았습니다.

### API 주소

| 규칙 | 예 |
|---|---|
| 모양은 `/api/{서비스}/v{버전}/{자원}`. 게이트웨이가 `/api/{서비스}`를 떼고 서비스에는 `/v1/{자원}`으로 보냅니다 | `GET /api/system/v1/codes/enums` |
| 자원은 소문자 복수 명사, 여러 단어는 `-` | `codes`, `login-histories` |
| 동작은 HTTP 메서드로 나타냅니다 (GET 조회, POST 생성, PUT·PATCH 수정, DELETE 삭제) | `PATCH /v1/members/me` |
| 메서드로 나타내기 어려운 동작만 맨 끝에 동사, POST | `POST /v1/admin/users/{userUuid}/sessions/logout` |
| 관리자 API는 `/v1/admin/**` (`NovaAdminAccessInterceptor`가 권한 검사) | `GET /v1/admin/users/{userUuid}/sessions` |
| 인증 동작은 예외로 동사 주소 | `/v1/login`, `/v1/token/refresh` |
| 공개 여부를 주소에 넣지 않습니다(`/public/` 금지). 로그인 없이 쓰는 주소는 설정 저장소 `nova-gateway-server.yml`의 `nova.security.free-paths`에 등록 | |

### 조회 조건

쿼리 값은 도메인 DTO 안의 record로 묶어 받습니다. 주소 값(`@PathVariable`)은 쿼리 값이 덮어쓸 수 있어 묶지 않습니다.

```java
public ResponseEntity<...> getNotices(@ParameterObject @ModelAttribute @Valid NoticeDto.SearchRequest request)
```

### 요청 검증

요청 DTO에 Bean Validation 어노테이션을 붙이고, 컨트롤러에서 `@Valid`로 검사합니다. 실패하면 400(`COMMON-400-01`)과 함께 항목별 오류 목록(`error.violations`)이 요청 언어로 나갑니다.

```java
public record SignupRequest(
        @NotBlank(message = "{violation.email.required}")
        @Email(message = "{violation.email.format}")
        @Size(max = 254, message = "{violation.email.size}")
        String email,

        @NotBlank(message = "{violation.password.required}")
        @Password                       // nova-core 재사용 어노테이션 (기본 문구 포함)
        String password,

        @NotNull(message = "{violation.isTermsAgreed.required}")
        @AgreedYes(message = "{violation.isTermsAgreed.must-agree}")
        YesNoCode isTermsAgreed
) {}
```

| 번호 | 규칙 | 이유 |
|---|---|---|
| 1 | 문자열에는 `@Size(max = …)`를 붙입니다. 한도는 DB 칸보다 작게 잡습니다 | 긴 값이 DB 오류(500) 대신 400이 됩니다 |
| 2 | 경로 값(`@PathVariable`)과 헤더에도 `@Size` 등을 붙입니다 | 엉뚱한 값이 서비스 안쪽까지 들어가지 않습니다 |
| 3 | 문구는 직접 쓰지 않고 키로 적습니다: `message = "{violation.<필드>.<규칙>}"` | 요청 언어(ko·en·ja·zh)로 나갑니다 |
| 4 | 문구는 서비스의 `src/main/resources/i18n/errors_<언어>.properties` 4개(ko 포함)에 둡니다 | `{max}`, `{value}`처럼 어노테이션 값을 넣을 수 있습니다 |
| 5 | 자주 쓰는 규칙은 nova-core 재사용 어노테이션을 씁니다 | 규칙과 문구가 한 곳에 모입니다 |
| 6 | 재사용 어노테이션은 null을 통과시킵니다. 필수 여부는 `@NotBlank`·`@NotNull`을 함께 붙입니다 | 오류 문구가 겹치지 않습니다 |
| 7 | 암호화해서 저장하는 칸은 평문보다 약 1.4배 + 40자 길게 잡습니다 | 예: `tb_user_privacy` 512자 |

**키 규칙:** `violation.<필드>.<규칙>`. 규칙 이름은 `required`(필수), `format`(형식), `size`(길이), `min`·`max`(범위), `past`(과거 날짜), `mismatch`(불일치), `must-agree`(동의 필수)를 씁니다.

```properties
# services/nova-auth-service/src/main/resources/i18n/errors_ko.properties
violation.email.required=이메일은 필수입니다.
violation.email.size=이메일은 {max}자 이하로 입력해주세요.
# errors_en.properties
violation.email.size=Email must be {max} characters or fewer.
```

**재사용 어노테이션 (nova-core `core.validation`)**

| 어노테이션 | 검사 | 기본 문구 키 |
|---|---|---|
| `@Password` | 8~25자, 대문자·소문자·숫자·특수문자 각각 포함 | `violation.password.format` |
| `@PhoneNumber` | 010·011·016~019로 시작하는 10~11자리 숫자 | `violation.phoneNumber.format` |
| `@AgreedYes` | `YesNoCode`가 Y | `violation.must-agree` (항목별 문구는 `message`) |

**자동 검사 (각 서비스 테스트에 둡니다)**

| 테스트 | 검사 도구 (nova-web) | 잡아내는 것 |
|---|---|---|
| `ValidationMessageTest` | `ValidationMessageVerifier` | 직접 쓴 문구, 4개 언어 파일 중 빠진 키 |
| `SwaggerAnnotationTest` | `SwaggerAnnotationVerifier` | 컨트롤러의 `@Tag`·`@Operation`·`@Parameter`, 조회 조건 DTO의 `@Schema` 누락 |

새 서비스를 만들면 이 두 테스트도 함께 복사합니다.

---

## 9. 문서와 규칙

| 문서 | 내용 |
|---|---|
| [CLAUDE.md](CLAUDE.md) | 작업 규칙, 아키텍처 상세, 라이브러리 빈 추가 규칙 |
| [nova-naming-convention.md](nova-naming-convention.md) | 패키지·이름 규칙 |
| [docs/api-client-guide.md](docs/api-client-guide.md) | **프론트 연동 안내**: 보내야 하는 헤더, 언어, 요청·응답 형식, 오류 처리 |
| [docs/request-flow.md](docs/request-flow.md) | **요청 흐름 도식**: 로그인 성공·실패, 데이터 요청이 게이트웨이와 서비스에서 지나는 필터와 헤더 변화, 서비스 직접 접근 현황 |
| [docs/email-template-guide.md](docs/email-template-guide.md) | **메일 템플릿**: Enum으로 메일 보내기, 파일로 내용 바꾸기, 새 종류 추가 |
| [docs/planning/](docs/planning/README.md) | 기획서 위치 안내, 백엔드 전달서 |
| [docker/local/README.md](docker/local/README.md) | 로컬 개발 환경 |

**Git 규칙**: `main`에 직접 커밋하지 않고 작업마다 새 브랜치 → PR로 진행합니다. 커밋 메시지는 `[Type] 한국어 요약` 형식입니다(`Feat`, `Fix`, `Refactor`, `Chore`, `Docs`, `Test`).
