#!/bin/bash
# =====================================================================
# 서비스별 DB와 계정 생성 (MySQL 컨테이너 최초 기동 시 1회만 실행됨)
#
# - 계정·비밀번호는 저장소에 두지 않고 환경 변수로 받는다. (공개 저장소)
#   docker/local/.env 또는 env/.env.docker 에 아래 변수를 넣는다.
#     SYSTEM_DB_USER / SYSTEM_DB_PASSWORD
#     NOTIFICATION_DB_USER / NOTIFICATION_DB_PASSWORD
#     AUTH_DB_USER / AUTH_DB_PASSWORD
#     USER_DB_USER / USER_DB_PASSWORD
# - 값은 nova-api-config의 각 서비스 설정(nova.datasource.username/password)과 같아야 한다.
# - 계정 정보가 비어 있는 서비스는 건너뛴다.
# - 이미 데이터 볼륨이 있으면 MySQL이 이 스크립트를 다시 실행하지 않는다.
#   계정을 바꾸려면 볼륨을 지우고 다시 띄운다. (docker compose down -v)
# - 이 파일은 반드시 LF 줄바꿈이어야 한다. (.gitattributes에서 고정)
# =====================================================================
set -euo pipefail

create_database() {
  local database="$1" user="$2" password="$3"

  if [ -z "${user}" ] || [ -z "${password}" ]; then
    echo "[nova-init] ${database}: 계정 정보가 없어 건너뜀"
    return
  fi

  echo "[nova-init] ${database}: DB와 계정(${user}) 생성"
  mysql --protocol=socket -uroot -p"${MYSQL_ROOT_PASSWORD}" <<SQL
CREATE DATABASE IF NOT EXISTS \`${database}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS '${user}'@'%' IDENTIFIED BY '${password}';
GRANT ALL PRIVILEGES ON \`${database}\`.* TO '${user}'@'%';
SQL
}

create_database nova_system_db       "${SYSTEM_DB_USER:-}"       "${SYSTEM_DB_PASSWORD:-}"
create_database nova_notification_db "${NOTIFICATION_DB_USER:-}" "${NOTIFICATION_DB_PASSWORD:-}"
create_database nova_auth_db         "${AUTH_DB_USER:-}"         "${AUTH_DB_PASSWORD:-}"
create_database nova_user_db         "${USER_DB_USER:-}"         "${USER_DB_PASSWORD:-}"

mysql --protocol=socket -uroot -p"${MYSQL_ROOT_PASSWORD}" -e "FLUSH PRIVILEGES;"
echo "[nova-init] 완료"
