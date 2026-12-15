# nova-client

서비스 간 호출(OpenFeign)의 **기본값을 안전하게 맞춰 주는 라이브러리**입니다.

## 제공하는 것

| 클래스 | 설명 |
|---|---|
| `NovaFeignAutoConfiguration` | Feign 기본 타임아웃·재시도·로그·오류 변환을 등록 |
| `IdempotentOnlyRetryer` | **조회(GET·HEAD·OPTIONS)만 재시도**합니다. POST 등은 중복 처리 위험이 있어 재시도하지 않습니다. |
| `NovaErrorDecoder` | 상대 서비스의 Nova 표준 오류 응답을 `RemoteServiceException`으로 바꿔 상태·코드·메시지를 그대로 전달 |
| `NovaClientProperties` | `nova.client.*` 설정 |

> 사용자 헤더(id·role·trace id 등)를 Feign 호출에 붙이는 인터셉터는 `nova-security`의 `NovaFeignInterceptor`가 담당합니다.
> 분산 추적용 표준 헤더 `traceparent`는 `feign-micrometer`가 붙입니다.

## 자동 등록되는 빈

| auto-configuration | 켜지는 조건 | 등록하는 빈 |
|---|---|---|
| `NovaFeignAutoConfiguration` | Feign이 classpath에 있을 때 | `Request.Options`, `Retryer`, `Logger.Level`, `ErrorDecoder` |

- 모든 Feign 클라이언트에 공통 적용됩니다. 서비스가 같은 타입의 빈을 등록하면 그것을 씁니다.
- 특정 클라이언트만 다르게 하려면 `spring.cloud.openfeign.client.config.<이름>.*` 설정을 쓰면 됩니다(이 설정이 우선).

## 설정

| 키 | 기본값 | 설명 |
|---|---|---|
| `nova.client.connect-timeout` | `5s` | 연결 타임아웃 |
| `nova.client.read-timeout` | `10s` | 응답 대기 타임아웃 |
| `nova.client.logger-level` | `BASIC` | Feign 로그 수준 (`NONE`, `BASIC`, `HEADERS`, `FULL`) |
| `nova.client.retry.enabled` | `true` | 조회 요청 재시도 여부 |
| `nova.client.retry.max-attempts` | `3` | 최대 시도 횟수 (첫 호출 포함, 1 이하면 재시도 안 함) |
| `nova.client.retry.period` | `100ms` | 첫 재시도 대기 시간 |
| `nova.client.retry.max-period` | `1s` | 최대 재시도 대기 시간 |

## 테스트

`src/test/java/.../client/` — 재시도 규칙(`IdempotentOnlyRetryerTest`), auto-configuration, 느린 서버를 띄운 통합 테스트
