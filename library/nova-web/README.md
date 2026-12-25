# nova-web

서블릿(MVC) 서비스의 **공통 웹 설정** 라이브러리입니다. 예외 응답 형식, 언어(i18n), 비동기 실행, 서비스 Swagger를 맞춰 줍니다.
`spring-boot-starter-webmvc`, `validation`, `springdoc`을 함께 가져옵니다(`api`).

## 제공하는 것

| 클래스 | 설명 |
|---|---|
| `RestBaseExceptionHandler` | 공통 예외 처리. 각 서비스는 이 클래스를 **상속한 `@RestControllerAdvice`** 를 둡니다. |
| `ViolationConverter` | 검증 오류를 `NovaErrorResponse.Violation` 목록으로 변환 (입력값은 담지 않음) |
| `AsyncBaseExceptionHandler` | `@Async` 메서드에서 난 예외를 로그로 남김 |
| `NovaLocaleResolver` | 언어 결정: `Accept-Language`에서 지원 언어(ko·en·ja·zh) 하나, 없으면 한국어. 게이트웨이와 같은 규칙 |
| `ErrorMessageResolver` | 오류 응답 메시지를 요청 언어로 고름 (메시지 파일에 없으면 ErrorCode의 한국어 메시지) |
| `StringToEnumConverterFactory` | 쿼리 파라미터·경로 변수를 `BaseEnum` 코드 값으로 Enum에 바꿈 (`?gender=M`) |
| `SwaggerKeyFilter` | Swagger 문서 요청에 키 헤더 검사 |
| `SwaggerAnnotationVerifier` | 컨트롤러의 Swagger 어노테이션(`@Tag`·`@Operation`·`@Parameter`, 조회 조건 DTO의 `@Schema`) 누락 검사. 각 서비스의 `SwaggerAnnotationTest`에서 사용 |
| `ValidationMessageVerifier` | 요청 검증 문구 검사. 문구를 직접 쓰지 않고 키(`{violation.<필드>.<규칙>}`)로 적었는지, 키가 4개 언어 파일(errors_ko·en·ja·zh)에 모두 있는지 확인. 각 서비스의 `ValidationMessageTest`에서 사용 |

### 예외 처리 규칙

| 상황 | 상태 | 로그 |
|---|---|---|
| `NovaApplicationException` | ErrorCode의 상태 | 5xx는 ERROR + 스택, 4xx는 WARN |
| 요청 검증 실패 (`@Valid`, 파라미터 제약, 누락, 타입 오류, JSON 오류) | 400 | WARN |
| 없는 경로 / 지원하지 않는 메서드 / 형식 / 업로드 크기 | 404 / 405 / 415 / 413 | WARN |
| 그 외 예외 | 500 | ERROR + 스택 |

로그 형식: `[코드 상수명] 로그 메시지 context={...} (exception=클래스명)`

### 다국어 메시지

오류 응답의 `message`는 요청 언어로 나갑니다. 언어는 `Accept-Language`에서 지원 언어 **ko(기본)·en·ja·zh(간체)** 중 하나를 고릅니다(`NovaLocales`, 게이트웨이와 같은 규칙).

**파일 구성** (`src/main/resources/i18n/`)

| 파일 | 내용 | 키 |
|---|---|---|
| `errors_<언어>.properties` | 오류 응답 메시지 | `error.<오류 코드>`, `violation.<종류>` |
| `messages_<언어>.properties` | 오류가 아닌 일반 메시지 (안내 문구, 알림 제목, 공통 코드 이름 등) | `msg.<영역>.<이름>`, `code.<종류>.<상수 이름>`(nova-system-service) |

**찾는 순서**

| 순서 | 위치 | 용도 |
|---|---|---|
| 1 | 서비스의 `i18n/errors_<언어>`, `i18n/messages_<언어>` | 서비스 코드(예: `AUTH-401-01`), 공통 문구 덮어쓰기 |
| 2 | nova-core의 `i18n/nova/errors_<언어>`, `i18n/nova/messages_<언어>` | 공통 오류(`COMMON-*`), 입력값 오류 문구 |
| 3 | 없으면 | ErrorCode의 한국어 메시지 |

```properties
# services/nova-auth-service/src/main/resources/i18n/errors_en.properties
error.AUTH-404-01=The member does not exist.
```

- **한국어 오류 메시지의 원본은 ErrorCode enum**입니다. `errors_ko`에는 쓰지 않습니다(두 곳을 함께 고치지 않도록).
- 메시지의 `{}` 자리에는 ErrorCode와 **같은 순서로** 값이 들어갑니다.
- 지원하지 않는 언어(예: 프랑스어)는 서버 OS 언어로 넘어가지 않고 한국어 기본 메시지를 씁니다.
- `userMessage(...)`로 직접 지정한 문구와 원격 서비스 오류(Feign)의 메시지는 그대로 전달합니다.
- ErrorCode를 추가·변경하면 `errors_en·ja·zh`도 고쳐야 합니다. 각 서비스의 `*ErrorCodeTest`가 `ErrorMessageFileVerifier`로 빠진 번역을 잡아냅니다.
- 게이트웨이(WebFlux)는 nova-web을 쓰지 않아 `GatewayErrorMessages`가 같은 규칙으로 `GATEWAY-*`와 공통 오류를 번역합니다.

## 자동 등록되는 빈

| auto-configuration | 켜지는 조건 | 등록하는 빈 |
|---|---|---|
| `NovaWebMvcAutoConfiguration` | 서블릿 앱 | String → `BaseEnum` 변환기 |
| `NovaLocaleAutoConfiguration` | 서블릿 앱 (Boot 기본보다 먼저) | `localeResolver`, `messageSource` |
| `NovaAsyncAutoConfiguration` | 항상 (`@EnableAsync`) | `taskExecutor`(core 10 / max 50 / queue 100, `TaskDecorator` 빈이 있으면 적용), `AsyncConfigurer` |
| `NovaSwaggerAutoConfiguration` | 서블릿 앱 + `local`·`dev` 프로필 + `nova.swagger.enabled=true` | `SwaggerKeyFilter`, `OpenAPI` 등 |

- 서비스가 같은 이름(또는 타입)의 빈을 등록하면 그것을 씁니다.

## 설정

| 키 | 기본값 | 설명 |
|---|---|---|
| `nova.swagger.enabled` | `false` | 서비스 Swagger 사용 여부 (local·dev에서만 동작. prod·staging은 `SwaggerGuardEnvironmentPostProcessor`가 항상 끔) |
| `nova.swagger.header-name` | `X-Nova-Swagger-Key` | Swagger 문서 요청에 필요한 키 헤더 이름 |
| `nova.swagger.header-value` | 없음 (필수) | 키 값 (설정 저장소에서 관리). Swagger를 켜고 값이 없으면 시작 실패 |

## 사용 예

```java
@RestControllerAdvice
public class RestExceptionHandler extends RestBaseExceptionHandler {
    // 서비스 전용 예외 처리가 필요하면 여기에 추가
}
```

## 테스트

`src/test/java/.../web/` — `RestBaseExceptionHandlerTest`(MockMvc), `RestBaseExceptionHandlerI18nTest`(언어별 메시지), `ViolationConverterTest`, `configuration/NovaWebAutoConfigurationTest`
