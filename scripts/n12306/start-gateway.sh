#!/bin/bash
# 启动参考项目网关（:9000）：校验 JWT → 注入用户头 → 经 Nacos 转发到聚合服务
set -euo pipefail
source "$(dirname "$0")/env.sh"
exec java -Xms256m -Xmx512m -jar "$N12306_HOME/services/gateway-service/target/index12306-gateway-service.jar"
