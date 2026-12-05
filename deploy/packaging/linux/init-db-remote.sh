#!/usr/bin/env bash
#
# 初始化数据库账号（安装包内的版本）：调用仓库的 deploy/init-db.sh，
# 或在本机有 disql 时按 deploy/sql/00_init_schema.sql 直连执行。
#
# 用法：./init-db-remote.sh --env <prefix>/conf/bis.env [--test]
set -euo pipefail

ENV_FILE=""
TEST_MODE=""
while [[ $# -gt 0 ]]; do
  case "$1" in
    --env) ENV_FILE="$2"; shift 2 ;;
    --test) TEST_MODE="--test"; shift ;;
    -h|--help) sed -n '2,8p' "$0"; exit 0 ;;
    *) echo "未知参数：$1" >&2; exit 1 ;;
  esac
done
[[ -f "$ENV_FILE" ]] || { echo "缺少 env 文件：--env <路径>" >&2; exit 1; }

PKG="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# 安装包不带 init-db.sh 时，提示用仓库脚本或本机 disql
for candidate in "$PKG/../deploy/init-db.sh" "$PKG/init-db.sh"; do
  if [[ -x "$candidate" ]]; then
    BIS_ENV_FILE="$ENV_FILE" "$candidate" $TEST_MODE
    exit $?
  fi
done

cat >&2 <<'MSG'
安装包里没有 init-db.sh。请在仓库中执行：
  BIS_ENV_FILE=<env 文件> deploy/init-db.sh
或用本机 disql 执行 deploy/sql/00_init_schema.sql（需注入 DEFINE 变量，见文件头）。
MSG
exit 1
