#!/usr/bin/env bash
# 唯一库名保证从空库开始。授权仅限这个库，保留现场以便排查失败。
set -euo pipefail
cd "$(dirname "$0")/.."
FIXTURE_DB="fixture_$(openssl rand -hex 8)"
export FIXTURE_DB
echo "集成测试库 $FIXTURE_DB"
# MySQL 库级授权里的下划线是单字符通配符。GRANT 单独转义，避免权限匹配到其他库。
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot' <<SQL
CREATE DATABASE \`$FIXTURE_DB\`;
GRANT ALL ON \`${FIXTURE_DB/_/\\_}\`.* TO 'railway'@'%';
SQL
./mvnw -pl app -am test -Dtest=BootstrapIT -Dsurefire.failIfNoSpecifiedTests=false
