# 智能简历模块测试资产（成员2）

本目录只放本模块的接口测试与端到端测试，不改动 `frontend`、`backend` 的构建配置和依赖，其他成员可并行开发互不干扰。

```
tests/resume/
├── postman/                       # 接口测试（黑盒），Postman / Newman
│   ├── AiStudentJobAgent-简历模块.postman_collection.json
│   ├── local.postman_environment.json
│   └── fixtures/                  # 正向 TXT 简历、负向非法文件
└── e2e/                           # 端到端测试（黑盒），Playwright
    ├── package.json               # 独立依赖，不并入 frontend
    ├── playwright.config.ts
    └── tests/
        ├── support/               # 登录、验证码求解、造数据与清理
        ├── resume-flow.spec.ts
        └── resume-permission.spec.ts
```

## 一、前置条件

1. MySQL 8（本机联调库 `127.0.0.1:3307`，库名 `ai_student_job_agent`）已建库并执行 `deploy/sql/01–05`、`15`、`16`。
2. 后端已启动：`http://localhost:8080`。
3. 前端已启动：`http://localhost:5173`（端到端测试需要）。
4. 演示账号：`student_demo / Student@123`（学生）、`counselor_demo / Student@123`（辅导员）。
   账号不存在时，用 `sys_user` 表补一条并绑定班级即可，不要改公共 SQL 脚本。

## 二、接口测试（Postman / Newman）

```bash
cd tests/resume/postman
npm i -g newman newman-reporter-htmlextra        # 首次
npx newman run "AiStudentJobAgent-简历模块.postman_collection.json" \
  -e local.postman_environment.json -r cli,json,htmlextra \
  --reporter-json-export results/newman-report.json \
  --reporter-htmlextra-export results/newman-report.html
```

- 结果文件写到 `results/`，该目录不进仓库（见 `.gitignore`）。
- 集合内脚本会自动获取算术验证码并算出答案，无需手工填验证码。
- 用例按顺序依赖：验证码 → 登录 → 上传 → 解析 → 诊断 → 编辑 → 权限与异常。
- 想在图形界面里演示，把两个 JSON 导入 Postman：选择 `local` 环境 → 打开集合 → Run Collection 即可，界面同样会显示每条断言。

覆盖范围：认证与鉴权 5 条、上传与解析 7 条、AI 诊断 2 条、模板与编辑 3 条、权限与异常 9 条，共 26 个请求 / 80 条断言。

## 三、端到端测试（Playwright）

```bash
cd tests/resume/e2e
npm install
npx playwright test                # 无头跑，默认用本机 Edge（channel=msedge）
npx playwright test --headed       # 需要肉眼演示时用这个
npx playwright show-report         # 打开 HTML 报告
```

可调环境变量：

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `E2E_BASE_URL` | `http://localhost:5173` | 前端地址 |
| `E2E_API_BASE` | `http://localhost:8080` | 后端地址（用例造数据用） |
| `E2E_CHANNEL` | `msedge` | 浏览器通道，可改 `chrome` / `chromium` |
| `E2E_HEADED` | 空 | 设为任意值则显示浏览器窗口 |

用例清单：

1. `resume-flow.spec.ts`：学生端完整闭环 —— 登录 → 上传（自动解析）→ 详情断言 → AI 诊断 → 在线编辑保存新版本 → 查看历史版本 → 重新解析 → 预览原文件 → 删除。
2. `resume-permission.spec.ts`：辅导员未指定学生时的提示与按钮隐藏；按 `?studentId=` 只读查看学生简历且无编辑/诊断入口。

用例会自己清理造出来的数据（详情用例删除简历，权限用例在 `finally` 中调接口删除），可重复运行。

## 四、常见问题

| 现象 | 处理 |
| --- | --- |
| `newman: could not find ... reporter` | 在 `postman` 目录执行 `npm i -g newman-reporter-htmlextra`，或用 `-r cli` 只跑控制台报告 |
| 上传请求 400、提示仅支持 PDF/Word/TXT | 检查 form-data 的 `file` 字段是否指向 `fixtures/sample-resume.txt`，且运行目录在 `postman/` 下 |
| Playwright 报 “Executable doesn't exist” | 说明 `channel` 指向了未安装的浏览器：改用 `E2E_CHANNEL=msedge`（本机已装 Edge），或 `npx playwright install chromium` |
| 端到端登录卡在验证码 | 验证码是算术题，用例从图片 `alt` 文本解析；若页面结构改动导致 `alt` 为空，先修 `tests/support/login.ts` 的选择器 |