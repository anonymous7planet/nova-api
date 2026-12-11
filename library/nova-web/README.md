# nova-web

서블릿(MVC) 서비스의 **공통 웹 설정** 라이브러리입니다. 예외 응답 형식, 언어(i18n), 비동기 실행, 서비스 Swagger를 맞춰 줍니다.
`spring-boot-starter-web`, `validation`, `springdoc`을 함께 가져옵니다(`api`).

## 제공하는 것

| 클래스 | 설명 |
|---|---|
| `RestBaseExceptionHandler` | 공통 예외 처리. 각 서비스는 이 클래스를 **상속한 `@RestControllerAdvice`** 를 둡니다. |
| `ViolationConverter` | 검증 오류를 `NovaErrorResponse.Violation` 목록으로 변환 (입력값은 담지 않음) |
| `AsyncBaseExceptionHandler` | `@Async` 메서드에서 난 예외를 로그로 남김 |
| `NovaLocaleResolver` | 언어 결정: `N-Lang` 헤더 → `Accept-Language` → 기본(한국어) |
| `StringToEnumConverterFactory` | 쿼리 파라미터·경로 변수를 `BaseEnum` 코드 값으로 Enum에 바꿈 (`?gender=M`) |
| `SwaggerKeyFilter` | Swagger 문서 요청에 키 헤더 검사 |

### 예외 처리 규칙

| 상황 | 상태 | 로그 |
|---|---|---|
| `NovaApplicationException` | ErrorCode의 상태 | 5xx는 ERROR + 스택, 4xx는 WARN |
| 요청 검증 실패 (`@Valid`, 파라미터 제약, 누락, 타입 오류, JSON 오류) | 400 | WARN |
| 없는 경로 / 지원하지 않는 메서드 / 형식 / 업로드 크기 | 404 / 405 / 415 / 413 | WARN |
| 그 외 예외 | 500 | ERROR + 스택 |

로그 형식: `[코드 상수명] 로그 메시지 context={...} (exception=클래스명)`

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
| `nova.swagger.enabled` | `false` | 서비스 Swagger 사용 여부 (local·dev에서만 동작) |
| `nova.swagger.header-name` | `X-Nova-Swagger-Key` | Swagger 문서 요청에 필요한 키 헤더 이름 |
| `nova.swagger.header-value` | - | 키 값 (설정 저장소에서 관리) |

## 사용 예

```java
@RestControllerAdvice
public class RestExceptionHandler extends RestBaseExceptionHandler {
    // 서비스 전용 예외 처리가 필요하면 여기에 추가
}
```

## 테스트

`src/test/java/.../web/` — `RestBaseExceptionHandlerTest`(MockMvc), `ViolationConverterTest`, `configuration/NovaWebAutoConfigurationTest`
