# AiStudentJobAgent

**基于 AI 的大学生就业服务智能体开发**

2024 级《软件工程》课程期末团队项目

## 一、当前状态

项目当前处于**基础工程与公共规范落地阶段**。

当前仓库包含：

- 根目录项目说明和 Git 配置。
- `backend/` Spring Boot 基础工程：统一响应、分页、异常、JWT 基础过滤器和健康检查。
- `frontend/` Vue 3 基础工程：请求封装、路由、Pinia、公共组件和联调首页。
- `deploy/sql/` 平台公共基础数据表 SQL。
- `docs/` 下的需求、设计、接口、数据库、规范、部署和操作文档。
- `docs/figures/` 下的设计图。

当前仓库尚不包含：

- 可运行的 Docker Compose 环境。
- 六个业务模块的页面和接口。
- 已初始化并验证的 MySQL 数据库。
- 业务登录、四角色完整授权和数据范围校验。
- 已实现、已联调或已上线的业务功能。

本文档中的功能、接口、表结构和操作流程均为后续开发基线，不代表已经完成。

## 二、项目定位

AiStudentJobAgent 面向学生、辅导员、企业 HR 和院系管理员，规划提供以下能力：

1. 用户注册登录、RBAC 权限和数据范围隔离。
2. 学生档案、简历上传解析和 AI 简历诊断。
3. 岗位发布、MySQL 基础检索、智能匹配和岗位申请。
4. 实习申请、轻量多级审批、实习日志和三方评价。
5. AI 面试问题生成、回答分析、三维评分和历史报告。
6. 政策知识库、RAG 问答、来源引用和就业数据看板。

权限和流程设计参考企业级 RBAC 与流程管理思想，由项目自主实现，不宣称接入金蝶云·苍穹。

## 三、技术方案

### 3.1 前端

| 技术 | 用途 |
| --- | --- |
| Vue 3 | 前端框架 |
| TypeScript | 类型系统 |
| Vite | 构建与开发服务器 |
| Element Plus | 唯一基础 UI 组件库 |
| Element Plus Icons | 统一图标 |
| Pinia | 状态管理 |
| Vue Router | 路由 |
| Axios | HTTP 请求 |
| ECharts | 图表展示 |

### 3.2 后端

| 技术 | 用途 |
| --- | --- |
| Java 17 | 开发语言 |
| Spring Boot 3.5.x | 应用框架 |
| Spring Security | 认证与权限 |
| JWT | 无状态令牌 |
| MyBatis-Plus | 数据访问 |
| Maven | 依赖和构建 |

### 3.3 数据与中间件

| 技术 | 状态与用途 |
| --- | --- |
| MySQL 8 | 第一阶段正式业务数据库和基础检索 |
| DBeaver | 数据库管理工具 |
| Redis 7 | 按业务需要使用的缓存 |
| Kafka | 按业务需要接入的异步消息基础设施 |
| Elasticsearch + IK | 后续可选检索方案，非第一阶段必选 |

MySQL 是唯一业务主数据源。Redis、Kafka 和 Elasticsearch 不得为了展示技术而强制用于所有模块。

### 3.4 AI 与部署

- AI 客户端统一采用 OpenAI 兼容协议封装。
- 简历诊断、岗位匹配和 AI 面试使用 AI 能力。
- 政策问答采用 RAG 设计。
- AI 结果必须区分 `AI`、`RULE` 或 `HYBRID` 来源，不得把规则结果冒充大模型输出。
- API Key、数据库密码和邮箱授权码只能通过环境变量或本机未跟踪配置提供。
- 目标部署方案为 Docker Compose + Nginx，当前尚未配置。

## 四、目标目录结构

以下为目标结构，目录尚未全部创建。不得为了形式创建大量空目录。

```text
AiStudentJobAgent/
├── backend/
│   └── src/main/java/com/campus/jobagent/
│       ├── common/
│       ├── config/
│       ├── security/
│       ├── agent/
│       └── modules/
│           ├── auth/
│           ├── user/
│           ├── resume/
│           ├── job/
│           ├── internship/
│           ├── interview/
│           ├── policy/
│           └── dashboard/
├── frontend/
│   └── src/
│       ├── api/
│       ├── assets/
│       ├── components/
│       │   ├── common/
│       │   ├── layout/
│       │   └── charts/
│       ├── layouts/
│       ├── router/
│       ├── stores/
│       ├── styles/
│       ├── types/
│       ├── utils/
│       └── views/
│           ├── auth/
│           ├── resume/
│           ├── job/
│           ├── internship/
│           ├── interview/
│           ├── policy/
│           └── dashboard/
├── deploy/
│   └── sql/
├── docs/
│   └── figures/
└── README.md
```

## 五、团队与分支

团队共 6 人，组长负责公共架构、公共组件、代码审核和系统集成。

| 分支 | 负责人或用途 |
| --- | --- |
| `main` | 稳定主分支，组长维护 |
| `feature/auth-rbac` | 用户、权限与整体架构 |
| `feature/resume` | 智能简历 |
| `feature/job-matching` | 岗位匹配与申请 |
| `feature/internship` | 实习管理与工作流 |
| `feature/ai-interview` | AI 面试训练 |
| `feature/policy-dashboard` | 政策问答与就业数据 |

协作规则：

- 成员在个人功能分支开发。
- 禁止直接向 `main` 提交业务代码。
- 所有合并通过 Pull Request，由组长审核和验证。
- 公共组件、公共配置、公共接口和数据库公共结构变更必须先沟通。
- 当前仓库实际只有 `main`，功能分支将在代码工程落地时创建。

## 六、基础启动

### 后端

1. 将 `.env.example` 复制为本机 `.env`，填写本机数据库配置和长度不少于 32 字节的 `JWT_SECRET`。
2. 在 IDEA 中将环境变量注入 Spring Boot 启动配置。
3. 在 `backend/` 目录使用 Maven 编译并启动。
4. 健康检查：`GET http://localhost:8080/api/v1/health`。

### 前端

```bash
cd frontend
npm install
npm run dev
```

开发服务器默认地址为 `http://localhost:5173`，`/api` 请求代理到 `http://localhost:8080`。

### 数据库

在 DBeaver 中按顺序执行：

```text
deploy/sql/01-create-database.sql
deploy/sql/02-create-tables.sql
deploy/sql/03-init-basic-data.sql
```

当前仓库不自动执行 SQL，也不会修改本机现有数据库。

## 七、项目文档

| 文档 | 内容 |
| --- | --- |
| [docs/README.md](docs/README.md) | 文档总索引和当前设计状态 |
| [01 项目开发规范](docs/01-项目开发规范.md) | 技术栈、目录、命名、公共组件和 Git 规范 |
| [02 系统功能分析说明书](docs/02-系统功能分析说明书.md) | 用户角色、业务需求、流程和验收标准 |
| [03 系统接口设计文档](docs/03-系统接口设计文档.md) | `/api/v1` 接口规划 |
| [04 系统详细设计](docs/04-系统详细设计.md) | 总体架构、模块设计、工作流、AI 和设计图索引 |
| [05 数据库设计说明](docs/05-数据库设计说明.md) | 候选数据模型、关系、权限和索引 |
| [06 系统安装部署文档](docs/06-系统安装部署文档.md) | 目标环境和部署框架 |
| [07 系统操作说明书](docs/07-系统操作说明书.md) | 四类角色的目标操作流程 |
| [08 数据字典-数据项表](docs/08-数据字典-数据项表.md) | 候选字段、状态码和约束 |
| [09 公共组件使用规范](docs/09-公共组件使用规范.md) | 公共组件职责、Props、Emits 和示例 |

## 八、统一约定

- API 前缀：`/api/v1`。
- 统一响应：`{ "code": 200, "message": "success", "data": {} }`。
- 分页参数：`page`、`size`。
- JSON 字段：小驼峰。
- 数据库表与字段：小写下划线。
- 角色编码：`STUDENT`、`COUNSELOR`、`HR`、`COLLEGE_ADMIN`。

项目代码和数据库尚未创建，任何实现状态均以后续代码、SQL、测试记录和实际运行结果为准。
