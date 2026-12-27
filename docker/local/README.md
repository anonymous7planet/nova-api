# 로컬 개발 환경

**인프라(MySQL·Redis·Kafka)는 Docker로, 서비스는 IntelliJ에서 `local` 프로필로** 실행합니다.
서비스 설정(`nova-api-config`의 `*-local.yml`) 기본 주소가 `127.0.0.1:3306 / 6379 / 9092`이므로, 포트를 바꾸지 않으면 서비스 쪽 설정은 건드릴 필요가 없습니다.

| 컨테이너 | 주소 (내 PC 기준) | 언제 뜨나 |
|---|---|---|
| MySQL 8 | `localhost:3306` | 항상 |
| Redis | `localhost:6379` | 항상 |
| Kafka (KRaft) | `localhost:9092` (컨테이너끼리는 `nova-kafka:29092`) | 항상 |
| Kafka UI | http://localhost:8090 | `tools` 프로필 |
| Config Server | `localhost:8888` | `cloud` 프로필 |
| Discovery Server (Eureka) | http://localhost:8761 | `cloud` 프로필 |

---

## 1. 처음 한 번만

1. **Docker Desktop**을 설치하고 실행합니다.
2. **PC에 설치된 MySQL·Redis를 끕니다.** 같은 포트(3306, 6379)를 쓰기 때문입니다.
   - Windows 서비스라면 `services.msc`에서 중지하고 시작 유형을 "수동"으로 바꾸면 편합니다.
   - 끌 수 없으면 `.env`에서 `MYSQL_PORT`, `REDIS_PORT`를 바꾸고, IntelliJ 실행 설정 환경 변수에 `DB_PORT`, `REDIS_SERVER_PORT`를 같은 값으로 넣습니다.
3. `.env`를 만듭니다. 이 파일은 git에 올라가지 않습니다.
   ```powershell
   cd docker/local
   Copy-Item .env.example .env
   ```
   | 항목 | 넣을 값 |
   |---|---|
   | `MYSQL_ROOT_PASSWORD` | 아무 값 (컨테이너 전용) |
   | `*_DB_USER`, `*_DB_PASSWORD` | `nova-api-config`의 `nova-*-service-local.yml`에 있는 `nova.datasource.username`, `password`와 같은 값 |
   | `GITHUB_USERNAME`, `GITHUB_TOKEN` | Config Server를 Docker로 띄울 때(`cloud` 프로필)만 필요 |

---

## 2. 인프라 실행·중지

`docker/local` 폴더에서 실행합니다.

| 하고 싶은 것 | 명령 |
|---|---|
| MySQL·Redis·Kafka 실행 | `docker compose up -d` |
| + Kafka UI | `docker compose --profile tools up -d` |
| + Config·Discovery 서버까지 | 아래 [3-B](#b-configdiscovery-서버는-docker로-실행) 참고 |
| 상태 확인 | `docker compose ps` |
| 로그 보기 (예: Kafka) | `docker compose logs -f nova-kafka` |
| 중지 (데이터 유지) | `docker compose down` |
| 중지 + 데이터 삭제 (DB 초기화) | `docker compose down -v` |

- MySQL은 처음 뜰 때 서비스별 DB와 계정을 자동으로 만듭니다: `nova_system_db`, `nova_notification_db`, `nova_auth_db`, `nova_member_db` (스크립트: `docker/mysql/init/01-create-databases.sh`)
- 테이블은 서비스가 실행될 때 Flyway가 만듭니다(README의 "DB 변경 (Flyway)" 참고).
- `.env`의 계정을 바꿨다면 `docker compose down -v`로 데이터를 지운 뒤 다시 띄워야 반영됩니다.

---

## 3. 서비스 실행 (IntelliJ)

앞의 서버가 완전히 뜬 뒤에 다음 서버를 실행합니다.

**config-server(8888) → discovery-server(8761) → system(9000) → notification(9001) → auth(9002) → member(9003) → gateway(8080)**

- 각 앱이 떴는지는 `http://localhost:{포트}/nova/management/health`로 확인합니다.

### A. 모두 IntelliJ에서 실행 (기본)

각 `*Application` 클래스의 ▶ 옆 메뉴 → **Modify Run Configuration**에서 설정합니다.

| 대상 | Active profiles | 환경 변수 |
|---|---|---|
| `ConfigServerApplication` | `local` | `GITHUB_USERNAME=...;GITHUB_TOKEN=...` |
| 나머지 (discovery, 서비스, gateway) | `local` | 필요 없음 (포트를 바꿨을 때만 `DB_PORT` 등) |

### B. Config·Discovery 서버는 Docker로 실행

두 서버를 매번 IntelliJ에서 띄우기 번거로우면 Docker로 함께 띄웁니다.

```powershell
# nova-api 폴더에서 jar 빌드 (코드가 바뀌었을 때만 다시)
.\gradlew.bat :infra:nova-config-server:bootJar :infra:nova-discovery-server:bootJar

# docker/local 폴더에서 실행
docker compose --profile cloud up -d --build
```

그다음 IntelliJ에서는 **system → notification → auth → member → gateway**만 실행합니다.
Eureka 대시보드: http://localhost:8761 (계정 admin / admin)

### C. 샘플 데이터 넣기 (선택)

앱과 관리자 화면을 실제 서버로 확인할 때 씁니다. `AuthServiceApplication`과 `SystemServiceApplication` 실행 설정의 환경 변수에 넣고 켜면 한 번만 만듭니다.

| 환경 변수 | 넣을 값 |
|---|---|
| `NOVA_SAMPLEDATA_ENABLED` | `true` (auth, system 모두) |
| `NOVA_SAMPLEDATA_PASSWORD` | auth만. 샘플 계정의 로그인 비밀번호. 직접 정합니다 (8~25자, 영문 대소문자·숫자·특수문자) |

| 로그인 | 계정 |
|---|---|
| 앱 (소개팅) | `member01@example.com`(남), `member02@example.com`(여) |
| 앱 (맞선) | `member03@example.com`(남), `member04@example.com`(여) |
| 관리자 | `samplesuper`(최고관리자), `sampleadmin`(관리자), `samplemanager`(매니저), `sampleanalyst`(분석가) |

- auth 서버에는 회원 60명(정상 48, 승인 대기 5, 반려 2, 정지 3, 탈퇴 2)과 소개, 친구, 채팅, 신고, 제재, 문의, 알림, 메모, 맞선 설문이 생깁니다.
- system 서버에는 앱과 광고 사이트의 공지사항, 팝업, 배너, FAQ가 생깁니다. 이미 하나라도 등록한 것이 있는 표에는 만들지 않습니다.
- 비회원 문의 접수 번호: `SAMP-2222-AAAA`, `SAMP-3333-BBBB`, `SAMP-4444-CCCC`(답변 완료). 비밀번호는 위에서 정한 값입니다.
- 이미 만들었으면 다시 만들지 않습니다. 비밀번호를 바꾸거나 처음 상태로 돌리려면 `docker compose down -v`로 DB를 비우고 다시 켭니다. **PC의 DB 데이터가 모두 지워집니다.**
- `local`, `docker` 프로필이 아니면 서버가 시작되지 않습니다.
- 이름과 연락처는 모두 지어낸 값이고, 가입 환영 메일은 보내지 않습니다.

---

## 4. 디스크 사용량

Docker가 디스크를 계속 차지하지 않도록 아래처럼 제한되어 있습니다.

| 대상 | 제한 |
|---|---|
| 모든 컨테이너 로그 | 파일 10MB × 최대 3개 |
| Kafka 데이터 | 24시간 또는 100MB가 지나면 오래된 메시지 삭제 |

그래도 용량이 크면 안 쓰는 이미지·캐시를 지웁니다.

```powershell
docker system prune
```

> Windows에서는 지워도 Docker 가상 디스크 파일(`.vhdx`)이 저절로 줄지 않습니다. 실제 디스크 공간을 돌려받으려면 Docker Desktop을 끈 뒤 가상 디스크를 따로 압축해야 합니다(관리자 권한 필요).

---

## 5. 자주 겪는 문제

| 증상 | 원인과 해결 |
|---|---|
| `port is already allocated` | PC의 MySQL·Redis가 같은 포트를 쓰고 있습니다. 끄거나 `.env`에서 포트를 바꿉니다. |
| 서비스가 `Access denied for user` | `.env`의 DB 계정이 `nova-api-config` 설정과 다릅니다. 값을 맞추고 `docker compose down -v` 후 다시 띄웁니다. |
| Kafka 연결 오류 (`nova-kafka` 주소를 찾지 못함) | 서비스가 Docker 안의 주소를 받고 있습니다. IntelliJ에서 띄운 서비스는 `localhost:9092`로 접속해야 합니다. `KAFKA_SERVER_HOST`를 지정했다면 지웁니다. |
| MySQL 초기화 스크립트 오류 `\r` | 스크립트가 CRLF 줄바꿈이 됐습니다. `.gitattributes`가 LF로 고정하니 `git checkout -- docker/mysql/init`으로 다시 받습니다. |

---

## 전체 시스템을 Docker로 실행하려면

서비스까지 모두 컨테이너로 띄울 때는 저장소 루트의 `docker-compose.yml`을 사용합니다.
먼저 `bootJar`로 jar를 만들고, `env/.env.docker.example`을 복사해 `env/.env.docker`를 준비합니다.
