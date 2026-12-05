#!/usr/bin/env bash
# 后台进程方式启动（--no-systemd 安装时使用）：加载 conf/bis.env 后启动 jar
set -euo pipefail
PREFIX="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="$PREFIX/conf/bis.env"
JAR="$PREFIX/app/bis-server.jar"
LOG="$PREFIX/logs/bis.log"
[[ -f "$JAR" ]] || { echo "缺少 $JAR" >&2; exit 1; }
set -a
# shellcheck disable=SC1090
source "$ENV_FILE"
set +a
JAVA_BIN="${JAVA_HOME:+$JAVA_HOME/bin/}java"
if [[ -x "$PREFIX/jdk/bin/java" ]]; then JAVA_BIN="$PREFIX/jdk/bin/java"; fi
pids="$(ss -ltnpH "sport = :${BIS_SERVER_PORT:-8080}" 2>/dev/null | grep -o 'pid=[0-9]*' | cut -d= -f2 | sort -u || true)"
if [[ -n "$pids" ]]; then echo "端口 ${BIS_SERVER_PORT:-8080} 已被占用（pid ${pids//$'\n'/ }），先 stop" >&2; exit 1; fi
setsid nohup "$JAVA_BIN" -jar "$JAR" >>"$LOG" 2>&1 </dev/null &
echo "已启动（pid $!），日志：$LOG"
for _ in $(seq 1 90); do
  if curl -fsS -o /dev/null "http://127.0.0.1:${BIS_SERVER_PORT:-8080}/api/health" 2>/dev/null; then
    echo "后端就绪：http://127.0.0.1:${BIS_SERVER_PORT:-8080}"
    exit 0
  fi
  sleep 1
done
echo "90 秒内未就绪，日志末尾：" >&2
tail -n 40 "$LOG" >&2
exit 1
