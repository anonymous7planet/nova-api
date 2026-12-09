# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 개요

Nova는 **Anonymous Planet** 프로젝트(친구 찾기 / 맞선 매칭 서비스)의 백엔드입니다. 기획·화면 명세는 `docs/`에 있습니다. Spring Cloud 기반 MSA 구조이며 Java 21, Spring Boot 3.4.4, Spring Cloud 2024.0.1, Gradle(Groovy DSL) 멀티 프로젝트로 구성됩니다.

`README.md`는 일부 내용이 오래되었습니다. 지금은 없는 `common/nova-common` 모듈과 `infrastructure/` 폴더를 설명하고 있으므로, 실제 구조는 `settings.gradle`과 디렉토리 트리를 기준으로 판단하세요.

## 빌드 및 실행

이 디렉토리에서 Gradle Wrapper를 사용합니다(Bash는 `./gradlew`, PowerShell은 `.\gradlew.bat`). 프로젝트는 폴더를 포함한 전체 경로로 지정해야 합니다(`:nova-auth-service`는 동작하지 않고 `:services:nova-auth-service`, `:infra:nova-gateway-server`, `:library:nova-core` 형태).

```
./gradlew build                                            # 전체 모듈
./gradlew :services:nova-auth-service:compileJava          # 컴파일만 확인
./gradlew :services:nova-auth-service:bootJar              # 서비스 하나의 jar
./gradlew :services:nova-auth-service:bootRun --args='--spring.profiles.active=local'
./gradlew :services:nova-auth-service:test --tests 'com.nova.anonymousplanet.auth.SomeTest'
```

테스트는 JUnit 5(루트 `build.gradle`의 `useJUnitPlatform()`)로 실행합니다. 각 모듈의 ErrorCode enum은 `ErrorCodeVerifier`로 규칙을 검사하는 테스트(`*ErrorCodeTest`)를 두고, 예외·Feign 디코더(nova-core)와 공통 예외 핸들러(nova-web, MockMvc standalone) 테스트가 있습니다.

Docker:
- **로컬 개발**: `docker/local/docker-compose.yml`로 MySQL·Redis·Kafka(KRaft)를 띄우고 서비스는 IntelliJ에서 `local` 프로필로 실행합니다. 계정·포트는 `docker/local/.env`(git 제외, `.env.example` 참고). 선택 프로필: `tools`(Kafka UI), `cloud`(config/discovery 서버 컨테이너). 사용법은 `docker/local/README.md`.
- **전체 실행**: 루트 `docker-compose.yml`. 각 모듈 `Dockerfile`은 `build/libs/`의 **미리 빌드된** jar를 복사하므로 먼저 `bootJar`를 실행해야 합니다. 환경 파일은 `env/.env.${TARGET_ENV:-docker}`(`env/.env.docker.example` 참고)이며, 컨테이너의 spring 프로필(`docker`)과 인프라 주소는 compose의 `environment`가 덮어씁니다.
- MySQL 초기화는 `docker/mysql/init/01-create-databases.sh`가 환경 변수(`*_DB_USER`, `*_DB_PASSWORD`)로 서비스별 DB·계정을 만듭니다. 비밀번호를 저장소에 두지 않습니다.
- Kafka 리스너는 두 개입니다: 호스트용 `localhost:9092`, 컨테이너용 `nova-kafka:29092`.

## 기동 순서와 설정

기동 의존 순서: **config-server(8888) → discovery-server(8761) → system(9000) → notification(9001) → auth(9002) → gateway(8080)**. Spring Cloud Bus 때문에 모든 서비스에 Kafka가 필요합니다.

- 각 서비스의 `application.yml`은 `spring.config.import: optional:configserver:...`만 가진 최소 설정입니다. **실제 설정은 모두 형제 Git 저장소 `../nova-api-config`에 있습니다.** `nova-config-server`가 GitHub에서 이를 제공하며(`default-label: main`, 인증은 `GITHUB_USERNAME`/`GITHUB_TOKEN`), 서비스 설정을 바꿀 때는 이 저장소가 아니라 그쪽을 수정해야 합니다.
- `nova-api-config`에서 서비스마다 `<name>.yml`, `<name>-{local,dev,staging,prod,docker}.yml`, `<name>-variable.yml` 파일이 있습니다. `-variable.yml`은 `local-variable` 같은 `*-variable` 프로필로 업로드 경로 등을 정의합니다. 최상위 `application.yml`은 모든 서비스가 공유합니다(예: `nova.security.x-gateway-secret`).
- 설정 갱신은 Kafka 위의 Spring Cloud Bus로 전파됩니다(`/monitor`, `/nova/management` 하위의 `busrefresh`).
- 프로퍼티 값은 Jasypt로 암호화되어 있을 수 있습니다(`nova-core`가 `jasypt-spring-boot-starter`를 `api`로 노출).

## 모듈 구조

- `infra/` — `nova-config-server`, `nova-discovery-server`(Eureka, Basic 인증 적용), `nova-gateway-server`(Spring Cloud Gateway, **WebFlux/리액티브**).
- `services/` — `nova-auth-service`, `nova-user-service`, `nova-system-service`, `nova-notification-service`(Servlet/MVC). `nova-user-service`는 auth를 복제한 초기 골격이라 아직 auth와 같은 포트와 DB 이름을 사용합니다.
- `library/` — 공유 jar(`java-library`, Boot 플러그인 없음): `nova-core`(상수, 예외, 헤더 키를 정의한 `LogContextCode`, i18n 메시지), `nova-web`, `nova-security`, `nova-persistence`(JPA + OpenFeign QueryDSL 7.0, MySQL), `nova-messaging`(Kafka producer/consumer, 토픽), `nova-logging`(MDC, AOP, 프로필별 logback 설정), `nova-client`(Feign 클라이언트).

루트 `build.gradle`은 모든 `:infra`, `:services` 프로젝트에 Boot 플러그인을 적용하고, library가 아닌 모듈에는 `common-dependencies.gradle`을 적용하며, BOM 버전을 고정합니다. 모든 서비스는 7개 라이브러리 전부에 의존합니다.

## 공통 아키텍처

- **라이브러리 빈은 자동 설정(auto-configuration)이 아니라 컴포넌트 스캔으로 등록됩니다.** 각 `*Application` 클래스가 `@ComponentScan("com.nova.anonymousplanet")`과 `@EntityScan("com.nova.anonymousplanet")`을 선언하므로, 이 패키지 아래 라이브러리 코드는 모든 서비스에서 활성화됩니다. 라이브러리 코드는 `com.nova.anonymousplanet.<lib>` 아래에 두고, 리액티브 게이트웨이가 가져가는 코드(게이트웨이는 `nova-core`에만 의존)에는 서블릿 전용 코드를 넣지 마세요.
- **인증은 게이트웨이에서만 처리합니다.** 게이트웨이가 JWT를 검증하고(`JwtAuthenticationGatewayFilter`, `JwtTokenProvider`, 리프레시 토큰은 Redis에 저장), `UserHeaderFilter`가 사용자 정보를 헤더로 전달합니다(user id/uuid/role/status, trace id, 클라이언트 IP, locale; 헤더 키는 `LogContextCode`에 정의). 이때 공유 게이트웨이 시크릿도 함께 보냅니다.
- 하위 서비스에서는 `nova-security`의 `NovaSecurityFilter`가 올바른 `X-Gateway-Secret`이 없는 요청을 거부하고(설정된 free path 제외) 스레드 로컬 `UserContext`를 채웁니다. `NovaFeignInterceptor`는 서비스 간 Feign 호출에도 같은 헤더를 전파합니다. 따라서 서비스는 JWT를 직접 파싱하지 않으며, 게이트웨이 시크릿은 게이트웨이와 설정 저장소의 공유 `application.yml` 사이에서 반드시 일치해야 합니다.
- **토큰 재발급은 DB를 보지 않고 Redis 세션만 믿습니다.** auth의 `TokenService.reIssue`는 Redis(`refresh:{userUuid}` 해시, 필드는 deviceId)에 저장된 userId/role/status로 새 토큰을 만듭니다. 그러므로 회원 상태(정지·탈퇴 등)나 권한을 바꾸는 코드는 **반드시 그 회원의 Redis 세션을 모두 삭제**해야 합니다(auth 내부는 `JwtRefreshTokenStore.deleteAll`, 다른 서비스는 Kafka 이벤트로 auth에 알림). 세션이 없으면 재발급은 401이 되고, 재로그인 시 `login()`이 DB 상태를 검사합니다.
- 모든 서비스의 Swagger는 게이트웨이에서 통합 제공됩니다(`SwaggerServiceResolver`, `SwaggerConfigController`).

## 컨벤션 (`nova-naming-convention.md` 기준)

- 기본 패키지는 `com.nova.anonymousplanet.<service>`입니다. 컨벤션 문서는 헥사고날 구조(domain/application/interfaces/infrastructure)를 설명하지만, 실제 서비스는 계층별로 구성되어 있습니다(`controller/v1`, `dto/v1/command`, `service`, `repository`, `entity`, `exception`, `messaging/{producer,consumer}`, `configuration`).
- 접미사: 엔티티 `*Entity`, DTO `*Dto`, 열거형 `*Code`(각 Enum 내부에 static JPA `AttributeConverter`를 정의, 예: `MemberStatusCodeConverter`), 유틸 클래스는 복수형(`EnumUtils`).
- 생성자보다 `@Builder`를 우선합니다. VO는 도메인 내부 표현용, DTO는 계층 간 전달용입니다. CUD는 Command, 조회는 Query로 구분합니다.
- 각 패키지에는 이모지로 시작하는 짧은 Javadoc 설명을 담은 `package-info.java`를 둡니다.
- 코드 주석과 문서는 한국어로 작성합니다. 기존 파일을 수정할 때도 이를 따르세요.
