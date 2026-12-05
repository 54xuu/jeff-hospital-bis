# BIS Linux 离线安装与运维

安装包结构：

```
bis/
├── app/bis-server.jar        后端（内含前端静态资源）
├── bin/                      install.sh start.sh stop.sh upgrade.sh backup.sh restore.sh init-db-remote.sh
├── conf/
│   ├── env.example           环境变量模板（安装时复制为 bis.env，权限 600）
│   ├── systemd/bis.service   systemd 单元模板
│   └── nginx/                HTTP 与 HTTPS 反代模板
├── jdk/                      可选，打包时用 --with-jdk 携带
└── README.md                 本文件
```

## 安装

前提：目标机为 x86_64 Linux，已装 JDK 17（或包内自带 `jdk/`），能连通达梦 DM8；全程不需要联网。

```bash
tar -xzf bis-1.0.0-linux.tar.gz && cd bis
sudo ./bin/install.sh --prefix /opt/bis          # 装成 systemd 服务
# 或（无 systemd / 无 root）：
./bin/install.sh --prefix /home/bis/bis --no-systemd --port 8090
```

首次执行会生成 `/opt/bis/conf/bis.env` 并提示填写口令；**口令仍是 CHANGE_ME 时脚本不会启动**。
填好后再次执行 `install.sh` 即完成数据库账号初始化（幂等）与启动。

## 日常操作

| 操作 | systemd 安装 | 进程方式安装 |
| --- | --- | --- |
| 启动 | `systemctl start bis` | `/opt/bis/bin/start.sh` |
| 停止 | `systemctl stop bis` | `/opt/bis/bin/stop.sh` |
| 日志 | `journalctl -u bis -f` | `tail -f /opt/bis/logs/bis.log` |
| 健康检查 | `curl http://127.0.0.1:8080/api/health` | 同左（端口看 bis.env） |

## 升级

```bash
./bin/upgrade.sh --jar /tmp/bis-server-1.0.1.jar               # systemd
./bin/upgrade.sh --jar /tmp/bis-server-1.0.1.jar --no-systemd  # 进程方式
```

脚本会先把当前 jar 与配置备份到 `backup/upgrade-<时间>`，替换后重启并做健康检查；启动失败自动回滚。

## 备份与恢复

```bash
./bin/backup.sh                        # 数据库 dexp 导出 + 配置 + jar
./bin/backup.sh --out /data/backup     # 指定目录
./bin/restore.sh --from backup/manual-20261206090000
```

备份文件含业务数据，按敏感数据保管；不要放进代码仓库或公共网盘。

## 反向代理与 HTTPS

- `conf/nginx/bis.conf`：HTTP 反代；
- `conf/nginx/bis-https.conf`：HTTPS 反代（证书放 `/etc/bis/certs/`），启用后把 `BIS_SESSION_COOKIE_SECURE` 改为 `true`。

## 注意

- 不要用 `CHANGE_ME` 口令启动；`install.sh` 会拦截。
- 升级只换 jar，不改数据库结构；结构变更由后端启动时的迁移器按版本执行（迁移账号）。
- 数据库备份/恢复使用迁移账号（`BIS_MIG`），应用账号没有 DDL 与删除历史数据的权限。
