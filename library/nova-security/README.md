# nova-security

게이트웨이 뒤에 있는 **하위 서비스의 보안** 라이브러리입니다(서블릿 앱 전용).
서비스는 JWT를 직접 파싱하지 않고, 게이트웨이가 검증한 뒤 넘겨 준 사용자 헤더를 믿습니다.

## 요청이 처리되는 순서

1. `NovaSecurityFilter`가 `X-Gateway-Secret` 헤더를 검사합니다. 값이 맞지 않으면 403으로 거부합니다. 로그인·공개 API도 검사하고, 헬스체크·Swagger·정적 파일(`SecurityConstants.SERVICE_IGNORED_PATH_PATTERNS`)과 관리 전용 포트(`management.server.port`)로 온 요청만 건너뜁니다(`ManagementPortRequestMatcher`). 관리 포트는 내부망에만 엽니다.
2. 사용자 헤더(id·uuid·role·status)를 읽어 `UserContext`(스레드 로컬)에 담습니다. 권한·상태는 nova-core의 `UserRoleCode`·`UserStatusCode`로 바꿉니다(권한 헤더가 없거나 모르는 값이면 가장 낮은 `USER`).
3. 믿을 수 있는 출처에서 온 요청만 허용합니다(`TrustedSourceVerifier`). 아니면 401입니다.
   - Eureka에 등록된 게이트웨이 IP (`GatewayIpProvider`)
   - Eureka에 등록된 서비스 IP + `X-Service-Name` 헤더 (`DiscoveryIpProvider`, 서비스 간 호출)
   - 설정 `nova.security.allowed-ips`의 IP·CIDR (local·dev 직접 호출용)
4. `/v1/admin/**`는 `NovaAdminAccessInterceptor`가 매니저 이상(SYSTEM·ADMIN·MANAGER)인지 확인합니다. 사용자 정보가 없으면 401, 권한이 없으면 403입니다.
   - `/internal/**`는 `InternalApiInterceptor`가 다른 서비스가 직접 부른 요청인지(`X-Service-Name`) 확인합니다. 게이트웨이가 넘겼거나 이름이 없으면 403입니다.
5. 서비스가 다른 서비스를 Feign으로 부르면 `NovaFeignInterceptor`가 같은 헤더(시크릿, 사용자, trace id, IP, 언어)를 자동으로 붙입니다.

## 제공하는 것

| 분류 | 클래스 | 설명 |
|---|---|---|
| 공통 보안 설정 | `NovaSecurityConfigurer` | 서비스의 `SecurityFilterChain`에 공통 설정(CSRF·세션 끄기, 필터, 예외 처리기, IP 검사)을 적용 |
| 사용자 정보 | `UserContext`, `UserInfo` | 현재 요청의 사용자 (`UserContext.getUserId()`). 권한·상태 타입은 nova-core의 `UserRoleCode`·`UserStatusCode` |
| | `@CurrentUserId`, `@CurrentUserUserInfo` | 컨트롤러 파라미터로 사용자 id·정보 받기 |
| 관리자 권한 | `AdminPermissions` | 매니저보다 높은 권한 검사 (`requireAdmin`, `requireSuperAdmin`). 모자라면 403 |
| 관리자 활동 기록 | `@AdminActivity`, `AdminActivityContext` | 관리자 API의 이름표와 바꾸기 전/후 값 ([사용법](#관리자-활동-기록)) |
| 예외 처리 | `NovaAuthenticationEntryPoint`, `NovaAccessDeniedHandler` | 401·403을 Nova 표준 오류 응답으로 |
| XSS | `xssObjectMapper` (`JsonMapper`) | MVC JSON 응답의 HTML 특수문자를 이스케이프. 타입으로는 주입되지 않습니다(이름으로만) |
| | `InternalPayload` (nova-core) | 서비스끼리만 주고받는 응답 record에 붙이면 이스케이프하지 않고 보냄 |
| | `rawObjectMapper` (`@XssRaw`, `JsonMapper`) | 이스케이프하지 않는 원본 매퍼 |
| | `PlainTextSerializer` (빈 아님) | 화면이 글자로만 보여 주는 필드에 `@JsonSerialize(using = PlainTextSerializer.class)`로 붙이면 `&`, `<` 등을 바꾸지 않고 보냄 (예: 팝업·배너 제목, 링크) |

- Feign 등 **클라이언트 쪽 변환**은 Boot 기본 `JsonMapper`를 써서 원본 그대로 주고받습니다. 예전의 `InternalFeignConfiguration`은 필요 없어져 삭제했습니다.

## 자동 등록되는 빈

| auto-configuration | 켜지는 조건 | 등록하는 빈 |
|---|---|---|
| `NovaSecurityAutoConfiguration` | 서블릿 앱 | `NovaSecurityFilter`, `NovaSecurityConfigurer`, `ManagementPortRequestMatcher`, `GatewayIpProvider`, `DiscoveryIpProvider`, `TrustedSourceVerifier`, 401·403 처리기, `NovaFeignInterceptor`, 사용자 파라미터 리졸버, 관리자·내부 API 인터셉터 |
| `NovaAdminActivityAutoConfiguration` | 서블릿 앱이고, `AdminActivityRecorder` 빈이 있거나 Outbox(`nova.kafka.outbox.enabled`)를 켰을 때 | `OutboxAdminActivityRecorder`(직접 등록한 기록기가 없을 때), `AdminActivityBodyAdvice`, 활동 기록 인터셉터 |
| `XssAutoConfiguration` | 항상 (Boot Jackson 설정 이후) | `xssObjectMapper`, `rawObjectMapper` |
| `XssWebMvcAutoConfiguration` | 서블릿 앱 | 서버 응답용 JSON 컨버터만 `xssObjectMapper`로 교체(`ServerHttpMessageConvertersCustomizer`) |

- 서비스가 같은 타입의 빈을 등록하면 그것을 씁니다.

## 관리자 활동 기록

관리자가 한 일을 auth의 `tb_admin_activity_log`에 모읍니다.

1. 관리자 API 메서드에 `@AdminActivity(code = "CODE_UPDATE", name = "공통 코드 수정")`을 붙입니다. 빠뜨리면 메서드 이름으로 남습니다.
2. 바꾼 값이 있으면 서비스 코드에서 `AdminActivityContext.change("순서", "1", "2")`를 부릅니다. 비밀번호·연락처는 넣지 않습니다.
3. 요청이 끝나면 인터셉터가 결과(거절된 요청 포함)를 남깁니다.
   - auth: DB에 바로 저장합니다.
   - 다른 서비스: 자기 DB의 `tb_outbox_event`에 저장하고, Kafka 토픽 `nova.admin.activity.v1`로 auth에 보냅니다. Kafka가 꺼져 있어도 사라지지 않습니다.

새 서비스에서 쓰려면 nova-messaging의 [Outbox](../nova-messaging/README.md#발행-보장-outbox)를 켭니다. 켜지 않으면 기록이 남지 않습니다.

## 설정

| 키 | 설명 |
|---|---|
| `nova.security.x-gateway-secret` | 게이트웨이와 맞춰야 하는 시크릿. 설정 저장소의 공통 `application.yml`에서 관리합니다. |
| `nova.security.allowed-ips` | 게이트웨이를 거치지 않고 서비스 포트로 직접 호출해도 되는 IP·CIDR 목록(예: `127.0.0.1`, `::1`, `10.0.0.0/24`). **local·dev에서만** 적습니다. 비어 있으면(기본값) 게이트웨이와 Eureka 서비스만 허용합니다. 잘못된 표기는 시작 단계에서 실패합니다. |

## 사용 예

```java
@Configuration
@RequiredArgsConstructor
public class SecurityConfiguration {

    private final NovaSecurityConfigurer novaConfigurer;

    // 로그인 없이 열 경로 (게이트웨이에도 같은 경로 등록 필요). 서비스에서는 시크릿·출처 검사는 그대로 받는다.
    private static final String[] SERVICE_FREE_PATHS = {"/v1/signup", "/v1/login"};

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return novaConfigurer.applyCommonConfig(http, SERVICE_FREE_PATHS).build();
    }
}

// 컨트롤러에서 현재 사용자 id 받기
@GetMapping("/v1/me")
public NovaResponse<MeDto> me(@CurrentUserId Long userId) { ... }
```

## 테스트

`src/test/java/.../security/` — `filter/NovaSecurityFilterTest`(헤더 → UserContext), `NovaFeignInterceptorTest`, `NovaAdminAccessInterceptorTest`, `configuration/*AutoConfigurationTest`(활동 기록은 `NovaAdminActivityAutoConfigurationTest`), `matcher/ManagementPortSecurityIntegrationTest`(실제 서버로 관리 포트 확인)
