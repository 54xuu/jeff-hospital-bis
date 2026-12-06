#!/usr/bin/env bash
#
# BIS 后端启动脚本
#
# 加载 deploy/.env 中应用运行所需的变量，然后启动 bis-server。
#   - 只导出应用需要的变量：SYSDBA / SYSAUDITOR 口令（仅 docker compose 需要）不进入后端进程环境
#   - 口令不写入仓库、不打印；缺少必需变量时由后端给出中文提示并拒绝启动
#
# 用法：
#   deploy/run-backend.sh                       # 启动，配置取自 deploy/.env
#   deploy/run-backend.sh --server.port=8090    # 追加的参数原样传给 jar
#
# 可选环境变量：
#   BIS_ENV_FILE  指定 env 文件路径（默认 deploy/.env）
#   BIS_JAR       指定 jar 路径（默认 backend/bis-server/target/bis-server-1.0.0.jar）
#   JAVA_HOME     指定 JDK（默认取 PATH 中的 java）
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ENV_FILE="${BIS_ENV_FILE:-$SCRIPT_DIR/.env}"
JAR="${BIS_JAR:-$SCRIPT_DIR/../backend/bis-server/target/bis-server-1.0.0.jar}"

# shellcheck source=lib/env.sh
source "$SCRIPT_DIR/lib/env.sh"

# 应用运行需要的变量；后端新增环境变量时同步此列表
APP_VARS=(
  BIS_SERVER_PORT
  BIS_PROFILES_ACTIVE
  BIS_DB_HOST BIS_DB_PORT BIS_DB_SCHEMA
  BIS_APP_USER BIS_APP_PASSWORD
  BIS_MIG_USER BIS_MIG_PASSWORD
  BIS_REDIS_HOST BIS_REDIS_PORT BIS_REDIS_PASSWORD BIS_REDIS_DATABASE
  BIS_APP_KEY
  BIS_STORE_TYPE BIS_STORE_MAX_ENTRIES BIS_UPLOAD_DIR
  BIS_SESSION_TIMEOUT BIS_SESSION_COOKIE_SECURE
  BIS_LOGIN_MAX_FAIL_ATTEMPTS BIS_LOGIN_MAX_IP_FAIL_ATTEMPTS BIS_LOGIN_LOCK_MINUTES
  BIS_PASSWORD_MIN_LENGTH BIS_PASSWORD_MAX_AGE_DAYS BIS_PASSWORD_HISTORY_COUNT
  BIS_ADMIN_USERNAME BIS_ADMIN_PASSWORD
  BIS_MIGRATION_ENABLED BIS_MIGRATION_FAIL_ON_CHECKSUM_MISMATCH
)

[[ -f "$JAR" ]] || bis_die "找不到后端 jar：$JAR（先在 backend 目录执行 ./mvnw clean package，或用 BIS_JAR 指定路径）"
if [[ ! -f "$ENV_FILE" ]]; then
  printf '警告：未找到 %s，全部配置取自当前环境变量\n' "$ENV_FILE" >&2
fi
bis_load_env_file "$ENV_FILE" "${APP_VARS[@]}"

JAVA_BIN="${JAVA_HOME:+$JAVA_HOME/bin/}java"
command -v "$JAVA_BIN" >/dev/null 2>&1 || bis_die "未找到 java，请安装 JDK 17 或通过 JAVA_HOME 指定"

printf '启动 BIS 后端：%s\n' "$JAR"
exec "$JAVA_BIN" -jar "$JAR" "$@"
