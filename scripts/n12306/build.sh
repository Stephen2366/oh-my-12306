#!/bin/bash
# 编译参考项目：聚合服务（单体版，含用户/购票/订单/支付全部业务模块）+ 网关
# 用法：bash scripts/n12306/build.sh [aggregation|gateway|all]，默认 all
set -euo pipefail
source "$(dirname "$0")/env.sh"
cd "$N12306_HOME"

target="${1:-all}"
# -am：连带编译被依赖的模块；-DskipTests：参考项目的测试目录里有往库里灌数据的初始化代码，不能当断言测试跑
if [[ "$target" == "aggregation" || "$target" == "all" ]]; then
  mvn -pl services/aggregation-service -am clean package -DskipTests
fi
if [[ "$target" == "gateway" || "$target" == "all" ]]; then
  mvn -pl services/gateway-service -am clean package -DskipTests
fi
