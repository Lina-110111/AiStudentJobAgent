#!/usr/bin/env bash
# =====================================================================
# 一键启动脚本：后端(8080, Spring Boot) + 前端(5173, Vite)
# 密钥/密码全部从 .env.local 注入，本文件不含任何密钥，可安全提交。
# 用法:
#   ./start.sh            启动前后端
#   ./start.sh backend    只启动后端
#   ./start.sh frontend   只启动前端
# Docker 统一部署: docker compose -f docker-compose.yml -f docker-compose.demo.yml up -d --build
# 日志: logs/backend.log  logs/frontend.log
# 停止: ./stop.sh
# =====================================================================
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

# ---------- 加载 .env.local ----------
ENV_FILE="$ROOT/.env.local"
if [ ! -f "$ENV_FILE" ]; then
  echo "❌ 未找到 $ENV_FILE，请先创建（参考仓库里的环境变量模板）" >&2
  exit 1
fi
set -a; . "$ENV_FILE"; set +a

# 前端端口（本机 5173 可能被其他项目占用，可在 .env.local 用 FRONTEND_PORT 覆盖）
FRONTEND_PORT="${FRONTEND_PORT:-5173}"
# 后端端口（本机 8080 的 IPv4 可能被 VirtualBox 占用，可用 BACKEND_PORT 覆盖）
BACKEND_PORT="${BACKEND_PORT:-8080}"

# ---------- JDK / Maven ----------
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  JAVA_BIN="$JAVA_HOME/bin/java"
else
  JAVA_BIN="$(command -v java 2>/dev/null || true)"
fi

if [ -z "$JAVA_BIN" ] || [ ! -x "$JAVA_BIN" ]; then
  echo "❌ 未找到 JDK 17。请安装 JDK 17，或设置可执行的 JAVA_HOME。" >&2
  exit 1
fi

MVN_BIN="${MVN:-$(command -v mvn 2>/dev/null || true)}"
if [ -z "$MVN_BIN" ]; then
  echo "❌ 未找到 Maven。请将 Maven 3.9.x 加入 PATH，或通过 MVN 环境变量指定。" >&2
  exit 1
fi

JAVA_VER=$("$JAVA_BIN" -version 2>&1 | head -1 | sed -E 's/.*version "([0-9]+).*/\1/')
if [ "$JAVA_VER" != "17" ]; then
  echo "❌ 需要 JDK 17，当前 $JAVA_BIN 是 JDK$JAVA_VER" >&2
  exit 1
fi

mkdir -p "$ROOT/logs"

# ---------- 工具函数 ----------
# 检测某端口上是否有「进程命令行匹配正则」的监听进程。
# 不能只看端口是否被占：本机 8080 常被 VirtualBox(VBoxNetNAT) 占用，
# 它与后端 java 可共存，所以必须按进程名判断是不是我们的服务。
proc_on_port() {
  local port="$1" name_re="$2" p
  for p in $(lsof -nP -iTCP:"$port" -sTCP:LISTEN -t 2>/dev/null); do
    [ -z "$p" ] && continue
    if ps -p "$p" -o command= 2>/dev/null | grep -Eq "$name_re"; then
      return 0
    fi
  done
  return 1
}

wait_proc() {
  local port="$1" name_re="$2" tries="$3" i
  for i in $(seq 1 "$tries"); do
    if proc_on_port "$port" "$name_re"; then return 0; fi
    sleep 1
  done
  return 1
}

# ---------- 检查 MySQL 3306 ----------
echo "→ 检查 MySQL 3306 ..."
if command -v /opt/homebrew/bin/mysql >/dev/null 2>&1; then
  MYSQL_CLI=/opt/homebrew/bin/mysql
elif command -v mysql >/dev/null 2>&1; then
  MYSQL_CLI=mysql
else
  MYSQL_CLI=/usr/local/mysql/bin/mysql
fi
if ! MYSQL_PWD="${DB_PASSWORD:-}" "$MYSQL_CLI" -u "${DB_USERNAME:-root}" -h 127.0.0.1 -P 3306 -e "SELECT 1" >/dev/null 2>&1; then
  echo "❌ 连不上 MySQL 3306（用户 ${DB_USERNAME:-root}）。" >&2
  echo "   请确认 MySQL 已启动:  launchctl list | grep mysql" >&2
  echo "   如刚重启过电脑，3306 应已开机自启；否则手动启动。" >&2
  exit 1
fi
echo "  ✓ 3306 可连接"

# ---------- 启动后端 ----------
start_backend() {
  if proc_on_port "$BACKEND_PORT" 'java'; then
    echo "⚠ $BACKEND_PORT 已有后端 java 在运行，跳过启动"; return 0
  fi
  echo "→ 启动后端（${BACKEND_PORT}），日志: logs/backend.log ..."
  cd "$ROOT/backend"
  SERVER_PORT="$BACKEND_PORT" nohup "$MVN_BIN" spring-boot:run -DskipTests -q > "$ROOT/logs/backend.log" 2>&1 < /dev/null &
  echo $! > "$ROOT/logs/backend.pid"
  disown 2>/dev/null || true
  cd "$ROOT"
  if wait_proc "$BACKEND_PORT" 'java' 45; then
    echo "  ✓ 后端已启动 (http://localhost:$BACKEND_PORT)"
  else
    echo "❌ 后端 45s 内未起来，查看: tail -n 50 logs/backend.log"; return 1
  fi
}

# ---------- 启动前端 ----------
start_frontend() {
  if proc_on_port "$FRONTEND_PORT" 'node|vite|esbuild'; then
    echo "⚠ $FRONTEND_PORT 已有前端在运行，跳过启动"; return 0
  fi
  if [ ! -d "$ROOT/frontend/node_modules" ]; then
    echo "→ 前端依赖未安装，执行 npm install ..."
    (cd "$ROOT/frontend" && npm install) || { echo "❌ npm install 失败"; return 1; }
  fi
  echo "→ 启动前端（${FRONTEND_PORT}），日志: logs/frontend.log ..."
  cd "$ROOT/frontend"
  nohup npm run dev -- --port "$FRONTEND_PORT" --strictPort > "$ROOT/logs/frontend.log" 2>&1 < /dev/null &
  echo $! > "$ROOT/logs/frontend.pid"
  disown 2>/dev/null || true
  cd "$ROOT"
  if wait_proc "$FRONTEND_PORT" 'node|vite|esbuild' 20; then
    echo "  ✓ 前端已启动 (http://localhost:$FRONTEND_PORT)"
  else
    echo "❌ 前端 20s 内未起来，查看: tail -n 50 logs/frontend.log"; return 1
  fi
}

# ---------- 主流程 ----------
MODE="${1:-all}"
case "$MODE" in
  backend)  start_backend ;;
  frontend) start_frontend ;;
  all)      start_backend; start_frontend ;;
  *) echo "用法: $0 [all|backend|frontend]"; exit 1 ;;
esac

echo ""
echo "=============================="
echo "✅ 启动完成"
echo "   访问:  http://localhost:$FRONTEND_PORT"
echo "   演示账号: 见 deploy/sql/17-demo-accounts.sql"
echo "   Docker 启动: docker compose -f docker-compose.yml -f docker-compose.demo.yml up -d --build"
echo "   看日志: tail -f logs/backend.log  |  tail -f logs/frontend.log"
echo "   停止:   ./stop.sh"
echo "=============================="
