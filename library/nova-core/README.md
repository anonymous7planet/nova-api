# nova-core

모든 앱(서비스·게이트웨이)이 공유하는 **가장 기본 라이브러리**입니다. 응답·예외 형식, 공통 Enum, 유틸을 담고 있습니다.

> 게이트웨이(WebFlux)도 이 모듈을 쓰므로 **서블릿·Feign 전용 코드는 넣지 않습니다.** (서블릿은 `nova-web`, Feign은 `nova-client`)

## 제공하는 것

| 분류 | 클래스 | 설명 |
|---|---|---|
| 요청·응답 | `NovaRequest<T>` | 요청 본문 형식 `{header, body}` (`body`만 필수, `header`는 선택) |
| | `NovaResponse<T>`, `NovaPagingResponse<T>`, `NovaErrorResponse` | 성공·페이지·오류 응답 형식 |
| 예외 | `NovaApplicationException` | 모든 비즈니스 예외의 부모. `ErrorCode`, 사용자 메시지, 로그 문맥을 담음 |
| | `category/*Exception` | `BadRequest`, `Unauthorized`, `Forbidden`, `NotFound`, `Conflict`, `Server` |
| 오류 코드 | `ErrorCode`, `CommonErrorCode`, `RemoteErrorCode` | 서비스별 ErrorCode enum의 기준 |
| | `ErrorCodeVerifier` | 각 서비스의 `*ErrorCodeTest`에서 코드 규칙(중복·형식) 검사 |
| | `ErrorMessageFileVerifier` | 각 서비스의 `*ErrorCodeTest`에서 번역 파일(`errors_en·ja·zh`)이 ErrorCode와 맞는지 검사 |
| Enum | `BaseEnum<T>` | DB·API에 코드 값(`getCode()`)으로 저장·전달되는 Enum의 기준. JSON 응답도 코드 값으로 나갑니다(`@JsonValue`) |
| | `GenderCode`, `YesNoCode`, `UserRoleCode` 등 | 여러 서비스가 함께 쓰는 공통 코드 Enum. 한 서비스만 쓰는 코드는 그 서비스의 `constant`에 둡니다 |
| | `BaseEnumVerifier` | 코드 Enum 형식 규칙(코드·설명 누락, 코드 중복, `fromCode`) 검사. 각 모듈의 `*CodeEnumTest`에서 사용 |
| 요청 검증 | `@Password`, `@PhoneNumber`, `@AgreedYes` | 재사용 검증 어노테이션: 비밀번호 규칙, 휴대폰 번호 형식, 필수 동의(Y). null 은 통과(필수 여부는 `@NotBlank`·`@NotNull`). 기본 문구 `violation.password.format`, `violation.phoneNumber.format`, `violation.must-agree` |
| 상수 | `LogContextCode` | 서비스 간 전달 헤더 키와 MDC 키 (`X-Trace-Id`, `X-User-Id` 등) |
| | `SecurityConstants` | 인증 없이 열리는 경로 목록 |
| | `FilterOrder` | 서블릿 필터 실행 순서 |
| 유틸 | `JsonUtils`, `EnumUtils`, `MaskingUtils`, `PathUtils`, `StringUtils`, `UUIDUtils` 등 | |
| Swagger | `SwaggerGuardEnvironmentPostProcessor` | 앱 시작 때 Swagger를 켜도 되는 환경인지 판단(local·dev + `nova.swagger.enabled=true`, prod·staging 없음). 아니면 springdoc·`nova.swagger.enabled`를 강제로 끔. `META-INF/spring.factories`로 등록 (게이트웨이·서비스 공통) |
| 언어 | `NovaLocales` | 지원 언어(ko 기본·en·ja·zh)와 `Accept-Language` → 지원 언어 결정 규칙 (게이트웨이·서비스 공통) |
| | `resources/i18n/nova/errors_<언어>.properties` | 공통 오류 메시지 번역 (키: `error.<코드>`, `violation.<종류>`). 한국어 원본은 ErrorCode |
| | `resources/i18n/nova/messages_<언어>.properties` | 공통 일반 메시지 (키: `msg.<영역>.<이름>`) |

## 자동 등록되는 빈

| auto-configuration | 켜지는 조건 | 등록하는 빈 |
|---|---|---|
| `NovaJacksonAutoConfiguration` | Jackson 3가 있을 때 | Boot 기본 `JsonMapper`에 Nova 설정(날짜 `yyyy-MM-dd HH:mm:ss`, 모르는 필드 허용)을 넣는 `novaJsonMapperBuilderCustomizer`, `JsonUtils` |
| `NovaPropertyEncryptAutoConfiguration` | `jasypt.encryptor.password`가 있을 때 | 설정 값 복호화기 `jasyptStringEncryptor` |

- 서비스가 같은 타입의 빈을 직접 등록하면 그 빈을 씁니다.

## 설정

| 키 | 기본값 | 설명 |
|---|---|---|
| `jasypt.encryptor.password` | 없음 | 있으면 `ENC(...)` 형태의 설정 값을 복호화합니다. 값은 환경 변수로만 넣습니다. |

## 사용 예

```java
// 서비스 예외 정의: 상태 코드 분류(404)에 맞는 부모를 상속하고 서비스 ErrorCode를 넘긴다
public class UserNotFoundException extends NotFoundException {
    public UserNotFoundException() {
        super(AuthErrorCode.USER_NOT_FOUND);
    }
}

// 던질 때 로그에만 남길 정보를 붙인다 (응답에는 나가지 않음, 개인정보 금지)
throw new UserNotFoundException().logContext("userId", userId);

// 컨트롤러 응답
return ResponseEntity.ok(NovaResponse.success(dto));
```

## 테스트

`src/test/java/.../core/configuration/*AutoConfigurationTest`

## 메시지 함수 자동 찾기 끄기

`StreamFunctionEnvironmentPostProcessor`가 `spring.cloud.stream.function.autodetect=false`를 기본값으로 넣습니다.
Kafka 에 연결할 함수는 `spring.cloud.function.definition`에 적은 것만 씁니다(Spring Cloud Bus 는 스스로 적습니다).
