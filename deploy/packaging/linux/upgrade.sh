#!/usr/bin/env bash
#
# BIS 升级脚本：备份当前 jar 与配置 → 替换 jar → 重启 → 健康检查；失败自动回滚。
#
# 用法：
#   ./upgrade.sh --jar /path/to/bis-server.jar      # systemd 安装
#   ./upgrade.sh --jar ... --no-systemd             # 进程方式安装（用 start.sh/stop.sh）
set -euo pipefail

PREFIX="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAR_SRC=""
NO_SYSTEMD=0
while [[ $# -gt 0 ]]; do
  case "$1" in
    --jar) JAR_SRC="$2"; shift 2 ;;
    --no-systemd) NO_SYSTEMD=1; shift ;;
    -h|--help) sed -n '2,10p' "$0"; exit 0 ;;
    *) echo "未知参数：$1" >&2; exit 1 ;;
  esac
done
[[ -f "$JAR_SRC" ]] || { echo "缺少新 jar：--jar <路径>" >&2; exit 1; }

STAMP="$(date +%Y%m%d%H%M%S)"
BACKUP="$PREFIX/backup/upgrade-$STAMP"
mkdir -p "$BACKUP"
echo "== 备份当前版本到 $BACKUP =="
cp -a "$PREFIX/app/bis-server.jar" "$BACKUP/" 2>/dev/null || true
cp -a "$PREFIX/conf/bis.env" "$BACKUP/" 2>/dev/null || true

restart() {
  if [[ "$NO_SYSTEMD" -eq 1 ]]; then
    "$PREFIX/bin/stop.sh" || true
    "$PREFIX/bin/start.sh"
  else
    systemctl restart bis.service
    for _ in $(seq 1 90); do
      if curl -fsS -o /dev/null "http://127.0.0.1:$(grep '^BIS_SERVER_PORT=' "$PREFIX/conf/bis.env" | cut -d= -f2)/api/health" 2>/dev/null; then
        echo "后端就绪"
        return 0
      fi
      sleep 1
    done
    return 1
  fi
}

echo "== 替换 jar =="
install -m 0644 "$JAR_SRC" "$PREFIX/app/bis-server.jar"

echo "== 重启 =="
if ! restart; then
  echo "新版本启动失败，回滚到升级前的 jar" >&2
  cp -a "$BACKUP/bis-server.jar" "$PREFIX/app/bis-server.jar" 2>/dev/null || true
  restart || true
  echo "已回滚；请检查日志：$PREFIX/logs/bis.log（或 journalctl -u bis）" >&2
  exit 1
fi

echo "升级完成（备份保留在 $BACKUP，确认无误后可删除）"
