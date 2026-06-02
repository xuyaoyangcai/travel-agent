# GitLab Runner CI/CD 搭建与配置说明

## 1. 背景与目标

本项目为“智能旅行规划 Agent 系统”，采用前后端分离架构：

- 前端：Vue 3 + Vite
- 后端：Spring Boot + Maven
- 部署服务器：阿里云 ECS Ubuntu 22.04
- Web 服务：Nginx
- 后端运行方式：systemd 管理 Spring Boot jar
- CI/CD 工具：GitLab Runner

本次 CI/CD 建设目标是在代码合并或推送到默认分支后，自动完成后端测试、后端打包、前端构建，并将最新版本自动部署到公网 ECS 服务器，可以通过公网地址访问最新项目。

项目公网访问地址：

```text
http://8.136.216.70
```

## 2. GitLab Runner 方案选择

本小组选择 GitLab Runner 作为 CI/CD 工具。选择原因如下：

- GitLab Runner 可以直接读取项目根目录下的 `.gitlab-ci.yml` 文件，流水线脚本随项目代码一同管理。
- 每次推送到默认分支后，GitLab 可以自动触发流水线。
- GitLab 页面可以保留完整构建记录，便于助教检查。
- Runner 支持 Docker executor，能够在统一的镜像环境中执行 Maven、npm、SSH 部署等任务。

本项目的流水线脚本位置：

```text
.gitlab-ci.yml
```

## 3. GitLab Runner 基本配置

本小组配置了 GitLab Runner，并将其注册到项目所在 GitLab。Runner 使用 Docker executor 执行流水线任务。

Runner 信息如下：

```text
Runner 名称：my-windows-runner
执行器：Docker executor
触发分支：master / main
```

由于 Runner 需要拉取 Docker 镜像，为避免访问 Docker Hub 不稳定导致构建失败，Runner 所在机器配置了 Docker 镜像加速。配置完成后，可以正常拉取 Maven、Node、Python、Alpine 等构建镜像。

流水线中使用的主要镜像包括：

```text
maven:3.8.5-openjdk-17
node:18-alpine
python:3.10-slim
alpine:3.20
```

## 4. 服务器部署环境准备

项目部署在阿里云 ECS 上，服务器基础信息如下：

```text
操作系统：Ubuntu 22.04.5 LTS
公网 IP：8.136.216.70
后端端口：8080
前端访问端口：80
部署目录：/opt/travel-agent
```

服务器安装了以下运行环境：

```text
OpenJDK 17
Nginx
curl
unzip
```

后端服务通过 systemd 管理，服务名称为：

```text
travel-agent.service
```

服务文件位置：

```text
/etc/systemd/system/travel-agent.service
```

后端 jar 部署位置：

```text
/opt/travel-agent/backend/travel-agent-0.0.1-SNAPSHOT.jar
```

前端静态文件部署位置：

```text
/opt/travel-agent/frontend/dist
```

Nginx 将 `/api/` 请求反向代理到后端：

```text
http://127.0.0.1:8080/api/
```

同时 Nginx 关闭代理缓冲，以支持 SSE 流式输出。

## 5. SSH 自动部署配置

为了让 GitLab Runner 能够自动上传构建产物到 ECS，本小组为 CI/CD 单独生成了一组 SSH 密钥。

本地生成 SSH Key 的命令如下：

```bash
ssh-keygen -t ed25519 -C "gitlab-ci-travel-agent-deploy" -f ~/.ssh/travel_agent_gitlab_ci
```

生成后得到：

```text
travel_agent_gitlab_ci      私钥，配置到 GitLab CI/CD Variables
travel_agent_gitlab_ci.pub  公钥，配置到 ECS 的 authorized_keys
```

将公钥追加到 ECS：

```bash
mkdir -p ~/.ssh
nano ~/.ssh/authorized_keys
chmod 700 ~/.ssh
chmod 600 ~/.ssh/authorized_keys
```

本地通过如下命令验证免密登录成功：

```bash
ssh -i ~/.ssh/travel_agent_gitlab_ci root@8.136.216.70
```

## 6. GitLab CI/CD Variables 配置

为避免将服务器登录信息直接写入 `.gitlab-ci.yml`，本小组在 GitLab 项目中配置了 CI/CD Variables。

配置路径：

```text
项目页面 -> Settings -> CI/CD -> Variables
```

配置的变量如下：

| 变量名 | 说明 |
| --- | --- |
| `ECS_HOST` | ECS 公网 IP，值为 `8.136.216.70` |
| `ECS_USER` | ECS 登录用户，值为 `root` |
| `ECS_SSH_PRIVATE_KEY` | GitLab Runner 自动部署使用的 SSH 私钥 |
| `DEPLOY_PATH` | ECS 上的部署目录，值为 `/opt/travel-agent` |

其中 `ECS_SSH_PRIVATE_KEY` 为多行私钥内容，不在流水线日志中输出。

## 7. Pipeline 阶段设计

本项目 CI/CD 流水线包含四个阶段：

```yaml
stages:
  - test
  - security
  - build
  - deploy
```

各阶段说明如下：

| 阶段 | 作业 | 说明 |
| --- | --- | --- |
| `test` | `backend-test` | 执行后端 Maven 测试 |
| `security` | `secret-scan` | 执行密钥扫描，输出风险报告 |
| `build` | `backend-build` | 打包 Spring Boot 后端 jar |
| `build` | `frontend-build` | 构建 Vite 前端 dist |
| `deploy` | `deploy-production` | 上传构建产物到 ECS 并重启服务 |

## 8. 国内镜像源配置

课程要求能够将 Maven / Gradle / 前端构建工具定义的依赖下载地址修改为国内镜像服务器。本项目在流水线中分别配置了 Maven 和 npm 国内镜像。

### 8.1 Maven 国内镜像

后端测试和后端构建阶段使用阿里云 Maven 镜像：

```xml
<mirror>
  <id>aliyun</id>
  <name>Aliyun Maven</name>
  <url>https://maven.aliyun.com/repository/public</url>
  <mirrorOf>central</mirrorOf>
</mirror>
```

该配置在流水线运行时写入：

```text
$HOME/.m2/settings.xml
```

### 8.2 npm 国内镜像

前端构建阶段使用 npmmirror：

```bash
npm config set registry https://registry.npmmirror.com
```

## 9. 自动部署流程

当代码推送到 `master` 或 `main` 分支时，GitLab 自动触发流水线。流水线成功通过测试和构建后，执行 `deploy-production` 作业。

部署作业主要步骤如下：

1. 安装 SSH 客户端。
2. 从 GitLab CI/CD Variables 中读取 SSH 私钥。
3. 通过 `ssh-keyscan` 写入 ECS 主机指纹。
4. 创建服务器部署目录。
5. 上传后端 jar 到：

```text
/opt/travel-agent/backend/
```

6. 删除旧的前端 dist。
7. 上传新的前端 dist 到：

```text
/opt/travel-agent/frontend/
```

8. 设置前端文件权限：

```bash
chmod -R 755 /opt/travel-agent/frontend
```

9. 重启后端服务：

```bash
systemctl restart travel-agent
```

10. 重载 Nginx：

```bash
systemctl reload nginx
```

因此，每次默认分支更新后，ECS 上都会自动运行最新代码。

## 10. 构建结果验证

### 10.1 GitLab 流水线验证

GitLab 流水线页面可以看到完整的构建记录。最近一次流水线状态为“已通过”，说明 test、security、build、deploy 阶段均已执行完成。

### 10.2 ECS 文件更新时间验证

在 ECS 上执行：

```bash
ls -lh /opt/travel-agent/backend/travel-agent-0.0.1-SNAPSHOT.jar
```

可以看到后端 jar 已经在流水线运行时间更新，说明 GitLab Runner 已经将最新后端构建产物上传到 ECS。

### 10.3 后端服务重启验证

在 ECS 上执行：

```bash
systemctl status travel-agent
```

可以看到服务处于运行状态，并且启动时间与流水线部署时间一致，说明流水线执行了后端服务重启，新版本 jar 已经被运行。

### 10.4 公网访问验证

浏览器访问：

```text
http://8.136.216.70
```

可以打开 SmartPath 智能旅行规划 Agent 系统首页。登录后输入旅行需求，可以看到 Agent 推理过程和最终行程方案，说明前端、后端、Nginx 反向代理和 SSE 流式接口均可正常工作。

