#!/bin/bash
# 启动参考项目聚合服务（:9005），会注册进 Nacos，供网关 lb:// 路由找到它
# ★ 访问一律走网关 9000：用户上下文只由网关解析 JWT 后注入请求头，直连 9005 会报 Sharding value null
set -euo pipefail
source "$(dirname "$0")/env.sh"
exec java -Xms512m -Xmx1024m -jar "$N12306_HOME/services/aggregation-service/target/index12306-aggregation-service.jar"
