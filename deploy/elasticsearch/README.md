# Elasticsearch + IK 镜像构建（全文检索模块 / 成员3）

本目录构建带 IK 中文分词插件的 Elasticsearch 8.15.0 镜像，供根目录 `docker-compose.yml`
中的 `elasticsearch` 服务使用，支撑岗位与政策的中文全文检索。

## 文件说明

| 文件 | 说明 |
|---|---|
| `Dockerfile` | 基于 `elasticsearch:8.15.0`，离线安装 IK 插件并校验 SHA256。 |
| `plugins/elasticsearch-analysis-ik-8.15.0.zip` | IK 插件 ZIP，已随仓库分发（4.4 MB）。 |
| `verify-es.sh` | 干净环境一键验证：构建 → 启动 → 健康检查 → IK 分词。 |

## IK 插件元数据（已实测校验）

- **来源**：<https://release.infinilabs.com/analysis-ik/stable/elasticsearch-analysis-ik-8.15.0.zip>
  （IK 作者维护的国内官方分发；GitHub release 在国内常 404，故选用此源）
- **大小**：4.403 MB
- **SHA256**：`8665F9E3D4EB6D2457C4C37594A5A78EEAC42D1BC46DE9A502B7038CB160D0DB`
- **版本匹配**：解压后 `plugin-descriptor.properties` 声明
  `version=8.15.0`、`elasticsearch.version=8.15.0`，与 ES 严格一致。
  ES 启动时会强校验该字段，不匹配将拒绝启动。

## 为什么离线分发

实测在线下载 IK（即使国内 infinilabs 源）速度极不稳定（约 0.03 MB/s，4.4 MB 耗时
148 秒），在 `docker compose build` 时极易因超时 / 断流失败，破坏答辩现场
"干净环境一键部署"。将 ZIP 纳入仓库后，构建完全离线、可重复。

`.gitignore` 中 `*.zip` 规则已通过精确反否定放行本文件，其余 zip 仍被忽略。

## 重新获取 / 更新 IK（仅当升级 ES 版本时才需要）

```bash
# Linux / Mac
curl -fsSL -o plugins/elasticsearch-analysis-ik-8.15.0.zip \
  https://release.infinilabs.com/analysis-ik/stable/elasticsearch-analysis-ik-8.15.0.zip
echo "8665F9E3D4EB6D2457C4C37594A5A78EEAC42D1BC46DE9A502B7038CB160D0DB  plugins/elasticsearch-analysis-ik-8.15.0.zip" \
  | sha256sum -c -
```

```powershell
# Windows PowerShell
Invoke-WebRequest -Uri "https://release.infinilabs.com/analysis-ik/stable/elasticsearch-analysis-ik-8.15.0.zip" `
  -OutFile "plugins/elasticsearch-analysis-ik-8.15.0.zip" -UseBasicParsing
(Get-FileHash "plugins/elasticsearch-analysis-ik-8.15.0.zip" -Algorithm SHA256).Hash
# 期望：8665F9E3D4EB6D2457C4C37594A5A78EEAC42D1BC46DE9A502B7038CB160D0DB
```

升级版本时需同步修改：`Dockerfile` 中的 `IK_VERSION` / `IK_SHA256`，以及根目录
`.gitignore` 末尾对该 zip 的放行规则。

## 一键验证

在装有 Docker 的机器上，于仓库根目录执行：

```bash
bash deploy/elasticsearch/verify-es.sh
```

脚本会依次完成：构建镜像（含 SHA256 校验）→ 启动容器 → 等待健康检查 →
打印集群健康与插件列表 → 用 `ik_max_word` / `ik_smart` 分析中文验证分词生效。
