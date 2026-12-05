# BIS 部署说明（达梦 DM8 + 可选 Redis）

本目录提供本地可重复部署：达梦 DM8 与 Redis 容器、数据卷持久化、口令外置、库账号初始化脚本。
Redis 默认启用；小规模单机部署可以把存储类型设为 `memory`，此时只需要 JDK 与达梦（见第 5 节「存储类型」）。

```
deploy/
├── docker-compose.yml     达梦 + Redis，端口只绑 127.0.0.1，两者都挂数据卷
├── .env.example           变量占位（仓库只提交这个）
├── .env                   真实口令（已被 .gitignore 忽略，不提交）
├── init-db.sh             幂等初始化业务模式与业务账号
└── sql/00_init_schema.sql 初始化 SQL（不含口令）
```

## 1. 达梦镜像与部署方式

镜像：`xuxuclassmate/dameng:20251203`（锁定 tag，不使用 `latest`）。

从 hub 页面（`https://hub.docker.com/r/xuxuclassmate/dameng`）抓取到的要点：

- 镜像为达梦 DM8 8.1.2；`latest` 是精简稳定版，`20251203` 是含最新补丁的较大镜像；
- hub 页面给出的启动示例：

  ```bash
  docker run -d -p 5236:5236 --restart=always --name dameng --privileged=true \
    -e PAGE_SIZE=16 -e LD_LIBRARY_PATH=/opt/dmdbms/bin -e INSTANCE_NAME=dm8db \
    xuxuclassmate/dameng
  ```

- 需要 `--privileged`；`LD_LIBRARY_PATH=/opt/dmdbms/bin`；
- 默认账号 `SYSDBA`，默认口令在 hub 页面公开；**必须修改**。

本仓库的 `docker-compose.yml` 在此基础上补齐了：`PAGE_SIZE=16`、`CASE_SENSITIVE=1`、`CHARSET=1`、口令从环境变量注入、端口只绑 `127.0.0.1`、数据卷持久化。

### 镜像实际行为（本机实测）

镜像启动命令为 `/bin/bash /opt/startup.sh`，实测行为：

- 数据目录 `/opt/dmdbms/data`，实例目录 `/opt/dmdbms/data/DAMENG`，日志目录 `/opt/dmdbms/log`；
- 仅当 `/opt/dmdbms/data/DAMENG` **不存在**时才执行 `dminit` 初始化，因此挂载数据卷后首次启动初始化一次，后续重启保留数据；
- 支持的环境变量：`SYSDBA_PWD`、`SYSAUDITOR_PWD`、`CHARSET`（默认 1）、`INSTANCE_NAME`、`PAGE_SIZE`（默认 8）、`CASE_SENSITIVE`（默认 1）、`SYSSSO_PWD`（可选）。

### 默认口令注意事项

- 镜像对 `SYSDBA` / `SYSAUDITOR` 内置了默认口令（hub 页面公开值），未传 `SYSDBA_PWD` / `SYSAUDITOR_PWD` 时会落到默认值。
- **默认口令必须改**。本仓库的 `docker-compose.yml` 用 `${VAR:?必须设置 ...}` 强制要求显式提供口令，未提供时 compose 直接报错，不会用默认值启动。
- **仓库不提交任何真实口令**：`deploy/.env` 被 `.gitignore` 忽略，仓库只提交 `.env.example`（占位值）。不要把真实口令写进 compose 文件、SQL 文件、脚本或文档。

## 2. `ENABLE_BLOB_CMP_FLAG`

hub 页面说明：该参数控制大字段比较能力，`0` 不支持大字段比较、`1` 支持，开启方式：

```sql
sp_set_para_value(1, 'ENABLE_BLOB_CMP_FLAG', 1);
```

本机现有实例实测 `ENABLE_BLOB_CMP_FLAG = 1`（已开启）。若后续在其它实例上遇到大字段（`CLOB` / `BLOB` / `TEXT`）比较报错，先确认该参数值。

## 3. 当前部署状态（2026-12-05 实测）

本机已按本目录的 compose 部署并运行，两个容器都挂了命名卷：

| 容器 | 镜像 | 端口 | 数据卷 |
| --- | --- | --- | --- |
| `bis-dm8` | `xuxuclassmate/dameng:20251203` | `127.0.0.1:5236` | `jeff-hospital-bis_bis_dm_data`、`jeff-hospital-bis_bis_dm_log` |
| `bis-redis` | `redis:7.4-alpine` | `127.0.0.1:6379` | `jeff-hospital-bis_bis_redis_data` |

实测结论：

- 实例参数：`COMPATIBLE_MODE=0`（达梦原生模式，**不能用 MySQL 语法**）、`CASE_SENSITIVE=1`、`CHARSET=1`、`PAGE_SIZE=16`、`ENABLE_BLOB_CMP_FLAG=1`、`GRANT_SCHEMA=0`；
- 业务模式 `BIS`，属主为迁移账号 `BIS_MIG`；应用账号 `BIS_APP` 仅 `CREATE SESSION` + 逐表 DML（按最小权限矩阵：审计表 `SYS_AUDIT_LOG` 只增不改、版本记录表 `BIS_SCHEMA_VERSION` 只读，其余表完整 DML）；
- `disql`（`/opt/dmdbms/bin/disql`）可正常登录；`dexp` / `dimp` 可用于备份与恢复；
- 数据已持久化到宿主机卷，删除或重建容器不会丢数据（`docker-compose down` 不删命名卷）。

### 历史容器处理记录

- 旧容器 `jeff-bis-dm8` **没有数据卷**（数据写在容器可写层，约 8.6 GB，删容器即丢）。已按用户确认处理：先用 `dexp` 全库导出备份，再删除旧容器。备份文件在 `.tmp/dm-backup-20261205/bis_full.dmp`（`.tmp/` 不入库，需要长期保留请移到仓库外）。
- 旧容器 `jeff-bis-redis` 已停止（`Exited`），**未删除**，其数据卷保留；确认不再需要后可手工 `docker rm` 与清理卷。

### 备份与恢复

```bash
# 在容器内导出，再 docker cp 到宿主机
docker exec -i bis-dm8 bash -lc \
  'PW="$SYSDBA_PWD"; /opt/dmdbms/bin/dexp USERID=SYSDBA/"$PW"@localhost:5236 \
   DIRECTORY=/tmp FILE=bis_backup.dmp SCHEMAS=BIS'
docker cp bis-dm8:/tmp/bis_backup.dmp ./bis_backup.dmp
```

需要全库备份时把 `SCHEMAS=BIS` 换成 `FULL=Y`。导出文件请放到仓库外或 `.tmp/`。恢复用 `dimp`，参数形式与 `dexp` 一致。

## 4. 启动环境

```bash
cd deploy
cp .env.example .env     # 填入真实口令
/home/xujian/bin/docker-compose up -d
/home/xujian/bin/docker-compose ps
```

### `docker-compose` 命令用法

本机**没有 `docker compose` 插件**（`docker compose` 报 `unknown command`），使用独立命令：

```bash
/home/xujian/bin/docker-compose version    # Docker Compose version v2.39.3
```

常用命令（把 `docker-compose` 换成 `/home/xujian/bin/docker-compose`）：

```bash
docker-compose up -d          # 启动
docker-compose ps             # 查看状态
docker-compose logs -f dameng # 看达梦日志
docker-compose restart dameng # 重启
docker-compose down           # 停止并移除容器（数据卷保留）
```

`down` 不会删除命名卷（`bis_dm_data`、`bis_dm_log`、`bis_redis_data`），数据保留。

### 端口与容器名

- 达梦：`127.0.0.1:${BIS_DB_PORT:-5236}` → 容器 `bis-dm8`
- Redis：`127.0.0.1:${BIS_REDIS_PORT:-6379}` → 容器 `bis-redis`

端口只绑定回环地址，不对局域网暴露。

## 5. `.env` 用法

```bash
cd deploy
cp .env.example .env
```

变量说明：

| 变量 | 说明 |
| --- | --- |
| `BIS_DB_HOST` / `BIS_DB_PORT` | 应用连接达梦的地址与端口 |
| `BIS_DB_SCHEMA` | 业务模式，固定 `BIS` |
| `BIS_DB_SYSDBA_PASSWORD` | 达梦 SYSDBA 口令（compose 强制要求，覆盖镜像默认值） |
| `BIS_DB_SYSAUDITOR_PASSWORD` | 达梦 SYSAUDITOR 口令（compose 强制要求） |
| `BIS_APP_USER` / `BIS_APP_PASSWORD` | 应用运行账号，固定 `BIS_APP`，仅 DML |
| `BIS_MIG_USER` / `BIS_MIG_PASSWORD` | 迁移账号，固定 `BIS_MIG`，可 DDL |
| `BIS_STORE_TYPE` | 存储类型，`redis`（默认）或 `memory`，可选。必须用环境变量设置，见下方「存储类型」 |
| `BIS_STORE_MAX_ENTRIES` | 内存模式下进程内缓存最多保留的条目数，默认 `100000`，可选 |
| `BIS_REDIS_HOST` / `BIS_REDIS_PORT` / `BIS_REDIS_PASSWORD` / `BIS_REDIS_DATABASE` | Redis 连接与库号，仅 `BIS_STORE_TYPE=redis` 时需要 |
| `BIS_ADMIN_USERNAME` / `BIS_ADMIN_PASSWORD` | 后端首次启动初始化管理员用 |
| `BIS_APP_KEY` | 应用标识，默认 `bis`，可选。派生会话 Cookie 名（`<key>_SESSION`）与 Redis 键前缀（`<key>:…`）；同一浏览器域或同一 Redis 下部署多个系统时必须各不相同，并与 `web/public/platform-config.json` 的 `AppKey` 保持一致 |

口令请只用大小写字母、数字与 `_`；**不要**使用 `&`、`$`、`'`、`"`、`` ` ``、`\` 与空格（compose 与 disql 的变量替换会受影响，`init-db.sh` 会直接报错拦截）。`.env` 已被 `.gitignore` 忽略，不要提交。

### 存储类型：`redis` 与 `memory`

| 项目 | `BIS_STORE_TYPE=redis`（默认） | `BIS_STORE_TYPE=memory` |
| --- | --- | --- |
| 会话、登录失败计数、在线会话登记 | 存 Redis | 存后端进程内存 |
| 依赖 | JDK、达梦、Redis | 只要 JDK 与达梦 |
| 多实例部署 | 支持，会话在 Redis 中共享 | 不支持，各实例会话互不可见 |
| 后端重启 | 会话保留 | 全部会话失效，用户重新登录，失败计数清零 |
| 必需的 Redis 变量 | `BIS_REDIS_PASSWORD`（其余有默认值） | 不需要，设了也不生效 |
| 启动自检 | 数据库、迁移状态、Redis | 数据库、迁移状态 |

```bash
# 内存模式：在 deploy/.env 中设置，或启动时临时指定
BIS_STORE_TYPE=memory deploy/run-backend.sh
```

注意事项：

- 必须通过**环境变量** `BIS_STORE_TYPE=memory` 开启，不要改配置项 `bis.store.type`。启动入口读到该变量后会激活 `store-memory` 配置档，排除 Redis 自动配置；只改配置项时后端拒绝启动并给出中文提示。
- 取值不区分大小写；其余取值（如 `mysql`）启动失败并提示「只能是 redis 或 memory」。
- `redis` 模式缺少 `BIS_REDIS_PASSWORD` 时启动失败；`memory` 模式下 `run-backend.sh` 仍会导出 `BIS_REDIS_*`，但后端不连接 Redis。
- 两种模式的会话超时、Cookie 名（`<BIS_APP_KEY>_SESSION`）与滑动过期规则完全一致；两种模式都经由 Spring Session 过滤器处理会话，内存模式只是把会话仓库换成了进程内实现。
- `application-network.yaml` 分两段：第一段是与存储类型无关的运行参数；第二段是 Redis 专属的连接池、会话与缓存设置，激活条件为 `network & !store-memory`。给 Redis 增加专属配置时放到第二段。配置档有先后（`store-memory` 先、`network` 后），同名配置后者生效，因此不能指望 `store-memory` 段盖过整个 `network` 文件。

## 6. 库账号初始化

```bash
cd deploy
./init-db.sh                # 初始化 + 验证
./init-db.sh --no-verify    # 只初始化
./init-db.sh --test         # 初始化集成测试模式 BIS_IT（会清空该模式的表后重建）
```

`--test` 只创建并清空**测试模式** `BIS_IT`（默认，可用 `BIS_TEST_SCHEMA` 改名），业务模式 `BIS` 的数据不受任何影响。
集成测试的运行方式：

```bash
cd deploy && ./init-db.sh --test
cd ../backend && set -a && . ../deploy/.env && set +a && ./mvnw -q -Pdm-it verify
```

可选环境变量：`BIS_DM_CONTAINER`（指定达梦容器名，默认自动探测 `bis-dm8` → `jeff-bis-dm8`）、`BIS_ENV_FILE`（指定 env 文件）。

### 做了什么

用 SYSDBA 执行 `sql/00_init_schema.sql`：

1. 建迁移账号 `BIS_MIG`（不存在才建）；
2. 建应用运行账号 `BIS_APP`（不存在才建）；
3. 授予系统权限：迁移账号 `CREATE SESSION` + `CREATE TABLE / VIEW / INDEX / SEQUENCE / PROCEDURE / TRIGGER`；应用账号仅 `CREATE SESSION`；
4. 建业务模式 `BIS`，**属主设为迁移账号**（不存在才建）；
5. 授权同步：按最小权限矩阵把模式 `BIS` 下已有表的权限授予应用账号，视图（`SELECT`）、序列（`SELECT`）照常授予，并回收应用账号在受限表上多出的权限。

最小权限矩阵（`SYSDBA` 的初始化脚本与后端迁移器 `DatabaseMigrator.grantDml` 各同步一次，两处必须保持一致）：

| 表 | 应用账号权限 | 原因 |
| --- | --- | --- |
| `SYS_AUDIT_LOG` | `SELECT`、`INSERT` | 审计日志只追加，应用账号不能改写或删除已写入的记录 |
| `BIS_SCHEMA_VERSION` | `SELECT` | 迁移版本记录只由迁移账号写入 |
| 其余表 | `SELECT`、`INSERT`、`UPDATE`、`DELETE` | 正常业务读写 |

后端每次启动时，迁移器都会按矩阵重新同步，并回收它此前多授的权限；因此即使数据库是用旧版本脚本初始化的，升级后也会自动收敛到最小权限。

### 幂等与安全

- 对象已存在则跳过并给出中文提示；**不 DROP、不 TRUNCATE、不清空任何已有对象与数据**；
- 不修改已存在账号的口令；
- 不删除或重建容器，不删除任何数据；
- 口令从环境变量传入，**不写入 SQL 文件、不打印到日志**（脚本用 disql 的 `DEFINE` 变量注入，并开启 `SET ECHO OFF` / `SET VERIFY OFF` 关闭语句回显与变量替换回显）；
- 迁移账号新建对象后，**重新执行 `./init-db.sh`** 即可补齐应用账号权限。

### 达梦权限模型（实测结论，编写迁移脚本时必读）

本机实例实测（`COMPATIBLE_MODE=0`、`GRANT_SCHEMA=0`）：

- `GRANT ... ON SCHEMA <模式> TO <用户>` **不可用**（报 `-2201 Invalid database object`）；模式级权限需要 INI 参数 `GRANT_SCHEMA=1`，当前为 `0`；
- SYSDBA **无法授予 `CREATE ANY TABLE` 等 ANY 权限**（报 `-5567 Grantor no granted privilege`）；
- 非属主账号**无法在其他模式内建对象**（报 `-5515 No create table privilege`），即使已有 `CREATE TABLE` 系统权限；
- 因此**业务模式必须由迁移账号拥有**，迁移脚本才能在其中建表。`init-db.sh` 在新建模式时把属主设为 `BIS_MIG`；
- 模式已存在时脚本**不会变更属主**（避免破坏已有数据），只打印警告。若该模式属主不是迁移账号，迁移脚本将无法在其中建表——此时请改用全新实例（由脚本创建模式），或由 DBA 人工处理；
- 达梦**不存在** `CREATE FUNCTION` / `CREATE TYPE` 系统权限（实测语法错误），存储函数由 `CREATE PROCEDURE` 权限覆盖；本项目不使用存储过程；
- 对象级授权 `GRANT SELECT, INSERT, UPDATE, DELETE ON <模式>.<表> TO <用户>` 可用，重复授权不报错；越权操作返回 `-5501`（无 INSERT 权限）、`-5502`（无 DELETE 权限）、`-5503`（无 UPDATE 权限）；
- 达梦的 `ALL_TAB_PRIVS` 列名为 `OWNER`（不是 Oracle 的 `TABLE_SCHEMA`）；按授权人各记一行，`SYSDBA` 与迁移账号分别授权时同一权限会出现两行；
- PL/SQL 块内**不能出现中文**（disql 在 POSIX locale 下会报 `-2007` 语法错误），块内注释必须用 ASCII；
- `CREATE SCHEMA` 语句会让 disql 进入续行模式并吞掉后续语句，因此脚本中通过 PL/SQL `EXECUTE IMMEDIATE` 执行。

### 验证方式

`init-db.sh` 默认会做验证：

1. 以 SYSDBA 查询 `DBA_USERS`（账号状态）、`DBA_SYS_PRIVS`（系统权限）、`DBA_TAB_PRIVS`（对象权限数量）并打印；
2. 以应用账号实际登录并执行 `SELECT 1 FROM DUAL`，确认可登录。

手工验证示例：

```bash
# 账号与权限
docker exec -i bis-dm8 bash -lc 'PW="$SYSDBA_PWD"; /opt/dmdbms/bin/disql SYSDBA/"$PW"@localhost:5236' <<'EOF'
SET LINESHOW OFF;
SELECT USERNAME, ACCOUNT_STATUS FROM DBA_USERS WHERE USERNAME IN ('BIS_APP','BIS_MIG');
SELECT GRANTEE, COUNT(*) FROM DBA_TAB_PRIVS WHERE GRANTEE='BIS_APP' GROUP BY GRANTEE;
EOF

# 应用账号登录
docker exec -i bis-dm8 bash -lc '/opt/dmdbms/bin/disql BIS_APP/"$BIS_APP_PASSWORD"@localhost:5236' <<'EOF'
SET LINESHOW OFF;
SELECT 1 AS APP_LOGIN_OK FROM DUAL;
EOF
```

验证通过的判据：

- `BIS_APP`、`BIS_MIG` 均为 `OPEN`；
- `BIS_APP` 只有 `CREATE SESSION` 系统权限，对象权限符合最小权限矩阵（审计表 `SELECT` / `INSERT`，版本记录表仅 `SELECT`，其余表完整 DML）；
- `BIS_APP` 对审计表的 `UPDATE`（`-5503`）、`DELETE`（`-5502`）与对版本记录表的 `INSERT` / `UPDATE` / `DELETE` 均被拒绝；对普通表能 `SELECT` / `INSERT` / `UPDATE` / `DELETE`，但 `CREATE TABLE`（`-5515`）、`DROP TABLE`（`-5535`）、`ALTER TABLE`（`-5550`）、`TRUNCATE`（`-5564`）均被拒绝；
- `BIS_MIG` 可在模式 `BIS` 内建表、建索引、建序列、`COMMENT ON`、`ALTER TABLE`。

### 启动后端与健康检查

```bash
cd backend && ./mvnw -q clean package     # 产出 bis-server/target/bis-server-1.0.0.jar
deploy/run-backend.sh                     # 加载 deploy/.env 中应用所需的变量并启动
deploy/run-backend.sh --server.port=8090  # 追加的参数原样传给 jar
```

`run-backend.sh` 只导出应用运行需要的变量；`BIS_DB_SYSDBA_PASSWORD`、`BIS_DB_SYSAUDITOR_PASSWORD`（仅 docker compose 需要）不会进入后端进程环境。可用 `BIS_ENV_FILE` 指定 env 文件、`BIS_JAR` 指定 jar 路径、`JAVA_HOME` 指定 JDK。部署脚本的公共函数在 `deploy/lib/env.sh`。

健康检查：

| 端点 | 访问要求 | 返回 |
| --- | --- | --- |
| `GET /api/health` | 匿名 | 只有 `status`（`UP` / `DOWN`），任一依赖不可用返回 HTTP 503；供负载均衡与监控探活 |
| `GET /api/health/details` | 需登录 | `store`（`redis` / `memory`）、`database`、`redis`（仅 Redis 模式返回）、`schemaVersion`（最新迁移版本）等，供运维排障 |

迁移校验和：已执行脚本的校验和与当前脚本不一致时，后端**默认中止启动**（`BIS_MIGRATION_FAIL_ON_CHECKSUM_MISMATCH` 默认 `true`）。已执行的迁移脚本不得修改，只能新增版本；确认过差异后可临时设为 `false` 先启动再处理。

医院数据隔离：带 `HOSPITAL_ID` 的表（`DEPT`、`PATIENT`，此后新增的流程、检验等表）由 MyBatis 拦截器自动追加
`HOSPITAL_ID IN (授权医院)`，医院表按主键 `ID` 隔离；全局表（用户、角色、权限、审计）不追加条件。
未登记的表执行 SQL 会直接报错，新增表时必须在所属模块登记（见后端 `HospitalScopeContributor`）。

表命名约定：底座表用 `SYS_` 前缀，流程表用 `WF_` 前缀，业务域表不加前缀（`HOSPITAL`、`DEPT`、`PATIENT`，V7 起由 `BIS_` 前缀改名）。迁移脚本放在各模块自己的 `src/main/resources/db/migration/dm/`，跨模块脚本放在 `bis-server`；后端启动时按 `classpath*:db/migration/dm/V*__*.sql` 汇总全部模块的脚本。PL/SQL 块以 `END;` 结束、其后单独一行写 `/`；脚本内不要写死模式名，用 `SYS_CONTEXT('USERENV','CURRENT_SCHEMA')` 取当前模式，以便在测试模式上重放。

## 7. 常见问题

- **compose 报「必须设置 BIS_DB_SYSDBA_PASSWORD」**：没有 `.env` 或口令仍是占位值，按第 5 节填写。
- **启动报「缺少Redis口令（spring.data.redis.password）」**：默认是 `redis` 模式，按第 5 节填写 `BIS_REDIS_PASSWORD`；不需要 Redis 时改设 `BIS_STORE_TYPE=memory`。
- **启动报「存储类型为 memory，但未激活 store-memory 配置档」**：直接改了配置项 `bis.store.type`，请改为设置环境变量 `BIS_STORE_TYPE=memory` 后重启。
- **启动报「存储类型为 redis，但没有装配 Redis 连接工厂」**：Redis 自动配置被误排除，或只改了配置项却没有重启进程，请检查环境变量 `BIS_STORE_TYPE` 与启动方式。
- **端口冲突**：已有其它达梦 / Redis 容器占用 `5236` / `6379` 时会冲突，先停掉占用端口的容器。
- **`init-db.sh` 报「找不到达梦容器」**：先启动 compose，或用 `BIS_DM_CONTAINER=jeff-bis-dm8` 指定现有容器。
- **SQL 里的中文字面量报 `-2048`**：达梦 disql 在 POSIX locale 下无法解析中文字面量，因此 `00_init_schema.sql` 全为 ASCII，中文提示由 `init-db.sh` 打印。

## 离线安装包（Linux）

```bash
deploy/packaging/build-package.sh                      # 输出 .tmp/dist/bis-<版本>-linux.tar.gz
deploy/packaging/build-package.sh --with-jdk /usr/lib/jvm/java-17-openjdk-amd64
```

安装包内含 jar（已内置前端）、安装/升级/备份/恢复脚本、配置模板、systemd 单元与 Nginx 模板，目标机不需要联网。
安装与运维步骤见包内 `README.md`（仓库内为 `deploy/packaging/linux/README.md`）。

## 原生达梦（不依赖 Docker）

`init-db.sh` 默认用达梦容器；在客户服务器上是原生安装时：

```bash
BIS_NATIVE=1 BIS_ENV_FILE=deploy/.env deploy/init-db.sh
BIS_NATIVE=1 deploy/init-db.sh --test
```

脚本改用本机 `/opt/dmdbms/bin/disql` 直连 `BIS_DB_HOST:BIS_DB_PORT`，SQL 与容器方式完全一致。
