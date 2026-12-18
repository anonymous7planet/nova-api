# nova-persistence

JPA·QueryDSL **공통 설정과 공통 엔티티** 라이브러리입니다. 생성·수정 정보 자동 기록, Enum·JSON 컨버터, 개인정보 암호화를 제공합니다.
`spring-boot-starter-data-jpa`, `querydsl-jpa`를 함께 가져오고, MySQL 드라이버는 실행 시에만 포함됩니다.

## 제공하는 것

| 분류 | 클래스 | 설명 |
|---|---|---|
| 공통 엔티티 | `BaseEntity` | `createdAt`·`modifiedAt` + 작성자·수정자(`createdBy`·`modifiedBy`)를 자동으로 채움 |
| | `AbstractAuditable` | 작성자·수정자만 필요할 때 |
| Enum 컨버터 | `CommonConverters` | 공통 Enum(`GenderCode`, `YesNoCode` 등)을 코드 값으로 저장 (`autoApply`, 따로 붙일 필요 없음) |
| | `BaseEnumConverter<E, T>` | 서비스 Enum용 컨버터를 만들 때 상속. 서비스 전용 Enum은 그 Enum 안에 static 클래스로 둡니다(예: 알림 서비스 `NotificationStatusCode`) |
| JSON 컨버터 | `JsonListConverter`, `JsonMapConverter` | `List<String>`, `Map`을 JSON 문자열 컬럼으로 저장 |
| 암호화 | `CryptoConverter` | 필드를 AES-256-GCM으로 암호화해 저장 (`@Convert(converter = CryptoConverter.class)`) |
| | `EncryptionProvider` | 직접 암호화·복호화, 검색용 해시(`hashForSearch`) |
| 유틸 | `NovaPagingUtils` | `Page` → `NovaPagingResponse` 변환 |
| | `QueryDslUtils` | 허용된 필드만 정렬 조건으로 변환 |

## 자동 등록되는 빈

| auto-configuration | 켜지는 조건 | 하는 일 |
|---|---|---|
| `NovaJpaAutoConfiguration` | JPA가 있을 때 | `JPAQueryFactory` 등록. 공통 엔티티·컨버터 패키지를 JPA 스캔 대상에 추가 |
| `NovaJpaAuditingAutoConfiguration` | JPA가 있고 서비스가 `@EnableJpaAuditing`을 따로 선언하지 않았을 때 | JPA Auditing 켜기 |
| `NovaEncryptionAutoConfiguration` | `nova.secret.encryption.key`가 있을 때 | `EncryptionProvider` 등록 |

- 서비스는 `@EntityScan` 없이 자기 패키지의 엔티티만 두면 됩니다. 공통 컨버터는 자동으로 적용됩니다.
- 작성자 id는 서비스가 등록한 `AuditorAware<Long>` 빈에서 가져옵니다(보통 `UserContext`의 사용자 id).

## 설정

| 키 | 설명 |
|---|---|
| `nova.secret.encryption.key` | 현재 암호화 키 (UTF-8 기준 정확히 32바이트). 없으면 암호화 빈을 만들지 않습니다. |
| `nova.secret.encryption.salt` | 검색용 해시 salt. **바꾸면 기존 해시로 검색할 수 없으니 교체하지 않습니다.** |
| `nova.secret.encryption.previous-keys` | 키 교체 중에만 사용. 예전 키로 암호화된 데이터를 읽기 위한 목록 |

> 키·salt 값은 설정 저장소(`nova-api-config`)에서 관리하고 코드에 넣지 않습니다. 키나 salt가 잘못되면 앱이 시작되지 않습니다(잘못된 키로 데이터가 쌓이는 것을 막기 위함).

## 사용 예

```java
@Entity
public class UserEntity extends BaseEntity {

    private GenderCode gender;                       // 공통 컨버터가 코드 값으로 저장

    @Convert(converter = CryptoConverter.class)
    private String phoneNumber;                      // 암호화해서 저장

    private String phoneNumberHash;                  // 검색용: encryptionProvider.hashForSearch(phone)
}
```

## 테스트

`src/test/java/.../persistence/` — `EncryptionProviderTest`, `CryptoConverterTest`, `configuration/NovaPersistenceAutoConfigurationTest`
