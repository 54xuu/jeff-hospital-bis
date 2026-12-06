#!/usr/bin/env bash
#
# BIS 备份：数据库（dexp 逻辑导出）+ 配置与程序版本清单。
#
# 用法：
#   ./backup.sh                          # 备份到 <prefix>/backup/manual-<时间>
#   ./backup.sh --out /data/backup       # 指定输出目录
#
# 达梦导出方式：优先本机 dexp；没有时用 Docker 容器内的 dexp（容器名 BIS_DM_CONTAINER，默认 bis-dm8）。
# 导出文件含业务数据，按敏感数据保管；不要提交仓库。
set -euo pipefail

PREFIX="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="$PREFIX/conf/bis.env"
OUT_ROOT="$PREFIX/backup"
while [[ $# -gt 0 ]]; do
  case "$1" in
    --out) OUT_ROOT="$2"; shift 2 ;;
    -h|--help) sed -n '2,12p' "$0"; exit 0 ;;
    *) echo "未知参数：$1" >&2; exit 1 ;;
  esac
done
[[ -f "$ENV_FILE" ]] || { echo "缺少配置：$ENV_FILE" >&2; exit 1; }
set -a
# shellcheck disable=SC1090
source "$ENV_FILE"
set +a

STAMP="$(date +%Y%m%d%H%M%S)"
TARGET="$OUT_ROOT/manual-$STAMP"
mkdir -p "$TARGET"
chmod 700 "$TARGET"

echo "== 1/3 备份配置与版本 =="
cp -a "$ENV_FILE" "$TARGET/bis.env"
cp -a "$PREFIX/app/bis-server.jar" "$TARGET/bis-server.jar"
if [[ -d "$PREFIX/data/upload" ]]; then
  cp -a "$PREFIX/data/upload" "$TARGET/upload"
fi

echo "== 2/3 导出数据库（schema $BIS_DB_SCHEMA）=="
DEXP="/opt/dmdbms/bin/dexp"
CONTAINER="${BIS_DM_CONTAINER:-bis-dm8}"
DUMP="bis-$STAMP.dmp"
if [[ -x "$DEXP" ]]; then
  "$DEXP" "USERID=$BIS_MIG_USER/$BIS_MIG_PASSWORD@$BIS_DB_HOST:$BIS_DB_PORT" \
    "SCHEMAS=$BIS_DB_SCHEMA" "FILE=$TARGET/$DUMP" "LOG=$TARGET/dexp.log"
elif command -v docker >/dev/null 2>&1 && docker inspect "$CONTAINER" >/dev/null 2>&1; then
  docker exec -e PWD_MIG="$BIS_MIG_PASSWORD" "$CONTAINER" bash -lc \
    "/opt/dmdbms/bin/dexp USERID=$BIS_MIG_USER/\"\$PWD_MIG\"@localhost:5236 SCHEMAS=$BIS_DB_SCHEMA FILE=/tmp/$DUMP LOG=/tmp/dexp.log"
  docker cp "$CONTAINER:/tmp/$DUMP" "$TARGET/$DUMP"
  docker cp "$CONTAINER:/tmp/dexp.log" "$TARGET/dexp.log"
else
  echo "未找到 dexp（本机与容器都不可用），数据库未备份；其余文件已备份到 $TARGET" >&2
  exit 1
fi

echo "== 3/3 校验 =="
[[ -s "$TARGET/$DUMP" ]] || { echo "导出文件为空：$TARGET/$DUMP" >&2; exit 1; }
chmod 600 "$TARGET"/*
echo "备份完成：$TARGET"
