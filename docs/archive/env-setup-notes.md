# 环境搭建笔记（Phase 0，2026-11-11）

记录装机过程中的决策与踩坑，供续接和未来（Windows 迁移/重装）复用。

## 最终形态

- JDK 17.0.21 (Temurin) + Maven 3.10.0：**SDKMAN** 管理（`~/.sdkman`），JAVA_HOME/PATH 由 init 脚本托管；
- Maven central → 阿里云镜像（`~/.m2/settings.xml`，`mirrorOf=central` 不影响项目自声明仓库）；
- bash 5.3.0 源码编译于 `~/tools/bash5`（zsh alias `bash` 指向它，系统 `/bin/bash` 3.2 未动，SIP 保护也动不了）；
- 早期手动 tarball 安装（`~/tools/jdk17`、`~/tools/maven`）已删除，rc 文件里的对应标记块已清除。

## 踩坑与解法

1. **SDKMAN 要求 Bash 4+**，macOS 自带 3.2 → 用源码编译的 bash5 跑安装器：`~/tools/bash5/bin/bash sdkman-install.sh`。
2. **安装器两次中断**：`api.sdkman.io` 经 Clash 代理 SSL 中断（curl 35），导致 `var/version`、`var/version_native` 缺失，`sdk selfupdate` 反向读它们报错 → 手动写入版本号（5.24.0 / 0.8.0，来自安装器内嵌变量）修复 legacy 模式；native `sdk` 二进制未装，不影响功能。
3. **Adoptium/GitHub 走代理下载 180MB JDK 极慢且中断**（约 100–500KB/s，中途断流）→ 清华 TUNA 镜像直连 30 秒下完。
4. **JDK"注册"进 SDKMAN 的等价做法**：TUNA 包解压后把 `Contents/Home/` 内容拷到 `~/.sdkman/candidates/java/17.0.21+9-tem/`，再 `sdk default java 17.0.21+9-tem`——与原生 install 等价。
5. SDKMAN 每次命令前做联网健康检查，网络抖动时报 "INTERNET NOT REACHABLE" 误导 → `etc/config` 关闭。
6. Homebrew 在 Intel macOS 为 Tier 3（无 CI/无 bottle，2027-09 停止工作）→ 弃用；装工具走 tarball/源码。

## Windows 迁移 checklist（ clone 项目时生效）

- 仓库四件套：`.gitattributes`（统一 LF）、`.gitignore`（target/node_modules/.idea）、Maven Wrapper（`mvnw`）、`docker-compose.yml` —— Phase 1 建骨架时生成；
- 文件名不做"仅大小写"改名；代码/配置不硬编码绝对路径；
- 中间件全容器化，Windows 侧零手工安装；
- `.sh` 辅助脚本在 Windows 用 WSL/Git Bash 跑。

## 参考项目运行要求（下一步用）

- MySQL 8（导入 `resources/db/12306-springboot.sql`，已含 16 分表）、Redis（密码 `123456`）为硬依赖；
- Nacos（8848）大概率需要；RocketMQ(9876)/Sentinel/hippo4j 疑似可绕过，启动时实测；
- 聚合服务端口 9005；前端 `console-vue` 需 Node（npm 可替代 yarn）。
