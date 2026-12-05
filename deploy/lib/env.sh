#!/usr/bin/env bash
#
# 部署脚本公共函数（被 deploy/*.sh source，不单独执行）。
#
# 约定：口令只从 deploy/.env 或环境变量读取，不写入仓库、不打印到日志；
#       .env 只按 KEY=VALUE 解析，不执行其中的任何代码。

# bis_die <消息>：打印错误并退出
bis_die() {
  printf '错误：%s\n' "$*" >&2
  exit 1
}

# bis_load_env_file <文件路径> [变量名...]
#
# 读取 env 文件并导出变量。
#   - 不指定变量名：导出文件中的全部 KEY=VALUE；
#   - 指定变量名：只导出列出的变量，其余（例如仅 docker compose 需要的 SYSDBA 口令）不导出。
# 环境变量已显式设置时优先于文件；值两端的空白与成对引号会被去掉。
bis_load_env_file() {
  local file="$1"
  local filtered=0
  if [[ $# -gt 1 ]]; then
    filtered=1
  fi
  [[ -f "$file" ]] || return 0

  local -A wanted=()
  local key
  if [[ "$filtered" == 1 ]]; then
    for key in "${@:2}"; do
      wanted["$key"]=1
    done
  fi

  local line value
  while IFS= read -r line || [[ -n "$line" ]]; do
    line="${line%$'\r'}"
    [[ -z "${line//[[:space:]]/}" ]] && continue
    [[ "$line" =~ ^[[:space:]]*# ]] && continue
    [[ "$line" != *=* ]] && continue
    key="${line%%=*}"
    value="${line#*=}"
    key="${key//[[:space:]]/}"
    if [[ "$filtered" == 1 && -z "${wanted[$key]:-}" ]]; then
      continue
    fi
    value="${value#"${value%%[![:space:]]*}"}"
    value="${value%"${value##*[![:space:]]}"}"
    # 去掉成对引号
    if [[ "$value" == \"*\" && ${#value} -ge 2 ]]; then value="${value:1:${#value}-2}"; fi
    if [[ "$value" == \'*\' && ${#value} -ge 2 ]]; then value="${value:1:${#value}-2}"; fi
    # 环境变量已显式设置时不覆盖
    if [[ -z "${!key:-}" ]]; then
      export "$key=$value"
    fi
  done <"$file"
}

# bis_require_var <变量名>
#
# 校验必需变量：不能为空、不能是 CHANGE_ME 占位值；
# 不能含 disql 与 compose 变量替换的敏感字符（& $ ' " ` \ 与空格）。
bis_require_var() {
  local name="$1"
  local value="${!name:-}"
  [[ -n "$value" ]] || bis_die "缺少必需变量 $name，请在 .env 或环境中设置"
  case "$value" in
    CHANGE_ME*) bis_die "变量 $name 仍是占位值，请改成真实口令" ;;
  esac
  if [[ "$value" == *[\&\$\'\"\`\\]* || "$value" == *" "* ]]; then
    bis_die "变量 $name 含有 & \$ ' \" \` \\ 或空格，请更换口令"
  fi
}
