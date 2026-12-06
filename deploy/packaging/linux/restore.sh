#!/usr/bin/env bash
#
# BIS 恢复：从 backup.sh 产生的目录恢复数据库与配置。
#
# 用法：
#   ./restore.sh --from <prefix>/backup/manual-20261206090000
#   ./restore.sh --from ... --db-only        # 只恢复数据库
#
# 注意：dimp 会向目标模式导入数据，同名对象可能报错；生产恢复前先停服务并确认备份可用。
set -euo pipefail

PREFIX="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="$PREFIX/conf/bis.env"
FROM=""
DB_ONLY=0
while [[ $# -gt 0 ]]; do
  case "$1" in
    --from) FROM="$2"; shift 2 ;;
    --db-only) DB_ONLY=1; shift ;;
    -h|--help) sed -n '2,12p' "$0"; exit 0 ;;
    *) echo "未知参数：$1" >&2; exit 1 ;;
  esac
done
[[ -n "$FROM" && -d "$FROM" ]] || { echo "请用 --from 指定备份目录" >&2; exit 1; }
[[ -f "$ENV_FILE" ]] || { echo "缺少配置：$ENV_FILE" >&2; exit 1; }
set -a
# shellcheck disable=SC1090
source "$ENV_FILE"
set +a

DUMP="$(find "$FROM" -maxdepth 1 -name '*.dmp' | head -1)"
LOG_NAME="dimp-$(date +%H%M%S).log"
[[ -n "$DUMP" ]] || { echo "备份目录里没有 .dmp 文件：$FROM" >&2; exit 1; }

echo "== 停止服务 =="
if command -v systemctl >/dev/null && systemctl is-active --quiet bis.service 2>/dev/null; then
  systemctl stop bis.service
else
  "$PREFIX/bin/stop.sh" || true
fi

echo "== 恢复数据库（$DUMP → schema $BIS_DB_SCHEMA）=="
DIMP="/opt/dmdbms/bin/dimp"
CONTAINER="${BIS_DM_CONTAINER:-bis-dm8}"
if [[ -x "$DIMP" ]]; then
  "$DIMP" "USERID=$BIS_MIG_USER/$BIS_MIG_PASSWORD@$BIS_DB_HOST:$BIS_DB_PORT" \
    "FILE=$DUMP" "LOG=$FROM/$LOG_NAME" "IGNORE=Y" "TABLE_EXISTS_ACTION=TRUNCATE" </dev/null
elif command -v docker >/dev/null 2>&1 && docker inspect "$CONTAINER" >/dev/null 2>&1; then
  docker cp "$DUMP" "$CONTAINER:/tmp/restore.dmp"
  # TABLE_EXISTS_ACTION=TRUNCATE：目标已存在同名表时清空后重导，避免 dimp 交互式询问卡死
  docker exec -i -e PWD_MIG="$BIS_MIG_PASSWORD" "$CONTAINER" bash -lc \
    "/opt/dmdbms/bin/dimp USERID=$BIS_MIG_USER/\"\$PWD_MIG\"@localhost:5236 FILE=/tmp/restore.dmp LOG=/tmp/$LOG_NAME IGNORE=Y TABLE_EXISTS_ACTION=TRUNCATE" </dev/null
  docker cp "$CONTAINER:/tmp/$LOG_NAME" "$FROM/$LOG_NAME"
else
  echo "未找到 dimp（本机与容器都不可用），无法恢复数据库" >&2
  exit 1
fi

if [[ "$DB_ONLY" -eq 0 && -f "$FROM/bis.env" ]]; then
  echo "== 恢复配置（原文件备份为 bis.env.bak）=="
  cp -a "$ENV_FILE" "$ENV_FILE.bak"
  install -m 0600 "$FROM/bis.env" "$ENV_FILE"
fi

if [[ "$DB_ONLY" -eq 0 && -d "$FROM/upload" ]]; then
  echo "== 恢复上传文件（医院 Logo 等）=="
  mkdir -p "$PREFIX/data/upload"
  cp -a "$FROM/upload/." "$PREFIX/data/upload/"
fi

echo "== 启动服务 =="
if [[ "$DB_ONLY" -eq 1 ]]; then
  echo "仅恢复数据库，未启动；确认后手工启动"
else
  "$PREFIX/bin/start.sh" || {
    echo "恢复后启动失败，请检查日志" >&2
    exit 1
  }
fi
echo "恢复完成"
