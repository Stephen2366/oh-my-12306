# Runbook

> 公共运行入口：本文只放"现在怎么跑"，不保存历史实验和结论。

更新时间：2026-11-11

## 公共环境

### 工具链

- JDK 21.0.13.1 (Temurin，SDKMAN 标识 `21.0.13.1+2-tem`) + Maven 3.10.0，SDKMAN 管理（`~/.sdkman`，健康检查已关）
- Maven central → 阿里云镜像（`~/.m2/settings.xml`，`mirrorOf=central`）
- Docker CLI + Docker Desktop；Registry Mirror = `docker.m.daocloud.io`（标准镜像名直拉）
- 代理 Clash `http://127.0.0.1:7897`：SDKMAN / GitHub 操作需开代理；大文件下载（JDK 等）优先清华 TUNA 镜像直连，走代理极慢易断

### 中间件容器

> 全部 `--restart unless-stopped`

| 容器 | 镜像 | 端口 | 凭据/备注 |
|---|---|---|---|
| `mysql-12306` | mysql:8.0 | 3306 | root/root，库 `12306`，utf8mb4 |
| `redis-12306` | redis:7-alpine | 6379 | 密码 123456 |
| `rocketmq-namesrv` | apache/rocketmq:5.3.1 | 9876 | heap 256m |
| `rocketmq-broker` | apache/rocketmq:5.3.1 | 10909-10912 | heap 512m；conf 见 `.agents/temp_work/run-ref-12306/rocketmq-01/` |
| `nacos-12306` | nacos/nacos-server:v2.2.3 | 8848/9848/9849 | standalone |

容器未挂数据卷：库数据可随时用 SQL 重导，属可重建状态。Docker Desktop 重启后应用连不上中间件，先 `docker ps` 确认容器是否已自启。

Windows 迁移约束（四件套等）见 [`change-history/phase0.md`](change-history/phase0.md)；四件套中 `.gitattributes`/`.gitignore` 已就位，`mvnw`/自建 `docker-compose.yml` 待项目骨架动工时补齐。

## 参考项目

`/Users/stephen/Practice/reference/n-12306` 的编译 / 启动 / 导库 / 排障速查等操作细节，见 [`change-history/phase0.md`](change-history/phase0.md) 第 2 节（运行基线与 10 条关键认知）。
