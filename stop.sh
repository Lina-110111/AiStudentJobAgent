#!/usr/bin/env bash
# =====================================================================
# 一键停止脚本：停掉后端(8080) + 前端(5173)
# 只杀匹配进程名的进程，避免误杀 VirtualBox 等也占用 8080 的程序。
# 不会停止 MySQL 3306（它是开机自启服务，保留运行）。
# =====================================================================
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# 读取 .env.local 里的端口（与 start.sh 保持一致）
FRONTEND_PORT=5173
BACKEND_PORT=8080
if [ -f "$ROOT/.env.local" ]; then
  _env_ports="$(. "$ROOT/.env.local" >/dev/null 2>&1; echo "${FRONTEND_PORT:-5173} ${BACKEND_PORT:-8080}")"
  FRONTEND_PORT="${_env_ports%% *}"
  BACKEND_PORT="${_env_ports##* }"
fi

# 找到监听指定端口、且进程命令行匹配正则的 PID
find_pids() {
  local port="$1" name_re="$2"
  lsof -nP -iTCP:"$port" -sTCP:LISTEN -t 2>/dev/null | while read -r p; do
    [ -z "$p" ] && continue
    if ps -p "$p" -o command= 2>/dev/null | grep -Eq "$name_re"; then
      echo "$p"
    fi
  done
}

kill_port() {
  local port="$1" name_re="$2" label="$3"
  local pids
  pids=$(find_pids "$port" "$name_re")
  if [ -z "$pids" ]; then
    echo "  $label ($port): 无匹配进程，跳过"
    return
  fi
  echo "→ 停止 $label ($port): PID $(echo "$pids" | tr '\n' ' ')"
  echo "$pids" | xargs kill 2>/dev/null || true
  sleep 2
  # 兜底：还没退就强杀
  local remain
  remain=$(find_pids "$port" "$name_re")
  if [ -n "$remain" ]; then
    echo "  仍未退出，强制 kill -9: $(echo "$remain" | tr '\n' ' ')"
    echo "$remain" | xargs kill -9 2>/dev/null || true
    sleep 1
  fi
}

echo "停止前后端服务（MySQL 3306 不受影响）..."
kill_port "$BACKEND_PORT" 'java|spring-boot|JobAgent|jbr' '后端'
kill_port "$FRONTEND_PORT" 'node|vite|esbuild' '前端'

# 清理 PID 文件
rm -f "$ROOT/logs/backend.pid" "$ROOT/logs/frontend.pid"

echo ""
echo "当前端口状态:"
for p in "$BACKEND_PORT" "$FRONTEND_PORT" 3306; do
  if lsof -nP -iTCP:$p -sTCP:LISTEN >/dev/null 2>&1; then
    echo "  $p: 仍被占用 ($(lsof -nP -iTCP:$p -sTCP:LISTEN -t | tr '\n' ' '))"
  else
    echo "  $p: 已释放"
  fi
done
