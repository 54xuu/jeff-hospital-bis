#!/usr/bin/env bash
# 停止后台进程方式启动的 BIS（systemd 方式请用 systemctl stop bis）
set -euo pipefail
PREFIX="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PORT="$(grep '^BIS_SERVER_PORT=' "$PREFIX/conf/bis.env" 2>/dev/null | cut -d= -f2 || true)"
PORT="${PORT:-8080}"
pids="$(ss -ltnpH "sport = :$PORT" 2>/dev/null | grep -o 'pid=[0-9]*' | cut -d= -f2 | sort -u || true)"
[[ -n "$pids" ]] || { echo "端口 $PORT 没有进程"; exit 0; }
for pid in $pids; do kill "$pid" 2>/dev/null || true; done
for _ in $(seq 1 30); do
  ss -ltnH "sport = :$PORT" | grep -q ":$PORT " || { echo "已停止"; exit 0; }
  sleep 1
done
echo "30 秒未停止，请手工检查 pid $pids" >&2
exit 1
