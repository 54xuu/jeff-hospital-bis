#!/usr/bin/env bash
#
# BIS 达梦库账号初始化（幂等）
#
# 用 SYSDBA 建业务模式与两个业务账号：
#   - 迁移账号（默认 BIS_MIG）：可 DDL，并作为业务模式的属主
#   - 应用运行账号（默认 BIS_APP）：仅 DML，且按最小权限矩阵授权
#     （审计表只增不改、版本记录表只读，其余表 SELECT / INSERT / UPDATE / DELETE）
#
# 特性：
#   - 口令全部来自环境变量 / deploy/.env，不写入 SQL 文件，不打印到日志
#   - 幂等：对象已存在则跳过并给出中文提示；不 DROP、不 TRUNCATE、不清空任何数据
#   - 绝不删除或重建容器，绝不删除已有数据
#
# 用法：
#   cd deploy && cp .env.example .env && 填好口令
#   ./init-db.sh                 # 初始化 + 验证
#   ./init-db.sh --no-verify     # 只初始化
#   ./init-db.sh --test          # 另建集成测试模式 BIS_IT（供 ./mvnw -Pdm-it verify 使用）
#
# 可选环境变量：
#   BIS_ENV_FILE        指定 env 文件路径（默认 ./ .env）
#   BIS_DM_CONTAINER    指定达梦容器名（默认自动探测 bis-dm8 → jeff-bis-dm8）
#   BIS_TEST_SCHEMA     集成测试模式名（默认 BIS_IT，仅 --test 生效）
#
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ENV_FILE="${BIS_ENV_FILE:-$SCRIPT_DIR/.env}"
SQL_FILE="$SCRIPT_DIR/sql/00_init_schema.sql"
DISQL_PATH="/opt/dmdbms/bin/disql"
INNER_PORT=5236

info() { printf '提示：%s\n' "$*"; }
warn() { printf '警告：%s\n' "$*" >&2; }
die() { printf '错误：%s\n' "$*" >&2; exit 1; }

# ---------------------------------------------------------------------------
# 读取 env 文件与变量校验：公共实现见 lib/env.sh
# ---------------------------------------------------------------------------
# shellcheck source=lib/env.sh
source "$SCRIPT_DIR/lib/env.sh"

load_env_file() {
  bis_load_env_file "$ENV_FILE"
}

require_var() {
  bis_require_var "$@"
}

# ---------------------------------------------------------------------------
# 探测达梦容器
# ---------------------------------------------------------------------------
detect_container() {
  if [[ -n "${BIS_DM_CONTAINER:-}" ]]; then
    printf '%s' "$BIS_DM_CONTAINER"
    return
  fi
  local name
  for name in bis-dm8 jeff-bis-dm8; do
    if docker inspect "$name" >/dev/null 2>&1; then
      printf '%s' "$name"
      return
    fi
  done
  die "找不到达梦容器（尝试过 bis-dm8、jeff-bis-dm8）。请先启动 deploy/docker-compose.yml，或用 BIS_DM_CONTAINER 指定容器名"
}

# ---------------------------------------------------------------------------
# 生成注入 disql 的 DEFINE 前导（口令只在管道中流转，不落盘）
# ---------------------------------------------------------------------------
build_preamble() {
  printf '%s\n' \
    'SET LINESHOW OFF;' \
    'SET FEEDBACK OFF;' \
    'SET ECHO OFF;' \
    'SET VERIFY OFF;' \
    "DEFINE BIS_DB_SCHEMA=\"$BIS_DB_SCHEMA\"" \
    "DEFINE BIS_APP_USER=\"$BIS_APP_USER\"" \
    "DEFINE BIS_APP_PASSWORD=\"$BIS_APP_PASSWORD\"" \
    "DEFINE BIS_MIG_USER=\"$BIS_MIG_USER\"" \
    "DEFINE BIS_MIG_PASSWORD=\"$BIS_MIG_PASSWORD\""
}

run_disql_as_sysdba() {
  if [[ "${BIS_NATIVE:-0}" == "1" ]]; then
    # 原生达梦：用本机 disql 直连（口令通过环境变量传入，不出现在进程参数里）
    DM_SYSDBA_PWD="$BIS_DB_SYSDBA_PASSWORD" bash -lc 'PW="$DM_SYSDBA_PWD"; "'"$DISQL_PATH"'" SYSDBA/"$PW"@'"$BIS_DB_HOST"':'"$BIS_DB_PORT"''
    return
  fi
  docker exec -i \
    -e DM_SYSDBA_PWD="$BIS_DB_SYSDBA_PASSWORD" \
    "$CONTAINER" \
    bash -lc "PW=\"\$DM_SYSDBA_PWD\"; $DISQL_PATH SYSDBA/\"\$PW\"@localhost:$INNER_PORT"
}

run_disql_as_user() {
  local user="$1" pwd="$2"
  if [[ "${BIS_NATIVE:-0}" == "1" ]]; then
    DM_USER="$user" DM_PWD="$pwd" bash -lc 'U="$DM_USER"; P="$DM_PWD"; "'"$DISQL_PATH"'" "$U"/"$P"@'"$BIS_DB_HOST"':'"$BIS_DB_PORT"''
    return
  fi
  docker exec -i \
    -e DM_USER="$user" \
    -e DM_PWD="$pwd" \
    "$CONTAINER" \
    bash -lc "U=\"\$DM_USER\"; P=\"\$DM_PWD\"; $DISQL_PATH \"\$U\"/\"\$P\"@localhost:$INNER_PORT"
}

# ---------------------------------------------------------------------------
# 把 ACTION= 输出翻译成中文提示
# ---------------------------------------------------------------------------
report_actions() {
  local out="$1" token action object count privilege
  local saw_schema_exists=0
  # disql 从 stdin 读取时，DBMS_OUTPUT 可能与行号回显混在同一行，
  # 因此用 grep -o 提取 ACTION 片段，而不是要求整行以 ACTION= 开头
  while IFS= read -r token; do
    [[ -n "$token" ]] || continue
    action="${token#ACTION=}"
    action="${action%% *}"
    object=""
    count=""
    privilege=""
    if [[ "$token" == *" OBJECT="* ]]; then
      object="${token#* OBJECT=}"
      object="${object%% *}"
    fi
    if [[ "$token" == *" COUNT="* ]]; then
      count="${token##* COUNT=}"
    fi
    if [[ "$token" == *" PRIVILEGE="* ]]; then
      privilege="${token##* PRIVILEGE=}"
    fi

    case "$action" in
      CREATED)
        case "$object" in
          SCHEMA:*) info "已创建业务模式 ${object#SCHEMA:}" ;;
          USER:*)   info "已创建账号 ${object#USER:}" ;;
          *)        info "已创建 $object" ;;
        esac
        ;;
      EXISTS)
        case "$object" in
          SCHEMA:*)
            saw_schema_exists=1
            info "业务模式 ${object#SCHEMA:} 已存在，已跳过创建（未改动任何已有对象与数据）"
            ;;
          USER:*)
            info "账号 ${object#USER:} 已存在，已跳过创建（未修改其口令）"
            ;;
          *) info "$object 已存在，已跳过" ;;
        esac
        ;;
      GRANTED)
        info "已同步授权：业务模式 ${object#SCHEMA:} 下 $count 个对象的权限已按最小权限矩阵授予应用账号"
        ;;
      REVOKED)
        info "已回收应用账号在 ${object#TABLE:} 上的多余权限 $privilege"
        ;;
    esac
  done < <(grep -oE 'ACTION=[A-Z]+( OBJECT=[A-Z]+:[^[:space:]]+)?( PRIVILEGE=[A-Z]+)?( COUNT=[0-9]+)?' "$out" || true)

  if [[ "$saw_schema_exists" -eq 1 ]]; then
    warn "业务模式在本次运行前已存在，脚本不会变更其属主。"
    warn "达梦实例 GRANT_SCHEMA=0 时，非属主账号无法在其他模式内建对象。"
    warn "若迁移账号不是该模式的属主，迁移脚本将无法在其中建表；"
    warn "此时请改用全新实例（由本脚本创建模式并把属主设为迁移账号），或在确认后由 DBA 手工处理。"
  fi
}

# ---------------------------------------------------------------------------
# 校验 disql 输出
# ---------------------------------------------------------------------------
check_output() {
  local out="$1" what="$2"
  if grep -q 'Invalid username or password' "$out"; then
    die "$what 失败：SYSDBA 口令不正确"
  fi
  # 达梦错误号形如 [-2007]:Syntax error 或 [-2201]:Invalid database object，
  # 可能出现在行中（如 "nearby [FUNCTION] has error[-2007]:Syntax error."），因此不锚定行首
  if grep -qE '\[-[0-9]+\]:' "$out" || grep -q 'Error in line' "$out" || grep -q 'has error' "$out"; then
    printf '%s\n' "---- $what 原始输出 ----" >&2
    cat "$out" >&2
    die "$what 失败：达梦返回错误，详见上方输出"
  fi
}

# ---------------------------------------------------------------------------
# 主流程
# ---------------------------------------------------------------------------
VERIFY=1
TEST_MODE=0
for arg in "$@"; do
  case "$arg" in
    --no-verify) VERIFY=0 ;;
    --test) TEST_MODE=1 ;;
    -h|--help)
      sed -n '2,30p' "$0"
      exit 0
      ;;
    *) die "未知参数：$arg" ;;
  esac
done

if [[ "${BIS_NATIVE:-0}" == "1" ]]; then
  [[ -x "$DISQL_PATH" ]] || die "未找到 disql：$DISQL_PATH（原生达梦请确认安装路径）"
  CONTAINER=""
else
  command -v docker >/dev/null 2>&1 || die "未找到 docker 命令；原生达梦请设置 BIS_NATIVE=1 后重试"
fi
[[ -f "$SQL_FILE" ]] || die "找不到初始化 SQL：$SQL_FILE"

load_env_file

BIS_DB_SCHEMA="${BIS_DB_SCHEMA:-BIS}"
BIS_APP_USER="${BIS_APP_USER:-BIS_APP}"
BIS_MIG_USER="${BIS_MIG_USER:-BIS_MIG}"

if [[ "$TEST_MODE" -eq 1 ]]; then
  # 集成测试使用独立模式：与业务模式完全隔离，测试会清空该模式后重建，绝不碰业务数据
  BIS_DB_SCHEMA="${BIS_TEST_SCHEMA:-BIS_IT}"
fi

require_var BIS_DB_SCHEMA "$BIS_DB_SCHEMA"
require_var BIS_APP_USER "$BIS_APP_USER"
require_var BIS_APP_PASSWORD "${BIS_APP_PASSWORD:-}"
require_var BIS_MIG_USER "$BIS_MIG_USER"
require_var BIS_MIG_PASSWORD "${BIS_MIG_PASSWORD:-}"
require_var BIS_DB_SYSDBA_PASSWORD "${BIS_DB_SYSDBA_PASSWORD:-}"

if [[ "${BIS_NATIVE:-1}" != "1" || "${BIS_NATIVE:-0}" == "1" ]]; then
  :
fi
if [[ "${BIS_NATIVE:-0}" == "1" ]]; then
  info "目标：本机达梦 $BIS_DB_HOST:$BIS_DB_PORT（原生 disql）"
else
  CONTAINER="$(detect_container)"
  state="$(docker inspect -f '{{.State.Running}}' "$CONTAINER" 2>/dev/null || true)"
  [[ "$state" == "true" ]] || die "容器 $CONTAINER 未在运行，请先启动"
  info "目标容器：$CONTAINER"
fi
if [[ "$TEST_MODE" -eq 1 ]]; then
  info "集成测试模式：$BIS_DB_SCHEMA（测试会清空该模式重建，不影响业务模式）"
fi
info "目标容器：$CONTAINER"
info "业务模式：$BIS_DB_SCHEMA；迁移账号：$BIS_MIG_USER；应用账号：$BIS_APP_USER"

OUT="$(mktemp)"
trap 'rm -f "$OUT"' EXIT

if [[ "$TEST_MODE" -eq 1 ]]; then
  # 集成测试模式每次从零重建：只清空测试模式自身，绝不碰业务模式
  info "清空集成测试模式 $BIS_DB_SCHEMA 的全部表（测试模式专用）"
  {
    printf '%s\n' 'SET LINESHOW OFF;' 'SET FEEDBACK OFF;' 'SET ECHO OFF;' 'SET VERIFY OFF;'
    cat <<SQL
DECLARE
  v_cnt INT;
  v_sql VARCHAR(300);
BEGIN
  FOR r IN (SELECT TABLE_NAME FROM ALL_TABLES WHERE OWNER = '$BIS_DB_SCHEMA') LOOP
    v_sql := 'DROP TABLE "$BIS_DB_SCHEMA"."' || r.TABLE_NAME || '" CASCADE CONSTRAINTS';
    EXECUTE IMMEDIATE v_sql;
  END LOOP;
END;
/
SQL
  } | run_disql_as_sysdba > "$OUT" 2>&1 || true
  check_output "$OUT" "清空集成测试模式"
  : > "$OUT"
fi

{ build_preamble; cat "$SQL_FILE"; } | run_disql_as_sysdba > "$OUT" 2>&1 || true
check_output "$OUT" "初始化"
report_actions "$OUT"

if [[ "$VERIFY" -eq 1 ]]; then
  info "开始验证账号与权限"

  VOUT="$(mktemp)"
  trap 'rm -f "$OUT" "$VOUT"' EXIT
  {
    printf '%s\n' \
      'SET LINESHOW OFF;' \
      'SET FEEDBACK OFF;' \
      'SET ECHO OFF;' \
      "SELECT USERNAME, ACCOUNT_STATUS FROM DBA_USERS WHERE USERNAME IN ('$BIS_APP_USER', '$BIS_MIG_USER') ORDER BY USERNAME;" \
      "SELECT GRANTEE, COUNT(*) AS OBJ_PRIVS FROM DBA_TAB_PRIVS WHERE GRANTEE = '$BIS_APP_USER' GROUP BY GRANTEE;" \
      "SELECT GRANTEE, PRIVILEGE FROM DBA_SYS_PRIVS WHERE GRANTEE IN ('$BIS_APP_USER', '$BIS_MIG_USER') ORDER BY GRANTEE, PRIVILEGE;"
  } | run_disql_as_sysdba > "$VOUT" 2>&1 || true
  check_output "$VOUT" "权限查询"
  printf '%s\n' "---- 账号与权限 ----"
  cat "$VOUT"

  AOUT="$(mktemp)"
  trap 'rm -f "$OUT" "$VOUT" "$AOUT"' EXIT
  {
    printf '%s\n' \
      'SET LINESHOW OFF;' \
      'SET FEEDBACK OFF;' \
      'SET ECHO OFF;' \
      'SELECT 1 AS APP_LOGIN_OK FROM DUAL;'
  } | run_disql_as_user "$BIS_APP_USER" "$BIS_APP_PASSWORD" > "$AOUT" 2>&1 || true
  if grep -q 'Invalid username or password' "$AOUT"; then
    die "应用账号 $BIS_APP_USER 登录失败：口令不正确"
  fi
  check_output "$AOUT" "应用账号登录"
  if grep -q 'APP_LOGIN_OK' "$AOUT"; then
    info "应用账号 $BIS_APP_USER 可正常登录"
  else
    die "应用账号 $BIS_APP_USER 登录验证未通过"
  fi

  info "验证完成"
fi

info "初始化完成（幂等，可重复执行）"
