# 智能旅行规划 Agent 系统

基于 LLM 的智能旅行助手，支持多轮对话旅行规划、RAG 知识增强和自动化评测。

## 功能特性

- **多轮对话规划** — 与用户进行多轮交互，逐步细化旅行计划
- **RAG 知识增强** — 集成苏州园林等景点知识库，提供精准的景点推荐
- **上下文工程** — 智能管理对话上下文，支持长对话记忆与摘要
- **多 Agent 策略** — 内置基础规划 Agent 和增强规划 Agent 两种策略
- **评测数据集** — 支持构建评测集、批量运行评测任务、自动打分
- **工具集成** — 接入高德地图、和风天气等 API，提供实时位置与天气信息
- **Docker 部署** — 前后端均支持 Docker 容器化部署

## 技术栈

| 层级 | 技术 |
|------|------|
| 后端框架 | Spring Boot 3 |
| 前端框架 | Vue 3 + Vite |
| 数据库 | MySQL 8 |
| LLM | DeepSeek Chat API |
| 向量检索 | 内置 Embedding + 余弦相似度 |
| 部署 | Docker + GitLab CI/CD |

## 项目结构

```
├── Travel_Agent_backend/     # Spring Boot 后端
│   ├── src/main/java/.../config/       # 配置（CORS, Security）
│   ├── src/main/java/.../controller/   # REST API 控制器
│   ├── src/main/java/.../service/      # 业务逻辑层
│   ├── src/main/java/.../po/           # 数据实体
│   ├── src/main/java/.../repository/   # 数据访问层
│   ├── ragas/                          # RAGAS 评测脚本
│   └── Dockerfile
├── Travel_Agent_front_end/  # Vue 3 前端
│   ├── src/pages/           # 页面组件
│   ├── src/components/      # 通用组件
│   ├── src/api/             # API 调用层
│   └── Dockerfile
├── 智能旅行规划Agent系统-完整API文档v2.0.pdf
└── 迭代二文档/
```

## 快速开始

### 环境要求

- JDK 17+
- Node.js 18+
- MySQL 8.0+
- Maven 3.6+

### 后端启动

```bash
cd Travel_Agent_backend

# 配置环境变量（或修改 application.yml 中的默认值）
export MYSQL_HOST=your_mysql_host
export MYSQL_USER=your_mysql_user
export MYSQL_PASSWORD=your_mysql_password
export DEEPSEEK_API_KEY=your_deepseek_key
export ALIYUN_ACCESS_KEY_ID=your_oss_key
export ALIYUN_ACCESS_KEY_SECRET=your_oss_secret
export AMAP_API_KEY=your_amap_key
export QWEATHER_API_KEY=your_qweather_key

mvn spring-boot:run
```

### 前端启动

```bash
cd Travel_Agent_front_end
npm install
npm run dev
```

### Docker 部署

```bash
# 后端
cd Travel_Agent_backend
docker build -t travel-agent-backend .
docker run -p 8080:8080 --env-file .env travel-agent-backend

# 前端
cd Travel_Agent_front_end
docker build -t travel-agent-frontend .
docker run -p 3000:80 travel-agent-frontend
```

## API 文档

完整 API 文档见 [智能旅行规划Agent系统-完整API文档v2.0.pdf](./智能旅行规划Agent系统-完整API文档v2.0.pdf)
