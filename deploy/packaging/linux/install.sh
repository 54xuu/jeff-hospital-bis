#!/usr/bin/env bash
#
# BIS Linux 离线安装脚本（幂等，可在目标服务器反复执行）
#
# 用法：
#   ./install.sh --prefix /opt/bis                          # 安装为 systemd 服务（需要 root）
#   ./install.sh --prefix /home/bis/bis --no-systemd --port 8090
#   ./install.sh --prefix /opt/bis --skip-db                # 数据库已经初始化过
#
# 选项：
#   --prefix <目录>    安装目录（默认 /opt/bis）
#   --port <端口>      后端端口（默认 8080，仅 --no-systemd 时生效；systemd 用 conf/bis.env）
#   --no-systemd       不安装 systemd 服务，后台进程方式启动
#   --skip-db          跳过数据库账号初始化
#   --no-start         只安装不启动
#
# 要求：目标机已安装 JDK 17（或包内自带 jdk/ 目录）、可连通达梦；不联网即可完成。
set -euo pipefail

PKG="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PREFIX="/opt/bis"
PORT=""
NO_SYSTEMD=0
SKIP_DB=0
NO_START=0
while [[ $# -gt 0 ]]; do
  case "$1" in
    --prefix) PREFIX="$2"; shift 2 ;;
    --port) PORT="$2"; shift 2 ;;
    --no-systemd) NO_SYSTEMD=1; shift ;;
    --skip-db) SKIP_DB=1; shift ;;
    --no-start) NO_START=1; shift ;;
    -h|--help) sed -n '2,22p' "$0"; exit 0 ;;
    *) echo "未知参数：$1" >&2; exit 1 ;;
  esac
done

info() { printf '提示：%s\n' "$*"; }
warn() { printf '警告：%s\n' "$*" >&2; }
die() { printf '错误：%s\n' "$*" >&2; exit 1; }

[[ -f "$PKG/app/bis-server.jar" ]] || die "安装包不完整：缺少 app/bis-server.jar"

info "检查运行环境"
if [[ -x "$PKG/jdk/bin/java" ]]; then
  JAVA_BIN="$PKG/jdk/bin/java"
  info "使用安装包内置 JDK：$JAVA_BIN"
else
  JAVA_BIN="$(command -v java || true)"
  [[ -n "$JAVA_BIN" ]] || die "未找到 java：请安装 JDK 17，或用 --with-jdk 重新打包携带 JDK"
  JAVA_VERSION="$("$JAVA_BIN" -version 2>&1 | head -1)"
  case "$JAVA_VERSION" in
    *'"17.'*|*'"21.'*) info "使用系统 JDK：$JAVA_VERSION" ;;
    *) warn "JDK 版本未在验证范围（$JAVA_VERSION），建议 JDK 17" ;;
  esac
fi
command -v tar >/dev/null || die "缺少 tar"
df -Pk "$(dirname "$PREFIX")" 2>/dev/null | awk 'NR==2 { if ($4 < 1048576) exit 1 }' || \
  warn "安装目录所在分区剩余空间不足 1GB，请确认"

info "创建目录：$PREFIX/{app,bin,conf,conf/certs,logs,backup,data/upload}"
mkdir -p "$PREFIX/app" "$PREFIX/bin" "$PREFIX/conf" "$PREFIX/conf/certs" "$PREFIX/logs" "$PREFIX/backup" "$PREFIX/data/upload"

info "复制程序与脚本"
install -m 0644 "$PKG/app/bis-server.jar" "$PREFIX/app/bis-server.jar"
install -m 0755 "$PKG/bin/"*.sh "$PREFIX/bin/"

if [[ ! -f "$PREFIX/conf/bis.env" ]]; then
  install -m 0600 "$PKG/conf/env.example" "$PREFIX/conf/bis.env"
  if [[ -n "$PORT" ]]; then
    sed -i "s/^BIS_SERVER_PORT=.*/BIS_SERVER_PORT=$PORT/" "$PREFIX/conf/bis.env"
  fi
  warn "已生成配置模板 $PREFIX/conf/bis.env，请填写达梦与管理员口令后重新执行（口令仍是 CHANGE_ME 时不会启动）"
else
  info "配置文件已存在，保持不覆盖：$PREFIX/conf/bis.env"
fi

if [[ -f "$PKG/conf/systemd/bis.service" ]]; then
  install -m 0644 "$PKG/conf/systemd/bis.service" "$PREFIX/conf/bis.service"
fi

if [[ -d "$PKG/conf/nginx" ]]; then
  mkdir -p "$PREFIX/conf/nginx"
  install -m 0644 "$PKG/conf/nginx/"*.conf "$PREFIX/conf/nginx/"
fi

if grep -q "CHANGE_ME" "$PREFIX/conf/bis.env"; then
  warn "配置里仍有 CHANGE_ME 占位值，先填写后再启动；本次安装结束"
  exit 0
fi

if [[ "$SKIP_DB" -eq 0 && -x "$PREFIX/bin/init-db-remote.sh" ]]; then
  info "初始化数据库账号（如已初始化会幂等跳过）"
  "$PREFIX/bin/init-db-remote.sh" --env "$PREFIX/conf/bis.env" || warn "数据库初始化未完成，请按提示处理后重试"
fi

if [[ "$NO_START" -eq 1 ]]; then
  info "按要求不启动；手动启动：$PREFIX/bin/start.sh"
  exit 0
fi

if [[ "$NO_SYSTEMD" -eq 1 ]]; then
  info "后台进程方式启动（不安装 systemd）"
  "$PREFIX/bin/start.sh"
else
  command -v systemctl >/dev/null || die "没有 systemctl；请加 --no-systemd"
  BIS_USER="${SUDO_USER:-$(id -un)}"
  BIS_JAVA="$JAVA_BIN"
  sed -e "s#@BIS_USER@#$BIS_USER#" -e "s#@BIS_HOME@#$PREFIX#" -e "s#@BIS_JAVA@#$BIS_JAVA#" \
    "$PREFIX/conf/bis.service" >/etc/systemd/system/bis.service
  systemctl daemon-reload
  systemctl enable bis.service >/dev/null
  systemctl restart bis.service
  info "已安装并启动 systemd 服务 bis.service（用户 $BIS_USER，目录 $PREFIX）"
fi

info "安装完成。健康检查：http://127.0.0.1:$(grep '^BIS_SERVER_PORT=' "$PREFIX/conf/bis.env" | cut -d= -f2)/api/health"
