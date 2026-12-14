# nova-messaging

서비스 간 **Kafka 이벤트 발행·구독의 공통 틀**입니다. 이벤트 형식, 토픽 이름 규칙, 발행기, Kafka 직렬화 설정을 제공합니다.
`spring-kafka`를 함께 가져옵니다(`api`).

## 제공하는 것

| 분류 | 클래스 | 설명 |
|---|---|---|
| 이벤트 | `NovaEvent<T>` | 이벤트 봉투 `{topic, payload, publishedAt}` (`NovaEvent.of(topic, payload)`) |
| 토픽 | `NovaTopic` | 토픽 이름 규칙: `nova.{서비스}.{이벤트}.v1` |
| | `UserTopic` | 회원 이벤트 토픽 (`REGISTERED`, `PROFILE_UPDATED`) |
| 이벤트 내용 | `schema/user/UserEvent`, `schema/email/EmailSendEvent` 등 | 서비스끼리 주고받는 payload 정의 |
| 발행 | `NovaEventPublisher` | `publish(topic, payload)`. 성공·실패를 로그로 남김 |
| 구독 | `EventProcessHandler` | 구독 로직을 감싸 시작·성공·실패 로그를 남기고, 실패하면 예외를 다시 던짐 |
| | `AbstractEventConsumer<T>` | 구독 클래스를 상속 방식으로 만들 때 사용 |

## 자동 등록되는 빈

| auto-configuration | 켜지는 조건 | 등록하는 빈 |
|---|---|---|
| `NovaKafkaAutoConfiguration` | spring-kafka가 있을 때 (Boot 기본 Kafka 설정보다 먼저) | `producerFactory`, `kafkaTemplate`, `consumerFactory`, `messageConverter`, `kafkaListenerContainerFactory`, `NovaEventPublisher`, `EventProcessHandler` |

- **발행**: 값을 JSON으로 직렬화합니다(Boot 기본 `JsonMapper`, `JacksonJsonSerializer`).
- **구독**: 값을 문자열로 읽고, `@KafkaListener` 파라미터 타입에 맞게 JSON을 변환합니다.
- 서비스가 같은 타입(또는 이름)의 빈을 등록하면 그것을 씁니다.

## 설정

| 키 | 기본값 | 설명 |
|---|---|---|
| `spring.kafka.bootstrap-servers` | `localhost:9092` | Kafka 주소 (Docker 안에서는 `nova-kafka:29092`) |
| `spring.kafka.consumer.group-id` | - | 구독 그룹 id (서비스마다 설정) |

## 사용 예

```java
// 발행
novaEventPublisher.publish(UserTopic.REGISTERED.getTopic(), NovaEvent.of(UserTopic.REGISTERED, registered));

// 구독
@KafkaListener(topics = "#{T(com.nova.anonymousplanet.messaging.topic.UserTopic).REGISTERED.getTopic()}",
               groupId = "${spring.kafka.consumer.group-id}")
public void onUserRegistered(NovaEvent<UserEvent.Registered> event) {
    eventProcessHandler.handle(event, () -> notificationService.sendWelcome(event.payload()));
}
```

## 앞으로 추가할 것

실패 메시지 보관(DLT), 중복 수신 처리(멱등성), DB 저장과 발행을 함께 보장하는 Outbox 패턴

## 테스트

`src/test/java/.../messaging/configuration/NovaKafkaAutoConfigurationTest`
