# nova-messaging

서비스 간 **Kafka 이벤트 발행·구독의 공통 틀**입니다. 이벤트 형식, 토픽 이름 규칙, 발행기, Kafka 직렬화 설정을 제공합니다.
`spring-kafka`를 함께 가져옵니다(`api`).

## 제공하는 것

| 분류 | 클래스 | 설명 |
|---|---|---|
| 이벤트 | `NovaEvent<T>` | 이벤트 봉투 `{eventId, topic, payload, publishedAt}` (`NovaEvent.of(UserTopic.REGISTERED, payload)`). `eventId`는 자동으로 만드는 고유 번호, `topic`은 토픽 이름 문자열 |
| 토픽 | `NovaTopic` | 토픽 이름 규칙: `nova.{서비스}.{이벤트}.v1` |
| | `EmailTopic` | 메일 토픽 (`SEND_REQUESTED`) |
| | `AdminActivityTopic` | 관리자 활동 기록 토픽 (`RECORDED`). 내용은 `schema/activity/AdminActivityEvent`, 보내는 쪽은 [nova-security](../nova-security/README.md#관리자-활동-기록) |
| | `AccountTopic` | 계정 변경 토픽 (`STATUS_CHANGED`, `LOGGED_IN`, `ADDRESS_CHANGED`). auth가 보내고 내용은 `schema/account/*`. 순서가 바뀌어 올 수 있으므로, 받는 쪽은 이벤트의 시각이 이미 받은 것보다 옛날이면 버림 |
| 이벤트 내용 | `schema/email/EmailSendEvent` 등 | 서비스끼리 주고받는 payload 정의 |
| 발행 | `OutboxEventPublisher` | `publish(event)`. 업무 데이터와 함께 DB에 저장한 뒤 보냄. **잃어버리면 안 되는 이벤트**에 사용 ([Outbox](#발행-보장-outbox)) |
| | `NovaEventPublisher` | `publish(topic, payload)`. 바로 보내고 성공·실패를 로그로 남김. Kafka가 꺼져 있으면 이벤트가 사라짐 |
| | `EmailEventProducer` | 메일 발송 요청. `send(email, MemberEmail.WELCOME, 값)` ([사용법](../../docs/email-template-guide.md)) |
| 메일 종류 | `EmailTemplate`, `EventEmail` | 보낼 수 있는 메일과 템플릿 파일 위치 |
| 구독 | `EventProcessHandler` | 구독 로직을 감싸 시작·성공·실패 로그를 남기고, 실패하면 예외를 다시 던짐 (그래야 재시도·DLT가 동작) |
| | `AbstractEventConsumer<T>` | 구독 클래스를 상속 방식으로 만들 때 사용 |

회원 이벤트·토픽·메일(`UserEvent`, `UserTopic`, `MemberEmail`)은 예시라서 [nova-sample](../nova-sample/README.md)에 있습니다. 아래 사용 예도 그 클래스를 씁니다.

## 자동 등록되는 빈

| auto-configuration | 켜지는 조건 | 등록하는 빈 |
|---|---|---|
| `NovaKafkaAutoConfiguration` | spring-kafka가 있을 때 (Boot 기본 Kafka 설정보다 먼저) | `producerFactory`, `kafkaTemplate`, `consumerFactory`, `messageConverter`, `kafkaListenerContainerFactory`, `novaKafkaErrorHandler`(재시도·DLT), `novaDeadLetterKafkaTemplate`(DLT 전용), `NovaEventPublisher`, `EmailEventProducer`, `EventProcessHandler` |
| `NovaKafkaIdempotencyAutoConfiguration` | DB(`DataSource`)와 트랜잭션 관리자가 있을 때 | `ProcessedEventStore`, `IdempotentEventExecutor`, `ProcessedEventMaintenance` (중복 처리 방지) |
| `NovaKafkaOutboxAutoConfiguration` | `nova.kafka.outbox.enabled=true`이고 DB가 있을 때 | `OutboxEventPublisher`, `OutboxRelay`, `JdbcOutboxStore`, `OutboxMessageSender` (Outbox) |

- **발행**: 값을 JSON으로 직렬화합니다(Boot 기본 `JsonMapper`, `JacksonJsonSerializer`).
- **구독**: 값을 문자열로 읽고, `@KafkaListener` 파라미터 타입에 맞게 JSON을 변환합니다.
- `spring.kafka.*` 설정을 모두 따릅니다. 단, 직렬화 방식(serializer·deserializer)은 이 라이브러리가 정합니다.
- 서비스가 같은 타입(또는 이름)의 빈을 등록하면 그것을 씁니다. `CommonErrorHandler` 빈을 등록하면 재시도·DLT 방식도 바꿀 수 있습니다.

- 메시지 헤더 `traceparent`로 발행한 요청과 구독 처리(재시도 포함)의 로그가 같은 `traceId`로 이어집니다.

## 구독 실패 처리 (재시도 → DLT)

DLT(Dead Letter Topic)는 끝내 처리하지 못한 메시지를 모아 두는 "반송함"입니다.

1. 리스너에서 예외가 나면 1초 → 2초 → 4초 간격으로 3번 다시 시도합니다.
2. 그래도 실패하면 `원래토픽-dlt`(예: `nova.user.registration.v1-dlt`)에 원본을 보관하고 다음 메시지로 넘어갑니다.
3. JSON 변환 오류처럼 다시 해도 소용없는 예외는 재시도 없이 바로 DLT로 보냅니다.

- 실패 이유, 원래 토픽·오프셋, 구독 그룹은 DLT 메시지의 헤더(`kafka_dlt-*`)에 있습니다.
- 재시도하는 동안 같은 파티션의 다음 메시지는 기다립니다.
- 같은 메시지가 다시 올 수 있습니다. 아래 "중복 처리 방지"가 한 번만 처리되게 합니다.
- 리스너 안에서 예외를 잡고 끝내면 성공으로 처리됩니다. 재시도하려면 예외를 다시 던집니다.
- Kafka의 토픽 자동 생성을 꺼 둔 환경에서는 `-dlt` 토픽을 미리 만들어야 합니다.
- DLT에 쌓인 메시지를 자동으로 다시 처리하는 기능은 없습니다. 원인을 고친 뒤 원래 토픽에 다시 발행합니다.

## 중복 처리 방지

Kafka는 메시지를 잃지 않으려고 같은 메시지를 다시 보낼 수 있습니다. 택배 송장 번호처럼 이벤트마다 고유 번호(`eventId`)를 붙이고, 처리한 번호를 서비스 DB의 `tb_processed_event`에 적어 한 번만 처리합니다.

1. `EventProcessHandler.handle(...)`(또는 `AbstractEventConsumer`)이 트랜잭션을 열고 번호를 적습니다.
2. 이미 있는 번호면 업무 로직을 실행하지 않고 넘어갑니다.
3. 처음 보는 번호면 업무 로직을 실행합니다. 실패하면 번호도 함께 취소되어 재시도할 수 있습니다.

- 번호는 구독 그룹별로 적습니다. 서로 다른 서비스는 같은 이벤트를 각각 한 번씩 처리합니다.
- `NovaEvent`가 아니거나 `eventId`가 없는 메시지, DB가 없는 서비스는 중복 확인 없이 처리합니다.
- **되돌릴 수 없는 작업**(메일 발송, 외부 API 호출)은 작업 직후 DB 저장 전에 서버가 꺼지면 다시 실행될 수 있습니다.
- 업무 로직에서 `REQUIRES_NEW`나 `@Async`를 쓰면 따로 저장되므로 함께 취소되지 않습니다.
- 같은 내용을 두 번 **발행**하면 번호가 서로 달라 두 번 처리됩니다.

### 표 만들기

구독하는 서비스의 DB마다 한 번씩 필요합니다. 표가 없으면 서비스가 시작되지 않고 이유를 알려 줍니다.

- Flyway를 쓰는 서비스: 서비스의 `V1__init.sql`에 같은 표를 넣어 두면 모든 환경에서 자동으로 만들어집니다(예: notification).
- 그 밖의 서비스
  - local·docker: `initialize-schema: true`로 자동 생성
  - dev·staging·prod: [`processed-event.sql`](src/main/resources/nova/messaging/processed-event.sql)을 배포 전에 실행

## 발행 보장 (Outbox)

DB 저장이 끝난 뒤 Kafka로 바로 보내면, 그 순간 Kafka가 꺼져 있을 때 이벤트가 사라집니다. Outbox는 "보낼 편지함"입니다. 편지를 먼저 DB에 넣어 두고, 따로 도는 작업이 보내질 때까지 다시 시도합니다.

1. `OutboxEventPublisher.publish(event)`가 업무 데이터와 **같은 트랜잭션**으로 `tb_outbox_event`에 저장합니다. 업무가 취소되면 이벤트도 취소됩니다.
2. `OutboxRelay`가 1초마다 꺼내서 Kafka로 보냅니다.
3. Kafka가 저장했다고 응답하면 표에서 지웁니다. 실패하면 1초 → 2초 → 4초… 간격을 늘리며(상한 5분) 성공할 때까지 다시 보냅니다.

- 트랜잭션 밖에서 `publish`를 부르면 오류가 납니다.
- 서버가 여러 대여도 같은 이벤트를 동시에 꺼내지 않습니다(`FOR UPDATE SKIP LOCKED`, MySQL 8 이상).
- 보낸 직후 표에서 지우기 전에 서버가 꺼지면 같은 이벤트를 한 번 더 보냅니다. `eventId`가 같으므로 받는 쪽의 "중복 처리 방지"가 거릅니다.
- 저장한 순서대로 보내지만, 실패해서 다시 보내는 이벤트는 뒤의 이벤트보다 늦을 수 있습니다.
- `attempts`가 계속 커지는 행은 보낼 수 없는 이벤트입니다. 오류 로그에서 원인을 찾습니다.
- 이벤트를 만든 요청의 `traceparent`도 함께 저장해 로그의 `traceId`가 이어집니다.

### 켜는 방법

1. 서비스 DB에 [`outbox-event.sql`](src/main/resources/nova/messaging/outbox-event.sql)과 같은 표를 만듭니다. Flyway를 쓰면 다음 번호의 SQL 파일로 추가합니다(예: auth의 `V4__add_outbox_event.sql`). 표가 없으면 서비스가 시작되지 않습니다.
2. 서비스 설정에 `nova.kafka.outbox.enabled: true`를 넣습니다.
3. 이벤트에 개인정보가 있으면 `OutboxPayloadProtector` 빈을 등록해 암호화합니다(예: auth의 `EncryptedOutboxPayloadProtector`). 등록하지 않으면 원문으로 저장됩니다.

## 설정

| 키 | 기본값 | 설명 |
|---|---|---|
| `spring.kafka.bootstrap-servers` | `localhost:9092` | Kafka 주소 (Docker 안에서는 `nova-kafka:29092`) |
| `spring.kafka.consumer.group-id` | - | 구독 그룹 id (서비스마다 설정) |
| `nova.kafka.retry.max-retries` | `3` | 첫 시도 뒤 다시 시도하는 횟수 (`0`이면 바로 DLT) |
| `nova.kafka.retry.initial-interval` | `1s` | 첫 재시도까지 기다리는 시간 |
| `nova.kafka.retry.multiplier` | `2` | 재시도마다 간격을 늘리는 배수 |
| `nova.kafka.retry.max-interval` | `10s` | 간격의 상한 |
| `nova.kafka.idempotency.enabled` | `true` | 중복 처리 방지 사용 여부 |
| `nova.kafka.idempotency.retention` | `7d` | 처리 기록 보관 기간 (하루에 한 번 정리). Kafka 메시지 보관 기간보다 짧지 않게 둔다 |
| `nova.kafka.idempotency.initialize-schema` | `false` | 시작할 때 표를 자동으로 만들지 여부 |
| `nova.kafka.outbox.enabled` | `false` | Outbox 사용 여부 |
| `nova.kafka.outbox.poll-interval` | `1s` | 편지함을 확인하는 간격 |
| `nova.kafka.outbox.batch-size` | `100` | 한 번 확인할 때 보내는 최대 건수 |
| `nova.kafka.outbox.max-retry-interval` | `5m` | 다시 보내는 간격의 상한 |

## 사용 예

```java
// 발행 (잃어버리면 안 되는 이벤트. @Transactional 안에서)
outboxEventPublisher.publish(NovaEvent.of(UserTopic.REGISTERED, registered));

// 발행 (바로 보내기)
novaEventPublisher.publish(UserTopic.REGISTERED.getTopic(), NovaEvent.of(UserTopic.REGISTERED, registered));

// 구독
@KafkaListener(topics = "#{T(com.nova.anonymousplanet.sample.topic.UserTopic).REGISTERED.getTopic()}",
               groupId = "${spring.kafka.consumer.group-id}")
public void onUserRegistered(NovaEvent<UserEvent.Registered> event) {
    eventProcessHandler.handle(event, () -> notificationService.sendWelcome(event.payload()));
}
```

## 테스트

- `NovaKafkaAutoConfigurationTest`: 빈 등록과 설정 적용
- `KafkaRetryAndDltIntegrationTest`: 테스트용 Kafka를 띄워 재시도·DLT를 실제로 확인
- `KafkaIdempotencyIntegrationTest`: 테스트용 Kafka와 메모리 DB로 중복·재시도를 실제로 확인
- `NovaKafkaIdempotencyAutoConfigurationTest`: DB 유무, 표 준비, 동시 처리, 오래된 기록 삭제
- `NovaKafkaOutboxAutoConfigurationTest`: Outbox 저장·취소, 재시도, 동시 처리, 내용 보호
- `KafkaOutboxIntegrationTest`: 테스트용 Kafka로 Outbox 전송과 추적 번호를 실제로 확인
- `NovaEventTest`: 이벤트 JSON 변환
