# 메일 템플릿 사용법

메일 종류는 **Enum**으로 정하고, 내용과 제목은 **HTML 파일**로 관리합니다. 템플릿을 DB에 등록하지 않습니다.

## 1. 메일 보내기

어느 서비스에서든 `EmailEventProducer`를 주입받아 호출합니다. (`nova-messaging`이 빈을 자동 등록)

```java
emailEventProducer.send(
    "a@example.com",
    MemberEmail.VERIFY_CODE,
    Map.of("code", "123456"));
```

1. 꼭 필요한 값이 빠졌으면 바로 예외가 납니다.
2. Kafka 토픽 `nova.email.send-request.v1`로 요청을 보냅니다.
3. 알림 서비스가 파일에 값을 채워 발송합니다.

발송은 비동기라서 `send`가 끝난 때는 아직 메일이 나가지 않았을 수 있습니다.

## 2. 메일 종류

| Enum | 파일 | 꼭 필요한 값 |
|---|---|---|
| `MemberEmail.WELCOME` | `member/welcome.html` | `email` |
| `MemberEmail.VERIFY_CODE` | `member/verify-code.html` | `code` |
| `MemberEmail.PASSWORD_RESET` | `member/password-reset.html` | `resetUrl` |
| `MemberEmail.WITHDRAW` | `member/withdraw.html` | - |
| `AuthEmail.PASSWORD_RESET_CODE` (auth 서비스) | `auth/password-reset-code.html` | `code`, `expireMinutes` |
| `EventEmail.EVENT_1` ~ `EVENT_3` | `event/event-1.html` ~ `event-3.html` | - |

- 회원 메일은 기본 템플릿이 프로젝트에 들어 있습니다.
- 이벤트 메일은 기본 템플릿이 없습니다. **보내기 전에 파일을 올려야 합니다.**
- 회원가입 이벤트(`UserTopic.REGISTERED`)를 받으면 알림 서비스가 `WELCOME`을 보냅니다. 같은 메일을 따로 또 요청하지 않습니다.

## 3. 내용·제목 바꾸기 (재배포 없음)

서버의 템플릿 폴더에 같은 이름으로 파일을 올립니다. 다음 메일부터 바로 적용됩니다.

```html
<html xmlns:th="http://www.thymeleaf.org">
<head><title>인증번호를 확인해 주세요</title></head>
<body>인증번호: <b th:text="${code}"></b></body>
</html>
```

- `<title>`이 메일 제목입니다. 비어 있으면 발송하지 않고 오류를 냅니다.
- 서버 폴더에 파일이 없으면 기본 템플릿을 씁니다.
- 올리는 도중의 파일이 쓰이지 않도록, 다른 이름으로 올린 뒤 이름을 바꾸는 것을 권장합니다.

| 환경 변수 | 설명 | 기본값 |
|---|---|---|
| `EMAIL_TEMPLATE_PATH` | 템플릿 폴더 | local·docker만 있음 |
| `EMAIL_IMAGE_PATH` | 본문 이미지 폴더 | local·docker만 있음 |
| `EMAIL_FILES_DIR` | docker compose로 띄울 때 연결할 내 PC 폴더 (아래에 `html`, `images`) | `./data/email` |

## 4. 새 종류 추가하기

1. `MemberEmail`(예시 모듈 `nova-sample`)이나 `EventEmail`(`nova-messaging`)에 값을 추가합니다. 새 분류는 `EmailTemplate`을 구현한 Enum을 만듭니다.
2. `templates/email/` 아래에 기본 템플릿을 넣거나 서버 폴더에 파일을 올립니다.
3. 메일을 **보내는 서비스**를 재배포합니다. 기본 템플릿을 넣었다면 알림 서비스도 재배포합니다.

파일 이름은 영문 소문자·숫자·하이픈만 씁니다.

## 5. 기존 DB 변경 (한 번만)

이미 `tb_email_history`가 있는 DB는 **새 버전을 실행하기 전에** 아래 SQL을 실행합니다. 새로 만드는 DB는 필요 없습니다.

```sql
ALTER TABLE tb_email_history
    ADD COLUMN template_path VARCHAR(100) NULL COMMENT '템플릿 파일 위치',
    ADD COLUMN subject VARCHAR(500) NULL COMMENT '발송 당시 메일 제목';

-- 기존 이력에 예전 템플릿 정보를 옮긴다
UPDATE tb_email_history h
    JOIN tb_email_templates t ON t.email_template_id = h.email_template_id
SET h.template_path = t.template_file_name, h.subject = t.subject_part;

ALTER TABLE tb_email_history
    MODIFY template_path VARCHAR(100) NOT NULL COMMENT '템플릿 파일 위치',
    MODIFY subject VARCHAR(500) NOT NULL COMMENT '발송 당시 메일 제목',
    DROP FOREIGN KEY fk_email_history_template,
    DROP COLUMN email_template_id;
```

`tb_email_templates`는 더 이상 쓰지 않습니다. 백업을 확인한 뒤 지워도 됩니다.
