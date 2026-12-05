#!/usr/bin/env bash
#
# 组装 Linux 离线安装包：jar（含内置前端）+ 部署脚本 + 配置模板 + 说明。
#
# 用法：
#   deploy/packaging/build-package.sh                     # 输出到 .tmp/dist/bis-<版本>.tar.gz
#   deploy/packaging/build-package.sh --with-jdk /path/to/jdk   # 把 JDK 一起打进包（离线环境没有 JDK 时）
#   deploy/packaging/build-package.sh --out /data/packages
#
# 产物结构：
#   bis/
#   ├── app/bis-server.jar
#   ├── bin/        install.sh upgrade.sh backup.sh restore.sh
#   ├── conf/       env.example systemd/bis.service nginx/
#   ├── jdk/        （--with-jdk 时才有）
#   └── README.md
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$SCRIPT_DIR/../.." && pwd)"
OUT_DIR="$REPO/.tmp/dist"
WITH_JDK=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --with-jdk) WITH_JDK="${2:-}"; shift 2 ;;
    --out) OUT_DIR="${2:-}"; shift 2 ;;
    -h|--help) sed -n '2,20p' "$0"; exit 0 ;;
    *) echo "未知参数：$1" >&2; exit 1 ;;
  esac
done

VERSION="$(cd "$REPO/backend" && ./mvnw -q help:evaluate -Dexpression=project.version -DforceStdout 2>/dev/null | tail -1)"
[[ -n "$VERSION" ]] || { echo "读取版本号失败" >&2; exit 1; }
JAR="$REPO/backend/bis-server/target/bis-server-$VERSION.jar"

echo "== 1/4 构建后端（含内置前端）=="
(cd "$REPO/web" && pnpm build >/dev/null)
(cd "$REPO/backend" && ./mvnw -q -Pweb clean package -DskipTests)
[[ -f "$JAR" ]] || { echo "未找到 jar：$JAR" >&2; exit 1; }

STAGE="$(mktemp -d)"
trap 'rm -rf "$STAGE"' EXIT
PKG="$STAGE/bis"
mkdir -p "$PKG/app" "$PKG/bin" "$PKG/conf/systemd" "$PKG/conf/nginx"

echo "== 2/4 复制 jar 与脚本 =="
cp "$JAR" "$PKG/app/bis-server.jar"
cp "$SCRIPT_DIR/linux/"*.sh "$PKG/bin/"
chmod +x "$PKG/bin/"*.sh
cp "$SCRIPT_DIR/linux/env.example" "$PKG/conf/env.example"
cp "$SCRIPT_DIR/linux/bis.service" "$PKG/conf/systemd/bis.service"
cp "$SCRIPT_DIR/nginx/bis.conf" "$SCRIPT_DIR/nginx/bis-https.conf" "$PKG/conf/nginx/"
cp "$SCRIPT_DIR/linux/README.md" "$PKG/README.md"
chmod +x "$PKG/bin/"*.sh

if [[ -n "$WITH_JDK" ]]; then
  [[ -x "$WITH_JDK/bin/java" ]] || { echo "--with-jdk 指向的目录没有 bin/java：$WITH_JDK" >&2; exit 1; }
  echo "== 3/4 打包 JDK：$WITH_JDK =="
  mkdir -p "$PKG/jdk"
  cp -a "$WITH_JDK/." "$PKG/jdk/"
else
  echo "== 3/4 未打包 JDK（目标机需要预装 JDK 17）=="
fi

echo "== 4/4 生成压缩包 =="
mkdir -p "$OUT_DIR"
ARCHIVE="$OUT_DIR/bis-$VERSION-linux.tar.gz"
tar -C "$STAGE" -czf "$ARCHIVE" bis
echo "完成：$ARCHIVE（$(du -h "$ARCHIVE" | cut -f1)）"
