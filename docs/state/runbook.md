# Runbook

> 公共运行入口：本文只放"现在怎么跑"，不保存历史实验和结论。

更新时间：2026-12-18

## 公共环境

### 工具链

- JDK 21.0.13.1 (Temurin，SDKMAN 标识 `21.0.13.1+2-tem`) + Maven 3.10.0，SDKMAN 管理（`~/.sdkman`，健康检查已关）
- Maven central → 阿里云镜像（`~/.m2/settings.xml`，`mirrorOf=central`）
- SDKMAN / GitHub 操作需开代理；大文件下载优先清华 TUNA 镜像直连

### Docker

- Docker CLI + Docker Desktop；Registry Mirror = `docker.m.daocloud.io`，标准镜像名直拉。
- 备用拉取：`docker pull docker.m.daocloud.io/<repo>:<tag>` 后 `docker tag` 回标准名。
- 大镜像拉取加解压在 Intel Mac 上需数分钟，解压阶段看似无进度属正常。
- 需要中间件时先 `docker ps` 确认容器状态；发现未启动（或 Docker Desktop 未运行）时，先询问用户是否启动。

### Windows 迁移约束

- 仓库四件套：`.gitattributes`（统一 LF）、`.gitignore`、Maven Wrapper（`mvnw`）、`docker-compose.yml`。同时提供 Windows 的 `mvnw.cmd`。
- 文件名不做"仅大小写"改名；不硬编码绝对路径；中间件全容器化；`.sh` 用 WSL/Git Bash。

## 本项目

### 首次启动

准备 JDK 21、Docker Desktop（Compose v2 支持 up --wait）和 Bash。在仓库根首次配置且尚无 `.env` 时执行 `cp .env.example .env`，首次建卷前把四个示例值分别替换为独立随机值（可用 `openssl rand -hex 32`）。用不带引号的 KEY=value，避免 Compose 和 Spring 对特殊字符的解释不同。也可以直接导出同名环境变量，环境优先。JWT_SECRET 供后续签发使用。MySQL 已建卷后修改 .env 不会自动重置库中密码。

```bash
docker compose up -d
bash scripts/start.sh
```

脚本等待服务健康（最多 120 秒），用 Wrapper 构建并运行快速测试，再启动 app。首次下载 Maven 和依赖需要网络，无需预装 Maven。另开终端执行 `curl -i http://localhost:8080/health`，应为 HTTP 200、code 为 "0"、data.status 为 UP。Ctrl+C 停应用，`docker compose down` 停止本项目容器并保留卷。启动异常先看失败步骤和 `docker compose ps`。

| 项目 | 固定值 |
| --- | --- |
| Wrapper / Spring Boot | Maven 3.10.0 / 3.5.16 |
| MyBatis-Plus / JJWT / ArchUnit | 3.5.14 / 0.13.0（仅版本管理）/ 1.4.1（测试） |
| MySQL 8.0 | 127.0.0.1:13306，库 oh_my_12306，账号 railway |
| Redis 7 | 127.0.0.1:16379，密码取 REDIS_PASSWORD |

### 迁移与验证

- Flyway 启动时读取 `app/src/main/resources/db/migration/V<n>__<domain>_<purpose>.sql`。合入时取下一个全局版本，先建表、后导入生成的种子，已应用版本用新迁移修正。当前正式库只有迁移历史，模板种子随 P1-5 接入。
- 业务类型放入域内 api 或 internal 包。表名以 user_、ticket_ 标明归属，Mapper 使用固定表名、#{} 绑定值。单独检查边界和 Web 时运行 `./mvnw -pl app -am test -Dtest=BoundaryTest,TableBoundaryTest,WebContractTest -Dsurefire.failIfNoSpecifiedTests=false`，启动构建已覆盖时直接看 app/target/surefire-reports。
- 容器就绪后执行 `bash scripts/test-bootstrap.sh`。脚本需要 openssl，每次创建独立的 fixture_ 随机库，打印库名并保留现场。仅运行 BootstrapIT，验证建表、种子、重启、Redis PONG。最后故意执行缺列迁移，预期出现启动失败日志，以 BootstrapIT 通过及命令退出码 0 为准。
