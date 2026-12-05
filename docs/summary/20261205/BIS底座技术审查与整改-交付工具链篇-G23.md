# BIS 底座技术审查与整改 · 交付工具链篇（G23）

- 日期：2026-12-06
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐能力.md`（G23 见 git log）
- 状态：已完成（G23 Linux 离线安装升级备份工具链）
- 未决事项：
  - systemd 安装路径未在本机实测（本机无 root 且不装服务），验收走的是 `--no-systemd` 进程方式；systemd 单元由安装脚本渲染，逻辑已审阅
  - 原生达梦（`BIS_NATIVE=1`）的建库脚本已就绪，但本机达梦在容器内，未在原生实例上实测

本篇是 [`BIS底座技术审查与整改.md`](BIS底座技术审查与整改.md) 的分篇。

## G23 Linux 交付工具链

### 发现

- 交付只有仓库里的开发脚本：客户服务器上要手工建目录、写 env、配 systemd、记备份命令；没有安装包，也没有升级与回滚。
- 建库脚本依赖 Docker（`docker exec` 进达梦容器），原生安装的达梦用不了。

### 修复

- `deploy/packaging/build-package.sh`：组装 `bis-<版本>-linux.tar.gz`（jar 已内置前端 + 脚本 + 配置模板 + systemd/Nginx 模板 + 中文说明）；`--with-jdk` 可把 JDK 一起打入离线包；`--out` 指定输出目录。
- `deploy/packaging/linux/`：
  - `install.sh`：检查 JDK 与磁盘、建目录、复制程序、生成 `conf/bis.env`（权限 600）、口令仍是 CHANGE_ME 时拒绝启动；支持 `--no-systemd`、`--skip-db`、`--no-start`；systemd 模式下渲染单元并 enable/restart；
  - `start.sh` / `stop.sh`：进程方式启停（端口占用检查、健康检查等待）；
  - `upgrade.sh`：备份当前 jar 与配置 → 替换 → 重启 → 健康检查，失败自动回滚；
  - `backup.sh`：dexp 逻辑导出（本机 or 容器）+ 配置 + jar，目录 700、文件 600；
  - `restore.sh`：停止 → dimp 导入（`IGNORE=Y`、`TABLE_EXISTS_ACTION=TRUNCATE`、非交互）→ 可选恢复配置 → 启动；
  - `init-db-remote.sh`：调用仓库 `init-db.sh`；
  - Nginx HTTP/HTTPS 模板、中文安装与运维说明。
- `deploy/init-db.sh` 支持 `BIS_NATIVE=1`：用本机 `disql` 直连执行同一份 SQL；`deploy/db/native/README.md` 说明用法。

### 验收（按计划命令）

```bash
deploy/packaging/build-package.sh                                    # 生成 67MB 安装包
tar -xzf ... && bis/bin/install.sh --prefix .../.tmp/it-install --no-systemd --port 8090 --skip-db --no-start
bis/bin/start.sh                                                     # 8090 就绪，/api/health 200、/ 200
bis/bin/upgrade.sh --jar <同一个 jar> --no-systemd                    # 备份 → 替换 → 重启 → 就绪
bis/bin/backup.sh                                                    # dexp 导出 316KB dmp + 配置 + jar
bis/bin/restore.sh --from <备份目录>                                  # dimp 导入成功 → 恢复配置 → 启动，登录 200
```

过程中的两个真实问题：

1. 安装包原先只带 4 个脚本，漏了 `start.sh` / `stop.sh`，`--no-systemd` 安装后无法启动。改为复制 `linux/*.sh`。
2. `dimp` 在目标表已存在时会交互式询问，脚本里会陷入 `input err, input again` 死循环（还留下 99% CPU 的僵尸进程）。改为 `IGNORE=Y` + `TABLE_EXISTS_ACTION=TRUNCATE` + `</dev/null`，并给每次恢复生成独立的日志文件名，避免并发时抢同一日志。

### 验证结果

- 安装 → 启动 → 升级 → 备份 → 恢复全流程走通，恢复后 8090 登录 `/api/system/auth/me` 返回 200。
- 备份产物：316KB dmp、`bis.env`、jar，权限 600；恢复日志按时间戳独立。

### 给后续任务的注意事项

- 交付给客户前先 `build-package.sh` 出包，不要直接拷 jar；口令只写 `conf/bis.env`。
- 升级脚本自动回滚的前提是备份目录可写（`<prefix>/backup`），安装时不要把它指到只读分区。
- `dimp/dexp` 的所有调用必须非交互：`IGNORE=Y`、`TABLE_EXISTS_ACTION=TRUNCATE`、stdin 接 `/dev/null`；否则在自动化脚本里会挂死。
- 原生达梦用 `BIS_NATIVE=1`；同一份 SQL 不要在容器与原生之间分叉。
