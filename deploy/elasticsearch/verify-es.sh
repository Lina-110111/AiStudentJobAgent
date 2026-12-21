#!/usr/bin/env bash
# 全文检索模块（成员3）：干净环境下验证 Elasticsearch + IK 的构建与中文分词。
# 在装有 Docker 的机器上，于仓库根目录执行：bash deploy/elasticsearch/verify-es.sh
set -euo pipefail

# 切到仓库根目录（脚本位于 deploy/elasticsearch/）
cd "$(dirname "$0")/../.."
echo "==> 工作目录: $(pwd)"

echo ""
echo "==> [1/5] 构建 elasticsearch 镜像（离线 IK + SHA256 校验）"
docker compose build elasticsearch

echo ""
echo "==> [2/5] 启动 elasticsearch 容器"
docker compose up -d elasticsearch

echo ""
echo "==> [3/5] 等待健康检查通过（最多 120 秒）"
ok=0
for i in $(seq 1 40); do
  if curl -fsS http://localhost:9200/_cluster/health >/dev/null 2>&1; then
    echo "    healthy (after ~$((i*3))s)"
    ok=1
    break
  fi
  sleep 3
done
if [ "$ok" -ne 1 ]; then
  echo "!! ES 未在 120 秒内健康，打印日志："
  docker compose logs --tail=50 elasticsearch
  exit 1
fi

echo ""
echo "==> [4/5] 集群健康 + 已安装插件"
curl -fsS http://localhost:9200/_cluster/health?pretty
echo ""
curl -fsS http://localhost:9200/_cat/plugins?v

echo ""
echo "==> [5/5] IK 中文分词验证"
echo "--- ik_max_word（建索引分词，最细粒度）---"
curl -fsS -X POST http://localhost:9200/_analyze \
  -H 'Content-Type: application/json' \
  -d '{"analyzer":"ik_max_word","text":"中华人民共和国国歌"}' | python3 -m json.tool 2>/dev/null || cat
echo ""
echo "--- ik_smart（搜索分词，智能切分）---"
curl -fsS -X POST http://localhost:9200/_analyze \
  -H 'Content-Type: application/json' \
  -d '{"analyzer":"ik_smart","text":"中华人民共和国国歌"}' | python3 -m json.tool 2>/dev/null || cat

echo ""
echo "==> 验证完成 ✅"
echo "    若 ik_max_word / ik_smart 均返回分词 token（而非 standard 的单字），说明 IK 生效。"
echo "    清理：docker compose stop elasticsearch  （数据卷 es_data 保留）"
