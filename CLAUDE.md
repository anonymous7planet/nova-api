# CLAUDE.md

Claude Code가 이 저장소에서 작업할 때 따르는 안내서입니다. 로컬·클라우드 세션 모두 이 파일을 읽으므로, 작업 규칙도 여기에 둡니다.

## 1. 작업 규칙 (반드시 지킬 것)

**소통**
- 모든 답변·문서·코드 주석은 **한국어**로 작성합니다. 코드, 경로, 명령어는 원문 그대로 둡니다.
- 소스 수정·생성이 끝나면 **IntelliJ에서 테스트 코드를 실행하는 방법**을 함께 안내합니다.

**Git**
- **작업 브랜치의 커밋, push, PR 생성은 관련 테스트가 통과하면 묻지 않고 합니다. 테스트할 것이 없는 문서 변경도 묻지 않습니다. 테스트가 실패했거나 실행하지 못했거나 요청 범위를 벗어나면 먼저 묻습니다.**
- `main`에 직접 커밋하지 않습니다. 작업마다 **새 브랜치 → push → PR**로 진행합니다.
- PR을 만들면 **사용자에게 확인해 달라고 말합니다.** 머지는 사용자가 합니다.
- 커밋 메시지 형식 (Type: `Feat`, `Fix`, `Refactor`, `Chore`, `Docs`, `Test`):
  ```
  [Type] 한국어 요약

  - 변경 내용 불릿
  - 변경 내용 불릿

  Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
  ```
- PR 본문은 한국어로 작성하고 `🤖 Generated with [Claude Code](https://claude.com/claude-code)`로 끝냅니다.

**테스트**
- 코드를 바꿀 때마다 **JUnit 테스트를 함께 작성**하고 같은 커밋에 넣습니다.
- CI(`.github/workflows/ci.yml`)는 `./gradlew build -x bootJar`를 실행합니다. PR 전에 로컬에서 통과를 확인합니다.

**보안**
- 이 저장소(`nova-api`)에는 비밀 값을 넣지 않습니다. 비밀번호·키·토큰은 비공개 설정 저장소(`nova-api-config`)와 환경 변수로만 관리하고, 설정 저장소의 값을 이 저장소에 옮기지 않습니다.
- 비밀 값(시크릿, 키, 비밀번호, 토큰)은 화면이나 로그에 출력하지 않습니다. 비교가 필요하면 출력 없이 비교합니다.
- `docker/local/.env`, `env/.env.docker`는 git 제외 파일입니다. 커밋하지 않습니다.

## 2. 프로젝트 개요

- **Anonymous Planet**(친구 찾기 / 맞선 매칭 서비스)의 백엔드입니다. 기획서는 비공개 저장소 `anonymous7planet/jollyo-rules`의 `projects/nova/docs/plans/`에 있습니다(안내: `docs/planning/README.md`).
- Spring Cloud MSA: Java 25, Spring Boot 4.2.0, Spring Cloud 2026.0.0, Gradle 9.9(Groovy DSL) 멀티 프로젝트.
  - JDK 25가 PC에 없어도 Gradle이 자동으로 내려받습니다(`settings.gradle`의 foojay toolchain 플러그인). IntelliJ에서는 Project SDK를 25로 맞춥니다.
  - JSON은 **Jackson 3**(`tools.jackson.*`)입니다. 매퍼 타입은 `JsonMapper`, 공통 설정은 `JsonMapperBuilderCustomizer`로 넣습니다. 어노테이션(`com.fasterxml.jackson.annotation.*`)만 패키지가 그대로입니다.
  - Boot 4는 자동 설정이 기술별 모듈로 나뉘었습니다(예: `spring-boot-jackson`, `spring-boot-kafka`). 라이브러리에서 그 자동 설정 클래스를 참조하면 해당 모듈을 의존성에 추가합니다.
- 사람용 안내는 루트 `README.md`(전체 구성·실행·새 서비스 추가), `library/*/README.md`(라이브러리별 빈·설정), `docker/local/README.md`(로컬 환경)에 있습니다.
  - 모듈·빈·설정·포트를 바꾸면 해당 README도 함께 고칩니다.

## 3. 빌드와 테스트

Gradle Wrapper를 사용합니다(Bash `./gradlew`, PowerShell `.\gradlew.bat`). 프로젝트는 **폴더를 포함한 전체 경로**로 지정합니다(`:services:nova-auth-service` ⭕, `:nova-auth-service` ❌).

```
./gradlew build                                            # 전체 빌드 + 테스트
./gradlew :services:nova-auth-service:compileJava          # 컴파일만 확인
./gradlew :services:nova-auth-service:test                 # 모듈 테스트
./gradlew :services:nova-auth-service:test --tests 'com.nova.anonymousplanet.auth.SomeTest'
./gradlew :services:nova-auth-service:bootJar              # 실행 jar
```

- 테스트는 JUnit 5입니다. MySQL·Redis가 실제로 필요한 테스트는 Testcontainers로 작성하고 `@Testcontainers(disabledWithoutDocker = true)`를 붙입니다(README 3장).
- 각 모듈의 ErrorCode enum은 `ErrorCodeVerifier`로 규칙을 검사하는 `*ErrorCodeTest`를 둡니다.

## 4. 로컬 실행

**기동 순서:** config-server(8888) → discovery-server(8761) → system(9000) → notification(9001) → auth(9002) → member(9003) → gateway(8080)

- Spring Cloud Bus 때문에 모든 서비스에 Kafka가 필요합니다.

**인프라는 Docker로 띄우고 서비스는 IntelliJ에서 `local` 프로필로 실행합니다.**

- `docker/local/docker-compose.yml`: MySQL, Redis, Kafka(KRaft)를 띄웁니다.
  - 선택 프로필: `tools`(Kafka UI 8090), `cloud`(config/discovery 서버 컨테이너)
  - 계정·포트는 `docker/local/.env`에 둡니다(`.env.example` 참고).
  - 사용법은 `docker/local/README.md`에 있습니다.
- Kafka 리스너: 호스트용 `localhost:9092`, 컨테이너용 `nova-kafka:29092`
- MySQL 초기화: `docker/mysql/init/01-create-databases.sh`가 환경 변수(`*_DB_USER`, `*_DB_PASSWORD`)로 서비스별 DB·계정을 만듭니다.
- 전체 컨테이너 실행: 루트 `docker-compose.yml`을 사용합니다.
  - 모듈 `Dockerfile`이 `build/libs/`의 jar를 복사하므로 **먼저 `bootJar`를 실행**해야 합니다.
  - 환경 파일은 `env/.env.docker`입니다(`env/.env.docker.example` 참고). 서비스별 DB 계정은 설정 저장소의 `docker` 프로필과 같은 변수(`*_DB_USER`, `*_DB_PASSWORD`)를 씁니다.

## 5. 설정 (`../nova-api-config`)

- 서비스의 `application.yml`에는 `spring.config.import: optional:configserver:...`만 있습니다. **실제 설정은 형제 저장소 `nova-api-config`에 있고**, config-server가 GitHub에서 제공합니다.
  - `default-label: main`
  - 인증: `GITHUB_USERNAME`, `GITHUB_TOKEN`
  - 서비스 설정을 바꿀 때는 그 저장소를 수정합니다.
- 파일 구성:
  - 서비스마다 `<name>.yml`, `<name>-{local,dev,staging,prod,docker}.yml`, `<name>-variable.yml`
  - 최상위 `application.yml`: 모든 서비스가 공유합니다(예: `nova.security.x-gateway-secret`).
- 설정 갱신은 Kafka 위의 Spring Cloud Bus로 전파됩니다(`/monitor`, `/nova/management/busrefresh`).
- 비밀 값: `dev`·`staging`·`prod` 프로필은 **환경변수만**(`${ENV}`, 기본값 금지), `local`·`docker`만 `${ENV:로컬기본값}`을 허용합니다. 환경변수 목록은 루트 `README.md` 6장에 있습니다. 새 비밀 설정을 추가하면 이 규칙을 따르고 그 표에도 넣습니다.
- 팝업·배너 이미지는 system 서비스의 폴더(`nova.storage.display-image.dir`, 기본 `./data/display-images`)에 저장합니다. 서버가 여러 대면 공유 디스크가 필요합니다.
- 회원 프로필 사진은 member 서비스의 폴더(`nova.storage.profile-image.dir`, 기본 `./data/profile-images`)에 저장합니다. 컨테이너 실행에서는 루트 `docker-compose.yml`의 volume으로 보존합니다.
- Actuator 경로는 `/nova/management`입니다(헬스체크 `/nova/management/health`).

## 6. 모듈 구조

| 폴더 | 모듈 |
|---|---|
| `infra/` | `nova-config-server`, `nova-discovery-server`(Eureka, Basic 인증), `nova-gateway-server`(Spring Cloud Gateway, **WebFlux**) |
| `services/` | `nova-auth-service`, `nova-member-service`(회원 기능, DB `nova_member_db`), `nova-system-service`, `nova-notification-service` — 모두 Servlet/MVC |
| `library/` | 공유 jar(Boot 플러그인 없음): `nova-core`(상수·예외·`NovaRequest`·`LogContextCode`·i18n), `nova-web`, `nova-security`, `nova-persistence`(JPA + QueryDSL, MySQL), `nova-messaging`(Kafka), `nova-logging`(MDC·logback), `nova-client`(Feign 기본 설정·오류 디코더), `nova-sample`(예시 도메인: 회원 코드·이벤트·메일) |

- 루트 `build.gradle`이 모듈 종류별 공통 설정을 한 번만 적용합니다.
  - 모든 모듈: Java 25(toolchain), BOM, Lombok, JUnit
  - `library/*`: `java-library`. 공개 타입에 쓰이는 의존성만 `api`, 나머지는 `implementation`으로 둡니다.
  - `infra/*`, `services/*`: Boot 플러그인, actuator
  - `services/*`: 7개 공통 라이브러리, Config·Eureka·Bus 클라이언트, Redis. 각 서비스 `build.gradle`에는 그 서비스에만 필요한 의존성만 둡니다.
- 특정 서비스의 도메인 코드(MBTI 같은 코드 Enum, 회원 이벤트·메일)는 공통 라이브러리에 넣지 않고 `nova-sample`에 둡니다. 공통 라이브러리·`infra/*`는 `nova-sample`을 쓰지 않습니다(`SampleDependencyTest`). 쓰는 서비스만 `build.gradle`에 추가합니다.
- auth(`nova-auth-service`)는 **공통 인증**(계정·로그인·토큰·세션)과 **예시 가입**(`auth.signup`: 계정 만들기·정원·이메일 인증·나이 확인·가입 이벤트)을, member(`nova-member-service`)는 **예시 회원**(프로필·소개·친구·채팅·알림·신고·문의)을 맡습니다. auth의 공통 코드는 `auth.signup`과 `nova-sample`을 쓰지 않고, member는 계정 표를 쓰지 않습니다(`MemberSeparationTest`). 두 서비스는 서로의 DB를 보지 않습니다.
  - 가입은 두 단계입니다: 계정 만들기(`auth.signup`의 `MemberSignupService`, 로그인 없이) → 로그인한 상태로 프로필 저장(`MemberProfileService.createProfile`). 나이·정원은 계정을 만들 때 확인합니다.
  - 프로필을 만들 때는 닉네임·사진 3~5장·관심사(선택)만 받고 친구찾기만 켭니다. 나머지 항목은 `null`일 수 있으므로, 프로필 값을 쓰는 코드는 비어 있는 경우를 처리합니다.
  - 생년월일·성별의 원본은 계정(`tb_user`)이고, 프로필은 만들 때 복사합니다.
  - 프로필이 없는 회원은 403입니다. 프로필이 필요한 API를 새로 만들면 `ProfileRequiredInterceptor`의 주소 목록에 넣습니다.
  - 회원 조회(소개·목록·통계 등)는 계정 표를 join하지 않고 프로필(`tb_user_profile`)에 있는 **계정 사본**(uuid·상태·마지막 로그인·가입일·탈퇴일·신고 횟수·사는 곳)을 씁니다. 원본은 계정 표입니다.
    - 계정의 상태·마지막 로그인·사는 곳을 바꾸는 auth 코드는 같은 트랜잭션에서 `AccountEvent`를 올립니다. `AccountEventProducer`가 Kafka(`AccountTopic`)로 보내고 member의 `AccountEventConsumer`가 사본을 맞춥니다(늦게 온 옛 메시지는 무시). 프로필을 새로 만든 직후에는 `NewProfileAccountSync`가 auth에서 한 번 더 읽습니다.
    - member는 정지·신고 횟수·관리자 아이디처럼 계정이 필요한 일을 `nova-client`의 `AccountInternalClient`(HTTP)로만 합니다. auth 안에서는 `LocalAccountInternalClient`가 처리합니다. 계정을 바꾸는 호출은 트랜잭션의 마지막에 두고, 동시 처리를 막을 때는 프로필 행을 잠급니다.
    - member가 켜진 직후 30초쯤은 auth의 서비스 목록에 없어 내부 API가 거절될 수 있습니다. 켜질 때 auth를 부르는 코드는 다시 시도해야 합니다.
    - 이메일·휴대폰·실명은 복사하지 않습니다. 이름으로 찾을 때는 `AccountInternalClient.findByName`(auth 의 `name_hash`, 전체 일치)을 씁니다.
    - member 테스트의 계정은 가짜 클라이언트(`support/FakeAccountClient`, `JdbcAccountClient`와 테스트 전용 계정 표)를 씁니다.
  - 새 회원은 항상 승인받을 때까지 `PENDING`입니다(`MemberSignupService`). 신청·반려·이의 기록은 `tb_member_application`이고, 규칙은 `MemberApplicationEntity`, 흐름은 `SignupApprovalService`에 있습니다. 담당자는 `ReviewerAssigner`가 랜덤으로 정하며, 담당자와 최고관리자만 처리합니다. 영구 반려는 auth의 `signup_blocked_yn`으로 재가입을 막습니다. 로그인은 되므로, 다른 회원을 보거나 연락하는 API를 새로 만들면 `SignupApprovalInterceptor`의 주소 목록에 넣습니다.
  - 소개팅(`DATE`)은 신청해서 승인받아야 켭니다(`DatingApplicationService`, 공통 심사 흐름은 `ApplicationReviewService`). 신청할 때 이상형 묶음을 모두 골랐는지 확인합니다. 승인 여부는 프로필의 `dating_approved_at`·`dating_ended_at`(끈 지 6개월 안이면 다시 켬)입니다. 맞선도 신청해서 승인받아야 켭니다(`MatchApplicationService`, 관리자 이상). 서류·보증금 기능 전까지 신청은 닫혀 있습니다(`nova.member.match-application-open`). 만 31세가 되면 맞선으로 옮기지 않고 소개팅만 끝냅니다(`DatingAgeService`).
  - 모드는 친구찾기(`MemberModeCode.FRIEND`)와 소개팅/맞선(`DATING`)이고 회원이 따로 켭니다(`MemberModeService`). 소개는 소개팅/맞선을 켜고 필수 항목을 다 채운 회원끼리만 합니다. 필수 항목을 바꾸면 `DatingItemService`와 소개 조회 조건 `UserRecommendationRepository.COMPLETE`를 함께 고칩니다.
  - 친구·채팅방·알림은 모드 칸(`mode_code`)으로 나눕니다. 조회·통계에서 `FriendRequestEntity`를 쓰면 모드 조건을 꼭 넣습니다. 친구 삭제는 그 모드만 끝내고 다시 요청할 수 있으며, 차단·신고(`FriendService.separate`)는 두 모드 모두 끝냅니다. 제재·문의 같은 계정 알림은 모드가 `null`입니다.
  - 소개팅/맞선 안에서 소개팅(`ServiceModeCode.DATE`)·맞선(`MATCH`)은 나이로 나눕니다(`ServiceModeService`). 회원끼리 이어 주는 기능은 같은 서비스끼리만 되게 하고, 만 19세 미만은 누구와도 잇지 않습니다.
  - 이메일·비밀번호 가입은 요청 값과 관계없이 서버가 `LoginProviderCode.LOCAL`로 저장합니다.
  - CI(`ci_hash`)는 없을 수 있습니다(관리자, 일부 소셜). 값이 있으면 중복될 수 없고, CI 조회는 값이 있을 때만 합니다. 예시 가입 API에서는 필수입니다.
- 게이트웨이는 `nova-core`에만 의존합니다. 그래서 `nova-core`에는 Feign·서블릿 구현을 넣지 않고, Feign 설정은 `nova-client`에 둡니다.
- 외부 라이브러리 버전은 `gradle/libs.versions.toml`(버전 카탈로그)에서 관리합니다. Spring Boot·Cloud BOM이 관리하는 라이브러리는 버전 없이 적습니다.

## 7. 공통 아키텍처

**빈 등록 (auto-configuration)**
- 라이브러리 빈은 **Spring Boot auto-configuration**으로 등록됩니다. 서비스는 라이브러리를 의존성에 추가하기만 하면 됩니다.
  - 각 라이브러리의 `src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`에 `Nova*AutoConfiguration` 클래스를 적습니다.
  - `*Application`에는 `@ComponentScan`, `@EntityScan`을 두지 않습니다. 서비스는 자기 패키지(`com.nova.anonymousplanet.<service>`)만 스캔합니다.
  - 공통 엔티티(`BaseEntity`)와 `@Converter(autoApply = true)` 컨버터는 `NovaJpaAutoConfiguration`의 `@AutoConfigurationPackage`로 JPA에 등록됩니다.
- 라이브러리에 빈을 추가할 때 지킬 것:
  - `@Component`·`@Configuration`을 쓰지 않습니다. auto-configuration 클래스 안에 `@Bean`으로 등록하고 imports 파일에 적습니다.
  - 빈에는 `@ConditionalOnMissingBean`을 붙여 서비스가 직접 등록한 빈이 우선하게 합니다.
  - Boot 기본 빈을 대신하는 빈은 `@AutoConfiguration(before = ...)`로 순서를 지정합니다(예: Kafka, Locale, Async).
  - 서블릿 전용은 `@ConditionalOnWebApplication(type = SERVLET)`, 리액티브 전용은 `REACTIVE`를 붙입니다.
  - `ApplicationContextRunner`로 조건·우선순위를 검증하는 `*AutoConfigurationTest`를 함께 작성합니다.
- 게이트웨이가 가져가는 `nova-core`에는 서블릿 전용 코드를 넣지 않습니다.

**인증 흐름**
0. **게이트웨이**는 가장 먼저 클라이언트가 보낸 게이트웨이 전용 헤더(`X-User-*`, `X-Gateway-Secret`, `X-Client-IP` 등)를 지웁니다(`InternalHeaderStripFilter`). 이 헤더들은 게이트웨이만 넣습니다. 새 내부 헤더를 추가하면 이 필터의 목록에도 넣습니다.
1. **게이트웨이**가 JWT를 검증합니다(Spring Security `oauth2ResourceServer`, 설정은 `SecurityConfiguration`·`JwtDecoderConfiguration`).
   - access token은 auth가 개인키(RS256)로 서명하고 게이트웨이는 공개키로 확인만 합니다. 개인키는 auth 설정에만 둡니다.
   - 요청마다 Redis 세션 존재도 확인합니다(`JwtSessionAuthenticationConverter`). 세션을 지우면 access token도 즉시 막힙니다.
2. `UserHeaderFilter`가 사용자 정보(id/uuid/role/status)와 토큰의 기기 ID, trace id, IP, locale을 헤더로 넘기고 게이트웨이 시크릿을 붙입니다. 헤더 키는 `LogContextCode`에 있습니다.
3. **하위 서비스**에서는 `nova-security`의 `NovaSecurityFilter`가 동작합니다.
   - 올바른 `X-Gateway-Secret`이 없는 요청을 거부합니다(헬스체크·Swagger·정적 파일만 제외, `SecurityConstants.SERVICE_IGNORED_PATH_PATTERNS`).
   - 게이트웨이·Eureka 서비스·`nova.security.allowed-ips`(local·dev 전용)에서 온 요청만 허용합니다(`TrustedSourceVerifier`).
   - 스레드 로컬 `UserContext`를 채웁니다.
   - 클라이언트 IP는 게이트웨이가 넣은 `X-Client-IP`만 씁니다. `X-Forwarded-For`는 게이트웨이에서만, `nova.gateway.trusted-proxies`에 있는 프록시가 붙인 부분만 믿습니다(`ClientIpResolveFilter`). 게이트웨이·서비스 모두 `server.forward-headers-strategy: none`입니다.
   - 서비스는 JWT를 직접 파싱하지 않습니다.
4. `NovaFeignInterceptor`가 서비스 간 Feign 호출에도 같은 헤더를 전파합니다.
   - 서비스끼리만 쓰는 API는 `/internal/v{n}/**`에 만들고 `@Hidden`을 붙입니다. 게이트웨이(`ServiceManagementBlockFilter`, 404)와 서비스(`InternalApiInterceptor`, 403)가 밖에서 온 요청을 막습니다.
   - 내부 API의 요청·응답 record와 Feign 인터페이스는 `nova-client`에 두고 양쪽이 함께 씁니다(예: `client.account`, `client.member`). 응답의 가장 바깥 타입에는 `InternalPayload`를 붙입니다. 붙이지 않으면 HTML 특수문자가 두 번 바뀝니다. `NovaRequest`로 감싸지 않습니다.
   - auth 가 member 를 부르는 것은 활동 기록의 닉네임 검색(`MemberInternalClient`) 하나입니다. Feign 클라이언트는 MVC 설정을 거쳐 만들어지므로, 활동 기록처럼 MVC 설정이 쓰는 빈에서는 `ObjectProvider`로 받습니다.
   - 다른 서비스가 계정을 바꿀 때는 `AccountInternalClient`를 씁니다. 자기 DB 저장을 끝낸 뒤 트랜잭션의 마지막에 부르고, 실패하면 예외를 잡지 않아 함께 취소되게 합니다.
5. `/v1/admin/**`는 `NovaAdminAccessInterceptor`가 검사합니다.
   - 사용자 정보가 없으면 401입니다.
   - 매니저 이상(SYSTEM·ADMIN·MANAGER)이 아니면 403입니다. 단, 분석가는 통계 조회(`GET /v1/admin/statistics/**`)를 할 수 있습니다. 통계 API는 이 주소 아래에 만들고, 개인을 알 수 있는 값은 넣지 않습니다. 권한은 최고관리자 `SYSTEM` > 관리자 `ADMIN` > 매니저 `MANAGER` > 분석가 `ANALYST` 4단계입니다.
   - 더 높은 권한이 필요한 기능은 서비스에서 `AdminPermissions`(nova-security)로 검사합니다. 관리자 계정·활동 기록은 최고관리자만 씁니다.

- 관리자 API(`/v1/admin/**`)의 메서드에는 `@AdminActivity(code, name)`(nova-security)를 붙입니다. 요청이 끝나면 활동 기록이 자동으로 남습니다.
  - 기록 표와 조회 API는 auth에만 있습니다. 다른 서비스는 Outbox로 auth에 보냅니다. 새 서비스에 관리자 API를 만들면 `tb_outbox_event` 표를 추가하고 `nova.kafka.outbox.enabled: true`를 켭니다. 켜지 않으면 기록이 남지 않습니다.
  - 바꾸기 전/후 값은 서비스 코드에서 `AdminActivityContext.change`로 남깁니다. 비밀번호·연락처는 넣지 않습니다.

- 로그인 없이 쓰는 업무 API 주소(로그인·가입·공통 코드 등)는 설정 저장소 `nova-gateway-server.yml`의 `nova.security.free-paths`에서만 관리합니다. 게이트웨이 주소 기준(`/api/{서비스}/v1/...`)으로 적습니다.
  - 헬스체크·Swagger·파비콘만 코드(`SecurityConstants.SYSTEM_FREE_PATH_PATTERNS`)에서 허용합니다.
  - 목록이 비면 업무 API는 모두 로그인이 필요합니다. `/**` 앞이 `/api/{서비스}/v{n}/{자원}`보다 짧은 넓은 주소는 시작 실패입니다(`NovaGatewaySecurityProperties`).
  - 서비스에서는 로그인을 확인하지 않고 모든 주소가 같은 출처 검사를 받으므로, 서비스 코드에는 공개 주소를 적지 않습니다.
- CORS(다른 주소의 프론트 허용)는 게이트웨이에만 둡니다. 서비스는 브라우저가 직접 부르지 않으므로 CORS 설정을 넣지 않습니다.
  - 허용 주소는 설정 저장소 `nova-gateway-server*.yml`의 `nova.cors.allowed-origins`에 적습니다. 공통은 빈 목록(같은 주소만)이고, local·docker·dev는 프론트 개발 서버 `http://localhost:3000`과 관리자 사이트 `http://localhost:3001`을 허용합니다.
  - 모든 사이트(`*`)는 시작 실패입니다(`NovaCorsProperties`). 쿠키 허용(`nova.cors.allow-credentials`)은 refresh token을 쿠키로 바꿀 때만 켭니다.
- 관리 엔드포인트는 게이트웨이·서비스 모두 **관리 전용 포트**(`management.server.port`, 일반 포트 + 10000)에서만 열립니다. 이 포트로 온 요청은 검사 없이 허용하므로(`ManagementPortRequestMatcher`, `ManagementPortExchangeMatcher`) 내부망에만 열고 외부에 열지 않습니다. Prometheus는 이 포트의 `/nova/management/prometheus`를 수집합니다.
- 관리 경로(`/nova/management/**`, 관리 포트를 쓰지 않을 때): 헬스체크만 공개입니다. 게이트웨이 자신의 관리 경로는 최고관리자(SYSTEM)만 호출할 수 있고, 게이트웨이를 거쳐 서비스의 관리 경로로 가는 요청은 `ServiceManagementBlockFilter`가 막습니다. 새 라우트를 추가하면 경로를 바꾼 뒤 이 필터를 붙입니다.
- 게이트웨이 시크릿은 게이트웨이와 설정 저장소 `application.yml`에서 반드시 일치해야 합니다.
- 시크릿 설정(`nova.security.x-gateway-secret`, `nova.security.client-header-value`)에는 **기본값을 두지 않습니다.** 없으면 `SecretUtils.require`로 시작 단계에서 실패시키고, 비교는 `SecretUtils.matches`(고정 시간 비교)로 합니다.

**토큰·세션 (auth)**
- 세션은 Redis 해시 `refresh:{userUuid}`에 저장합니다.
  - 필드는 `deviceId`입니다.
  - 값은 `{userId, refreshToken, deviceId, role, userStatus, issuedAt}` JSON입니다.
- 재발급(`TokenService.reIssue`)은 **DB를 보지 않고 Redis 세션만 믿습니다.** 하루 한 번만 접속 일시를 기록합니다(`AccessRecorder`, 실패해도 재발급은 됩니다).
  - 리프레시 토큰은 요청 본문으로 받습니다.
- 계정당 최대 로그인 기기 수는 `nova.auth.jwt.max-device`(기본 5)입니다. 초과하면 `issuedAt`이 가장 오래된 세션을 지웁니다.
- ⚠️ 회원 상태(정지·탈퇴)나 권한을 바꾸는 코드는 **그 회원의 Redis 세션을 모두 삭제**해야 합니다.
  - auth 안에서는 `JwtRefreshTokenStore.deleteAll`을 호출합니다.
  - 다른 서비스는 Kafka 이벤트로 auth에 알립니다.
- 관리자 세션 조회·강제 로그아웃은 `AdminSessionController`가 담당합니다.

**채팅 신호 (웹소켓, member.socket)**
- 앱에는 `{type, roomId}` 신호만 보내고 대화 내용은 넣지 않습니다. 볼 수 있는지 확인하는 코드가 채팅 API 한 곳에만 있게 하기 위해서입니다.
- 새 신호는 서비스에서 `ChatSignal` 이벤트로 올립니다. 저장이 끝난 뒤 `ChatSignalBroker`가 Redis로 모든 서버에 전달합니다.
- 게이트웨이 라우트 `auth-chat-socket`(member로 보냄)에는 서킷 브레이커를 붙이지 않습니다(시간 제한에 끊김). 주소는 `GatewayRouteConfiguration.CHAT_SOCKET_PATH`와 `ChatSocketConfiguration.PATH`가 짝입니다.
- 로그인은 쿠키가 아닌 헤더로만 확인합니다. 그래서 이 주소만 Origin 검사를 하지 않습니다. 쿠키 로그인을 넣으면 Origin 검사를 다시 켜야 합니다.

**분산 추적**
- trace id·span id는 Micrometer Tracing(OpenTelemetry)이 만들고 표준 헤더 `traceparent`로 HTTP·Feign·Kafka에 전달합니다. 직접 만들지 않습니다. `X-Trace-Id`는 응답 확인용이며 클라이언트가 보낸 값은 쓰지 않습니다.
- 서블릿 필터 순서에서 `MDC_CLEAR_FILTER + 1`은 Spring의 추적 시작 필터 자리입니다. MDC를 지우는 필터는 그보다 앞, 추적 번호를 읽는 필터는 그보다 뒤에 둡니다.
- `KafkaTemplate`이나 리스너 팩토리를 직접 등록하면 `observationEnabled`를 켭니다. 새 스레드 풀에는 `TaskDecorator` 빈(`MdcTaskDecorator`)을 붙입니다.

**Kafka 이벤트 (`nova-messaging`)**
- 구독에 실패하면 1초 → 2초 → 4초 간격으로 재시도하고(`nova.kafka.retry.*`), 끝내 실패하면 `원래토픽-dlt`에 보관합니다(`novaKafkaErrorHandler`).
- 리스너에서 예외를 삼키지 않습니다. 예외가 밖으로 나와야 재시도·DLT가 동작합니다. 재시도로 두 번 실행돼도 괜찮게 만듭니다.
- 이벤트 record의 필드에는 인터페이스 타입을 쓰지 않습니다(받는 쪽에서 JSON을 되돌릴 수 없음).

**요청·문서**
- 요청 DTO는 `NovaRequest<T>(header, body)` 형태입니다. `body`만 필수이고 `header`는 선택이며 서버가 읽지 않습니다.
- 기기 정보는 HTTP 헤더로만 받습니다(`X-Device-Id`, `X-Device-Type`, `X-App-Version`). 로그인은 `X-Device-Id`가 필수입니다.
- `X-Nova-Secret`(`CustomHeaderFilter`)은 앱 구분용 이름표입니다. 앱에 들어가는 값이라 보안 장치로 쓰지 않습니다.
- Swagger는 게이트웨이에서 통합 제공합니다(`SwaggerServiceResolver`, `SwaggerConfigController`).
  - local·dev에서 `nova.swagger.enabled=true`일 때만 켜집니다. prod·staging은 `SwaggerGuardEnvironmentPostProcessor`(nova-core)가 설정과 관계없이 springdoc·Swagger 라우트를 끕니다.
  - Swagger 키(`nova.swagger.header-value`)는 기본값이 없습니다. 켜 놓고 없으면 시작 실패입니다.
  - 화면 설정(`springdoc.*`)은 설정 값으로 둡니다(게이트웨이 `application.yml`, nova-web `swagger-defaults.properties`). `@ConfigurationProperties` 객체를 `@Bean`에서 setter로 채우면 Bus refresh 때 값이 초기화됩니다.
  - 게이트웨이의 Swagger 문서 라우트(`*-api-docs`)는 `/nova-xxx-service/v3/api-docs`만 받고, `X-Nova-Secret` 검사를 건너뜁니다.
  - 컨트롤러에는 `@Tag`(묶음 이름), API 메서드마다 `@Operation`(요약), 경로 값·쿼리 값·헤더마다 `@Parameter`(설명)를 한국어로 답니다. 요청·응답 DTO 필드에는 `@Schema`(설명·예시 값)를 답니다. 문서에 내보내지 않을 API는 `@Hidden`을 붙입니다.
  - 각 서비스의 `SwaggerAnnotationTest`가 `SwaggerAnnotationVerifier`(nova-web)로 빠진 어노테이션을 잡아냅니다. 새 서비스를 만들면 이 테스트도 함께 둡니다.

## 8. 코드 컨벤션 (`nova-naming-convention.md`)

- **패키지:** 기본 패키지는 `com.nova.anonymousplanet.<service>`입니다.
  - 컨벤션 문서는 헥사고날 구조를 설명하지만, 실제로는 계층별로 구성합니다.
  - 계층: `controller/v1`, `dto/v1/command`, `service`, `repository`, `entity`, `exception`, `messaging/{producer,consumer}`, `configuration`
- **접미사:**
  - 엔티티는 `*Entity`, DTO는 `*Dto`입니다.
  - 열거형은 `*Code`이고 `BaseEnum`을 구현합니다. 저장·요청·응답에는 모두 코드 값(`getCode`)을 씁니다(응답은 `BaseEnum`의 `@JsonValue`, 요청은 각 Enum의 `@JsonCreator fromCode`).
  - DB 변환기(`BaseEnumConverter` 상속, `autoApply`): 공통 Enum은 `CommonConverters`(nova-persistence), 예시 Enum은 `SampleConverters`(nova-sample)에 모읍니다. 서비스 전용 Enum은 그 Enum 안에 static 클래스로 둡니다.
  - 공통 Enum(`nova-core`)에는 여러 서비스가 함께 쓰는 코드만 둡니다. 한 서비스만 쓰는 코드는 그 서비스의 `constant` 패키지에 둡니다.
  - 유틸 클래스는 복수형으로 짓습니다(`EnumUtils`).
- **객체 생성과 역할:**
  - 생성자보다 `@Builder`를 우선합니다.
  - VO는 도메인 내부 표현용, DTO는 계층 간 전달용입니다.
  - CUD는 Command, 조회는 Query로 구분합니다.
- **API 주소:**
  - 모양은 `/api/{서비스}/v{버전}/{자원}`입니다. 게이트웨이가 `/api/{서비스}`를 떼고 서비스에는 `/v1/{자원}`으로 보냅니다. 버전은 서비스마다 따로 올립니다.
  - 자원은 소문자 복수 명사, 여러 단어는 `-`로 잇습니다(`codes`, `login-histories`).
  - 동작은 HTTP 메서드로 나타냅니다(GET 조회, POST 생성, PUT·PATCH 수정, DELETE 삭제). 메서드로 나타내기 어려운 동작만 맨 끝에 동사를 붙여 POST로 씁니다(`/sessions/logout`).
  - 관리자 API는 `/v1/admin/**`입니다(`NovaAdminAccessInterceptor`가 권한 검사).
  - 로그인·로그아웃·재발급 같은 인증 동작은 예외로 동사 주소를 씁니다(`/v1/login`, `/v1/token/refresh`).
  - 공개 여부를 주소에 넣지 않습니다(`/public/` 금지). 로그인 없이 쓰는 주소는 게이트웨이 설정 `nova.security.free-paths`에 등록합니다.
- **조회 조건:** 쿼리 값과 첨부 파일은 `@RequestParam`·`@RequestPart`로 하나씩 받지 않고 그 도메인 `*Dto` 안의 record로 묶어 받습니다: `@ParameterObject @ModelAttribute @Valid NoticeDto.SearchRequest request`(파일이 있는 요청은 `@ParameterObject` 없이).
  - 기본값은 record의 생성자에서 넣고, 항목마다 `@Schema`를 답니다.
  - 주소 값(`@PathVariable`)은 DTO로 묶지 않습니다. `/7?noticeId=5`처럼 쿼리 값이 주소 값을 덮어씁니다. 헤더(`X-Device-Id`)와 `@CurrentUserId`도 그대로 받습니다.
- **요청 검증:** 요청 DTO의 문자열에는 `@Size(max = …)`를 붙입니다. 한도는 DB 칸보다 작게 잡아, 긴 값이 DB 오류(500) 대신 400이 되게 합니다. 경로 값(`@PathVariable`)과 헤더도 같습니다.
  - 검증 문구는 직접 쓰지 않고 키로 적습니다: `@NotBlank(message = "{violation.email.required}")`. 문구는 서비스의 `errors_<언어>.properties` 4개(ko 포함)에 둡니다. `{max}`처럼 어노테이션 값을 넣을 수 있습니다.
  - 자주 쓰는 규칙은 nova-core의 재사용 어노테이션을 씁니다: `@Password`(비밀번호 규칙), `@PhoneNumber`(휴대폰 번호), `@AgreedYes`(필수 동의 Y). null은 통과하므로 필수 여부는 `@NotBlank`·`@NotNull`을 함께 붙입니다.
  - 각 서비스의 `ValidationMessageTest`가 `ValidationMessageVerifier`(nova-web)로 직접 쓴 문구와 빠진 번역을 잡아냅니다. 새 서비스를 만들면 이 테스트도 함께 둡니다.
  - 암호화해서 저장하는 칸은 평문보다 약 1.4배 + 40자 길어지므로 칸을 넉넉히 잡습니다(예: `tb_user_privacy` 512자).
- **package-info:** 각 패키지에 이모지로 시작하는 짧은 Javadoc 설명을 담은 `package-info.java`를 둡니다.
