#!/usr/bin/env bash
# 从任意目录调用都使用仓库根配置。任一步失败立即退出，避免意外启动上次的 jar。
set -euo pipefail
cd "$(dirname "$0")/.."
echo '等待 MySQL 和 Redis 就绪'
docker compose up -d --wait --wait-timeout 120
echo '构建应用并执行快速测试'
./mvnw -pl app -am package
echo '启动应用并执行数据库迁移'
exec java -jar app/target/app.jar
