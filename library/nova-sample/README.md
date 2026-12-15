# nova-sample

**예시 도메인 코드**입니다. 공통 라이브러리를 실제로 어떻게 쓰는지 보여 주는 용도이며, 새 프로젝트에서는 빼도 됩니다.

## 들어 있는 것

| 분류 | 클래스 | 쓰는 서비스 |
|---|---|---|
| 회원 코드 | `MbtiCode`, `BloodTypeCode`, `ReligionCode`, `JobCategoryCode`, `EducationLevelCode` | auth, system |
| | `LoginProviderCode`, `ServiceModeCode` | auth, system |
| DB 변환기 | `SampleConverters` (`SampleJpaAutoConfiguration`이 자동 등록) | auth |
| 이벤트 | `UserEvent`, `UserTopic` | auth, notification, user |
| 메일 | `MemberEmail` | auth, notification |

`GenderCode`, `UserRoleCode`, `UserStatusCode`는 여러 프로젝트에서 함께 쓸 수 있어 `nova-core`에 있습니다.

## 쓰는 방법

필요한 서비스의 `build.gradle`에만 추가합니다. 다른 공통 라이브러리와 달리 자동으로 들어가지 않습니다.

```groovy
implementation project(':library:nova-sample')
```

공통 라이브러리와 `infra/*`에서는 쓰지 않습니다. 쓰면 `SampleDependencyTest`가 실패합니다.

## 코드 Enum을 추가할 때

1. `constant`에 `BaseEnum`을 구현한 Enum을 만듭니다.
2. `SampleConverters`에 변환기를 추가합니다. 빠뜨리면 DB에 코드 값이 저장되지 않습니다.
3. `SampleJpaAutoConfigurationTest`의 변환기 개수를 고칩니다.

## 빼는 방법

1. 서비스에서 이 모듈의 클래스를 쓰는 부분을 새 프로젝트의 코드로 바꿉니다.
   - auth: `auth.member` 패키지와 그 테스트를 지우고, `UserAuthService.register`를 부르는 가입 API를 새로 만듭니다. 로그인·토큰 코드는 그대로 씁니다.
   - auth의 계정(`UserEntity`)에는 아직 `LoginProviderCode`, `ServiceModeCode`가 남아 있습니다. 이 두 값도 바꿔야 합니다.
   - notification·user: 회원 이벤트 구독, system: 코드 조회(`CodeService`)
2. 각 서비스 `build.gradle`에서 `nova-sample` 줄을 지웁니다.
3. `settings.gradle`에서 `nova-sample` 두 줄을 지우고 폴더를 삭제합니다.
