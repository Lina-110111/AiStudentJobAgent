# AiStudentJobAgent

**基于 AI 的大学生就业服务智能体开发**

2024 级《软件工程》课程期末团队项目

## 一、当前状态

项目当前处于**认证与用户权限模块前后端联调阶段**。

当前仓库包含：

- 根目录项目说明和 Git 配置。
- `backend/` Spring Boot 后端工程：统一响应、分页、异常、JWT、数据库会话、
  RBAC 动态权限、认证接口、用户管理接口、数据范围和审计基础。
- 角色分页、详情、角色权限和权限树的只读后端接口。
- `frontend/` Vue 3 工程：认证状态、路由守卫、权限菜单、登录注册、
  个人资料、用户管理、角色详情和只读权限树页面。
- `deploy/sql/` 基础表、认证 RBAC 和用户管理权限增量 SQL。
- `docs/` 下的需求、设计、接口、数据库、规范、部署和操作文档。
- `docs/figures/` 下的设计图。

当前仓库尚不包含：

- 可运行的 Docker Compose 环境。
- 用户与权限之外五个业务模块的前后端实现。
- 角色权限修改和用户角色/数据范围分配页面。
- 已联调或已上线的完整业务系统。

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
- `feature/auth-rbac` 已包含认证、RBAC 和用户管理后端代码，当前尚未提交为最终合并版本。

## 六、本地开发环境配置与启动

> 以下内容以当前仓库实际配置为准。仓库后续新增 Docker Compose 或中间件配置时，
> 应先重新核对端口、环境变量和服务依赖，再更新本说明。

### 6.1 项目环境要求

| 环境 | 当前项目要求或说明 |
| --- | --- |
| JDK | 安装 JDK 17，`pom.xml` 的 `java.version` 为 17 |
| Spring Boot | 3.5.6 |
| Maven | 推荐 Maven 3.9.x，或使用 IDEA 自带 Maven；项目没有 Maven Wrapper |
| Node.js | Vite 8.4.2 的引擎要求为 `^20.19.0 || >=22.12.0` |
| npm | 随 Node.js 安装，使用 `frontend/package-lock.json` |
| MySQL | MySQL 8 |
| DBeaver | 用于连接、检查和初始化本地 MySQL |
| Git | 用于功能分支与 Pull Request 协作 |
| IntelliJ IDEA | 后端开发与运行 |
| Docker Desktop | 当前仓库没有 Compose 文件，因此当前不是后端启动的必需依赖 |
| Redis 7 | 已接入：Spring Data Redis 旁路缓存、公开接口分布式限流，以及图形/邮箱验证码凭证的 Redis 存储（DB 保留审计兜底）；Compose 提供 redis:7-alpine（宿主 6378 → 容器 6379） |
| Kafka | 当前后端尚未配置或依赖 |
| Elasticsearch + IK | 当前后端尚未配置或依赖 |

安装后在 PowerShell 中检查：

```powershell
java -version
javac -version
mvn -version
node -v
npm -v
git --version
docker --version
docker compose version
```

说明：

- `java -version` 必须显示 JDK 17。如果电脑同时安装多个 JDK，需要同时在环境和
  IDEA Project SDK 中选择 17。
- 如果 `mvn -version` 无法执行，可使用 IDEA 自带 Maven，或自行安装 Maven 3.9.x。
- 如果 `docker` 不存在，不影响当前后端启动，因为仓库尚无 Docker Compose 配置。
- 当前 `frontend/package.json` 没有单独声明 `engines`，但已安装的 Vite 8.4.2
  明确要求 Node `^20.19.0 || >=22.12.0`。团队建议统一使用兼容的 Node LTS 版本。

### 6.2 当前实际端口和环境变量

后端 `application.yml` 中实际读取：

| 环境变量 | 默认值 | 用途 |
| --- | --- | --- |
| `SERVER_PORT` | `8080` | 后端 HTTP 端口 |
| `DB_URL` | `jdbc:mysql://localhost:3306/ai_student_job_agent?...` | MySQL JDBC 地址 |
| `DB_USERNAME` | `root` | MySQL 用户名 |
| `DB_PASSWORD` | 空 | MySQL 密码，必须由开发者本机提供 |
| `JWT_SECRET` | 空 | JWT HMAC 签名密钥 |
| `JWT_EXPIRE_MINUTES` | `720` | JWT 有效分钟数 |
| `JWT_ISSUER` | `ai-student-job-agent` | JWT issuer |
| `APP_SECURITY_HMAC_SECRET` | 无有效默认值 | 验证码、邮箱、JTI 等数据 HMAC 密钥 |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | 后端允许的前端来源 |

前端实际读取：

| 环境变量 | 默认值 | 用途 |
| --- | --- | --- |
| `VITE_API_BASE_URL` | `/api/v1` | Axios API 基础路径 |
| `VITE_PROXY_TARGET` | `http://localhost:8080` | Vite `/api` 开发代理目标 |

当前本机访问地址：

| 服务 | 宿主机地址 |
| --- | --- |
| 前端 Vite | `http://localhost:5173` |
| 后端 Spring Boot | `http://localhost:8080` |
| 后端健康检查 | `http://localhost:8080/api/v1/health` |
| MySQL | `localhost:3306` |
| MySQL 数据库 | `ai_student_job_agent` |

Redis 已纳入 Compose：容器内部 `redis:6379`，宿主机映射 `6378:6379`。Kafka、Elasticsearch
暂无确认地址和端口，不要自行假设 `9092` 或 `9200` 已经启用。

`.env.example` 是配置示例，不包含真实密码。Spring Boot 默认不会自动读取根目录
`.env`，因此必须把变量注入 IDEA Run Configuration 或当前 PowerShell 会话。
前端 Vite 的 `envDir` 指向仓库根目录，可以读取根目录 `.env` 中的
`VITE_*` 配置。

### 6.3 Docker 基础服务现状

当前仓库没有以下文件：

```text
docker-compose.yml
docker-compose.yaml
compose.yml
Dockerfile
```

因此目前**没有可执行的“一键启动基础服务”命令**，也无法确认容器名称、内部端口、
宿主机端口映射、健康检查和数据卷。

当前本地开发方式：

1. 使用本机安装的 MySQL 8。
2. 使用 DBeaver 连接和检查数据库。
3. Redis 已接入缓存与限流，随 Compose 启动；Kafka、Elasticsearch 按需启动。
4. 后续如果团队增加 Docker Compose 文件，应先核对实际文件后再执行容器命令。

不要在缺少 Compose 文件时执行 `docker compose up` 并假设服务已经创建。

### 6.4 JWT 与 HMAC 密钥配置

后端同时需要两个本地密钥：

- `JWT_SECRET`：JWT 签名，至少 32 个 UTF-8 字节。
- `APP_SECURITY_HMAC_SECRET`：验证码、邮箱、JTI 等 HMAC，至少 32 个 UTF-8 字节。

`APP_SECURITY_HMAC_SECRET` 缺失或不足 32 字节时，后端启动会失败；修改 HMAC 或 JWT
密钥后，已有 JWT 和数据库会话可能不再有效，需要重新登录。

每个开发者必须生成自己的独立密钥。Windows PowerShell 生成示例：

```powershell
function New-DevSecret {
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $secret = [Convert]::ToBase64String($bytes)
    $rng.Dispose()
    return $secret
}

$env:JWT_SECRET = New-DevSecret
$env:APP_SECURITY_HMAC_SECRET = New-DevSecret
```

两次调用会生成不同密钥，不要将 JWT 密钥和 HMAC 密钥混用。

#### IDEA 配置

1. 打开 `Run` → `Edit Configurations`。
2. 选择 `JobAgentApplication` 运行配置。
3. 找到 `Environment variables`。
4. 添加：

```text
DB_USERNAME=root;DB_PASSWORD=你的本机MySQL密码;JWT_SECRET=你的本机JWT密钥;APP_SECURITY_HMAC_SECRET=你的本机HMAC密钥
```

5. 保存并重新启动后端。

如果使用命令行启动，必须在当前 PowerShell 会话设置：

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "你的本机MySQL密码"
$env:JWT_SECRET = New-DevSecret
$env:APP_SECURITY_HMAC_SECRET = New-DevSecret
```

要求：

- 真实密钥只保存在开发者本机。
- 不写入 README、Git、群聊、截图或共享运行配置。
- 不复制项目负责人的密钥。
- 不把 `.env`、IDEA 私有运行配置或数据库密码提交到仓库。

### 6.5 MySQL 配置与检查

当前后端默认配置：

```text
地址：localhost
端口：3306
数据库：ai_student_job_agent
用户名：root
密码来源：DB_PASSWORD
```

应用配置中的密码表达式是 `${DB_PASSWORD:}`，冒号后的默认值为空。因此没有设置
`DB_PASSWORD` 时会以空密码连接，常见错误为：

```text
Access denied for user 'root'@'localhost' (using password: NO)
```

这表示应用没有拿到数据库密码，不是 MySQL Connector 版本问题。解决方法：

1. 确认本机 `root` 用户的真实密码。
2. 在 IDEA 环境变量或当前 PowerShell 会话设置 `DB_PASSWORD`。
3. 重启后端。

如果需要使用其他用户名、密码、端口或 JDBC 地址，应同时设置：

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "你的本机MySQL密码"
$env:DB_URL = "jdbc:mysql://localhost:3306/ai_student_job_agent?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
```

不要将真实密码写入 README、源码或 Git。

#### DBeaver 验证

1. 新建 MySQL 8 连接。
2. Host 填 `localhost`，Port 填 `3306`。
3. Database 填 `ai_student_job_agent`。
4. Username 填本机 MySQL 用户，默认配置为 `root`。
5. Password 填对应本机密码。
6. 点击 `Test Connection`，再连接数据库。

如果数据库和服务表尚未创建，应由团队按以下顺序在 DBeaver 执行脚本：

```text
deploy/sql/01-create-database.sql
deploy/sql/02-create-tables.sql
deploy/sql/03-init-basic-data.sql
deploy/sql/04-auth-rbac.sql
deploy/sql/05-user-management-permissions.sql
```

脚本的实际执行状态以团队数据库为准。当前仓库没有默认用户或默认管理员账号，
不能假定存在可直接登录的演示账号。

如果本机安装了 MySQL 客户端，可以检查版本：

```powershell
mysql --host=127.0.0.1 --port=3306 --user=root -p -e "SELECT VERSION() AS mysql_version;"
```

`-p` 会提示输入密码，不要把密码直接写在命令中。

### 6.6 IDEA 启动后端

1. 使用 IDEA 打开仓库根目录。
2. 打开 `File` → `Project Structure` → `Project`。
3. 将 Project SDK 设置为 JDK 17。
4. 将 Project language level 设置为 17。
5. 打开 `Settings` → `Build, Execution, Deployment` → `Build Tools` → `Maven`。
6. Maven 可选择 IDEA Bundled Maven，或本地 Maven 3.9.x。
7. 在 `Maven` → `Runner` 中确认 JRE 为 17。
8. 配置 `DB_USERNAME`、`DB_PASSWORD`、`JWT_SECRET`、
   `APP_SECURITY_HMAC_SECRET`。
9. 运行：

```text
backend/src/main/java/com/campus/jobagent/JobAgentApplication.java
```

也可以通过 PowerShell 启动：

```powershell
cd backend
mvn spring-boot:run
```

启动成功时通常可以看到 Tomcat 监听 8080 的日志。更可靠的检查方式是：

```powershell
Invoke-RestMethod http://localhost:8080/api/v1/health
```

预期返回 `code=200`，数据中的 `status` 为 `UP`。

注意：健康检查只表示后端 HTTP 服务可访问，不等同于数据库连接一定成功。数据库
异常仍需通过启动日志、DBeaver 或实际业务接口检查。

### 6.7 启动前端

在 PowerShell 中：

```powershell
cd frontend
npm install
npm run dev
```

访问：

```text
http://localhost:5173
```

Vite 开发服务器端口为 `5173`，`/api` 代理到
`VITE_PROXY_TARGET`，默认是 `http://localhost:8080`。

前端要求后端先启动。若代理目标被修改，需要同步保证后端实际端口和
`VITE_PROXY_TARGET` 一致。

构建检查：

```powershell
npm run typecheck
npm run build
```

### 6.8 完整启动顺序

1. 确认当前代码和分支，拉取团队最新允许的分支内容。
2. 启动本机 MySQL 8；如果未来仓库提供 Docker Compose，再按更新后的 README 启动
   基础容器。
3. 在 DBeaver 检查 `ai_student_job_agent` 数据库和所需表。
4. 在 IDEA 配置 JDK 17、Maven、Runner JRE 和本机环境变量。
5. 启动 `JobAgentApplication`。
6. 访问 `/api/v1/health` 确认后端可访问。
7. 在 `frontend/` 执行 `npm install` 和 `npm run dev`。
8. 浏览器打开 `http://localhost:5173`。
9. 使用数据库中已有且状态启用的账号测试登录。
10. 测试注册前先确认邮箱验证码发送服务可用；当前默认邮件通道未配置，发送接口
    可能返回 HTTP 503。

## 七、常见问题

| 问题 | 排查方向 |
| --- | --- |
| 启动提示缺少 `APP_SECURITY_HMAC_SECRET` | 在 IDEA 环境变量或当前 PowerShell 会话设置至少 32 字节的 HMAC 密钥，并重启 |
| JWT 签发失败 | 检查 `JWT_SECRET` 是否配置且至少 32 字节 |
| MySQL `using password: NO` | 配置 `DB_PASSWORD`；不要只复制 `.env.example` 而不注入环境变量 |
| MySQL `Access denied` | 核对用户名、密码、用户权限；默认用户为 `root`，但本机可能不同 |
| MySQL 连接失败 | 检查 MySQL 是否启动、3306 是否监听、数据库是否存在、`DB_URL` 是否正确 |
| Redis 连接失败 | 后端对 Redis 故障做了降级：缓存读取回源数据库、限流故障放行；检查 `REDIS_HOST/REDIS_PORT/REDIS_PASSWORD` 与 6378 端口监听 |
| Kafka 连接失败 | 当前后端没有 Kafka 配置和依赖；不要假设 9092 已经属于本项目 |
| Elasticsearch 连接失败 | 当前后端没有 Elasticsearch 配置和依赖；不要假设 9200 已经启用 |
| 8080 端口被占用 | 使用 `Get-NetTCPConnection -LocalPort 8080` 检查占用进程，确认后再调整 `SERVER_PORT` |
| 5173 端口被占用 | 检查 `Get-NetTCPConnection -LocalPort 5173`，或修改 Vite 启动端口配置 |
| `node`/`npm` 版本错误 | 检查 Node 是否满足 Vite 8.4.2 的 `^20.19.0 || >=22.12.0` |
| 前端网络请求失败 | 检查后端是否启动、`VITE_PROXY_TARGET`、`VITE_API_BASE_URL` 和 CORS 配置 |
| 登录后立即失效 | 检查 JWT/HMAC 密钥是否被更换，必要时重新登录 |
| 注册提示邮件服务不可用 | 当前默认邮件发送通道未接入，邮箱验证码接口可能返回 503，不应伪造注册成功 |
| 注册缺少班级列表 | 当前没有公开班级列表接口，只能填写管理员提供的班级 ID |

## 八、团队协作与环境安全

- 每名队员必须使用自己的本地数据库密码、JWT 密钥和 HMAC 密钥。
- `.env`、真实数据库密码、JWT/HMAC 密钥和共享运行配置不得提交到 Git。
- 不把密钥发到群聊、README、Issue、PR 或截图中。
- 不随意修改公共接口、环境变量名称、端口和数据库结构。
- 开发前先同步最新的 `main`，再更新自己的个人功能分支。
- 各成员在既定功能分支开发，通过 Pull Request 合并；不直接向 `main` 提交业务代码。
- 公共配置、公共组件、数据库公共结构的变更必须先与组长沟通。
- 发现本机配置问题时只修改自己的本地环境，不要把个人路径或密码写入仓库。

## 九、项目文档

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

## 十、统一约定

- API 前缀：`/api/v1`。
- 统一响应：`{ "code": 200, "message": "success", "data": {} }`。
- 分页参数：`page`、`size`。
- JSON 字段：小驼峰。
- 数据库表与字段：小写下划线。
- 角色编码：`STUDENT`、`COUNSELOR`、`HR`、`COLLEGE_ADMIN`。

当前实现状态以后端代码、SQL、测试记录和实际运行结果为准；未联调功能不得标记为完成。
