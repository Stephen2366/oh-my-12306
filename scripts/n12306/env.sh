#!/bin/bash
# n-12306 参考项目脚本的公共环境（被 build.sh / start-*.sh 引用，不单独执行）
#
# ★ 为什么固定 JDK 17：参考项目按 Java 17 编写，Phase 0 在 17.0.21 上跑通；
#   本机默认 JDK 已切到 21，参考项目在 21 上未验证，所以这里默认指向 17。
#   两个变量都可以在调用前用环境变量覆盖。

# 参考项目源码根目录 ----------
export N12306_HOME="${N12306_HOME:-$HOME/Practice/reference/n-12306}"

# 运行参考项目用的 JDK ----------
export JAVA_HOME="${N12306_JAVA_HOME:-$HOME/.sdkman/candidates/java/17.0.21+9-tem}"
export PATH="$JAVA_HOME/bin:$HOME/.sdkman/candidates/maven/current/bin:$PATH"

# 连接本机中间件和阿里云 Maven 镜像都不需要代理，开着代理反而会让连接走错路
unset http_proxy https_proxy HTTP_PROXY HTTPS_PROXY ALL_PROXY all_proxy
