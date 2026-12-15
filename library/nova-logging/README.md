# nova-logging

요청 하나를 여러 서비스에 걸쳐 **같은 trace id로 추적**할 수 있게 해 주는 로깅 라이브러리입니다.
MDC(로그 문맥) 필터와 환경별 logback 설정을 제공합니다.

## 제공하는 것

| 클래스 / 파일 | 설명 |
|---|---|
| `TraceAndSpanIdFilter` | 현재 trace id·span id를 응답 헤더(`X-Trace-Id`, `X-Span-Id`)에 넣습니다. 번호는 Micrometer Tracing이 표준 헤더 `traceparent`에서 이어받거나 새로 만듭니다. |
| `MdcFilter` | 요청 헤더(사용자 id, IP, 기기, 경로 등)를 MDC에 넣어 모든 로그에 자동으로 찍히게 합니다. |
| `MdcClearFilter` | 가장 바깥에서 요청 전체를 감싸고, 시작과 끝에 MDC를 비웁니다. 다른 필터가 요청 처리 뒤에 남기는 로그에도 MDC가 붙고, 스레드를 재사용해도 값이 섞이지 않습니다. |
| `MdcTaskDecorator` | 작업을 맡긴 스레드의 MDC와 현재 추적 정보를 스레드 풀 작업(`@Async` 등)으로 넘깁니다. |
| `ReactiveMdcWebFilter` | WebFlux 앱용 MDC 필터 |
| `logback-spring.xml`, `logback/*.xml` | 환경별(local·docker·dev·staging·prod) 로그 출력 설정 |

- 헤더 키와 MDC 키는 `nova-core`의 `LogContextCode`에 정의되어 있습니다.

## 자동 등록되는 빈

| auto-configuration | 켜지는 조건 | 등록하는 빈 |
|---|---|---|
| `NovaLoggingServletAutoConfiguration` | 서블릿(MVC) 앱 | `traceFilterRegistration`, `mdcFilterRegistration`, `mdcClearFilterRegistration` |
| `NovaLoggingReactiveAutoConfiguration` | 리액티브(WebFlux) 앱 | `ReactiveMdcWebFilter` |
| `NovaLoggingTaskAutoConfiguration` | 항상 (`TaskDecorator` 빈이 없을 때) | `mdcTaskDecorator` |

- 서비스가 같은 이름의 빈을 등록하면 그것을 씁니다.
- 필터 순서(`FilterOrder`): MDC 정리 → 추적 시작(Spring `ServerHttpObservationFilter`) → trace id 응답 헤더 → MDC 설정 → 보안 등 나머지 필터
- `TaskDecorator`를 직접 등록하면 MDC 전달은 꺼집니다. 여러 개를 함께 쓰려면 Spring의 `CompositeTaskDecorator`로 묶어 하나만 등록합니다.

## 추적 기록 내보내기

로그의 `traceId`는 설정 없이 항상 찍힙니다. 추적 기록을 외부 도구로 보내는 기능은 기본으로 꺼져 있고, `management.opentelemetry.tracing.export.otlp.endpoint`를 설정하면 켜집니다(루트 README의 "분산 추적" 참고).

## 로그 출력 위치

| 프로필 | 출력 |
|---|---|
| `dev`, `staging`, `prod` | 파일(`/var/log/nova/<앱이름>/`) + 오류 전용 파일 |
| 그 밖의 경우(`local`, `docker`, 프로필 없음) | 콘솔 |

- 환경 프로필은 `springProfile`로 고릅니다. 프로필을 여러 개 켜도(예: `prod,swagger`) 해당 환경 설정이 적용되고, 환경 프로필이 없으면 local 설정을 씁니다.
- 파일 위치는 `nova.logging.base-dir`로 바꿀 수 있습니다(기본 `/var/log/nova`).

| 파일 | 분할 | 보관 | 전체 용량 상한 |
|---|---|---|---|
| `<앱이름>.log` (일반) | 하루 또는 100MB | 30일 | 3GB |
| `<앱이름>-error.log` (ERROR만) | 하루 또는 100MB | 60일 | 1GB |

- 종료할 때 logback 종료 훅은 쓰지 않습니다. Spring Boot가 로그 시스템을 멈추고, 비동기 출력은 최대 5초 동안 남은 로그를 씁니다.

## 테스트

- `src/test/java/.../logging/configuration/NovaLoggingAutoConfigurationTest`: 앱 종류별 필터 등록
- `src/test/java/.../logging/filter/ServletTracingIntegrationTest`: 실제 서버로 추적 번호 이어받기 확인
- `src/test/java/.../logging/configuration/LogbackProfileConfigurationTest`: 프로필별 로그 출력 연결
