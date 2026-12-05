# 原生达梦建库（不依赖 Docker）

`deploy/init-db.sh` 优先使用达梦容器；在客户服务器上通常是原生安装的达梦，此时：

1. 确认 `disql` 在 `/opt/dmdbms/bin/disql`（或加入 PATH）；
2. 执行：

```bash
BIS_NATIVE=1 BIS_ENV_FILE=deploy/.env deploy/init-db.sh
```

脚本会用本机 `disql` 以 SYSDBA 连接 `BIS_DB_HOST:BIS_DB_PORT` 执行 `deploy/sql/00_init_schema.sql`。
SQL 与容器方式完全一致（同一份脚本、同样的幂等策略）。

集成测试模式同理：`BIS_NATIVE=1 deploy/init-db.sh --test`。
