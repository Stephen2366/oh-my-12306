# Runbook

> 公共运行入口：本文只放"现在怎么跑"，不保存历史实验和结论。

更新时间：2026-12-14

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

- 仓库四件套：`.gitattributes`（统一 LF）、`.gitignore`、Maven Wrapper（`mvnw`）、`docker-compose.yml`。前两项已就位，`mvnw` 和本项目 `docker-compose.yml` 由 P1-1 补齐。
- 文件名不做"仅大小写"改名；不硬编码绝对路径；中间件全容器化；`.sh` 用 WSL/Git Bash。

## 本项目

尚无代码与容器；P1-1 落地后在此补充 compose、启动、导入与冒烟方式。
