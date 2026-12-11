# nova-logging

요청 하나를 여러 서비스에 걸쳐 **같은 trace id로 추적**할 수 있게 해 주는 로깅 라이브러리입니다.
MDC(로그 문맥) 필터와 환경별 logback 설정을 제공합니다.

## 제공하는 것

| 클래스 / 파일 | 설명 |
|---|---|
| `TraceAndSpanIdFilter` | 게이트웨이가 넘긴 `X-Trace-Id`를 이어받고, 서비스 구간 id(`X-Span-Id`)를 만듭니다. |
| `MdcFilter` | 요청 헤더(사용자 id, IP, 기기, 경로 등)를 MDC에 넣어 모든 로그에 자동으로 찍히게 합니다. |
| `MdcClearFilter` | 요청이 끝나면 MDC를 비웁니다 (스레드 재사용 시 값이 섞이지 않도록). |
| `ReactiveMdcWebFilter` | WebFlux 앱용 MDC 필터 |
| `logback-spring.xml`, `logback/*.xml` | 환경별(local·docker·dev·staging·prod) 로그 출력 설정 |

- 헤더 키와 MDC 키는 `nova-core`의 `LogContextCode`에 정의되어 있습니다.

## 자동 등록되는 빈

| auto-configuration | 켜지는 조건 | 등록하는 빈 |
|---|---|---|
| `NovaLoggingServletAutoConfiguration` | 서블릿(MVC) 앱 | `traceFilterRegistration`, `mdcFilterRegistration`, `mdcClearFilterRegistration` |
| `NovaLoggingReactiveAutoConfiguration` | 리액티브(WebFlux) 앱 | `ReactiveMdcWebFilter` |

- 서비스가 같은 이름의 빈을 등록하면 그것을 씁니다.

## 로그 출력 위치

| 프로필 | 출력 |
|---|---|
| `local`, `docker` | 콘솔 (`./logs` 기준) |
| `dev`, `staging`, `prod` | 파일(`/var/log/nova`) + 오류 전용 파일 |

- 파일 위치는 `nova.logging.base-dir`로 바꿀 수 있습니다(기본 `/var/log/nova`).

## 테스트

- `src/test/java/.../logging/configuration/NovaLoggingAutoConfigurationTest`: 앱 종류별 필터 등록
- `src/test/java/.../logging/configuration/LogbackProfileConfigurationTest`: 프로필별 로그 출력 연결
