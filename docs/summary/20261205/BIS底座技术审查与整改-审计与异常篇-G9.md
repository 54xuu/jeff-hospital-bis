# BIS 底座技术审查与整改 · 审计与异常篇（G9）

- 日期：2026-12-06
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`（G9 见 git log）
- 状态：已完成（G9 审计增强与异常处理）
- 未决事项：
  - 参数校验阶段的失败（`@Valid` 在 Controller 层就被拦下）不产生审计；需要审计这类失败时得在 Controller 上标注，计划未要求
  - 审计按医院过滤留到 G19 审计页改造时一并做

本篇是 [`BIS底座技术审查与整改.md`](BIS底座技术审查与整改.md) 的分篇。

## G9 审计增强与异常处理

### 发现

- 审计只记「谁、做了什么、结果」，没有客户端 IP、终端、账号 ID、耗时与错误类型。出了问题只能看应用日志，而日志会滚动。
- 医院与科室的写操作完全没有审计：改名、停用、删除这类动作在系统里查不到任何痕迹。
- 患者列表每翻一页就写一条 `patient:view` 审计，审计表被浏览行为淹没，真正要追的写操作反而被埋掉。
- 审计切面与事务的顺序不明确：切面包在事务里层时，业务失败回滚了却可能记成功，或反过来。
- 全局异常处理没有 405、缺参与类型不匹配：删除的端点被旧客户端请求时返回 500（带堆栈），参数类型错误时把 Spring 的英文消息（含 Java 类名与原始输入）直接返回给用户。

### 修复

- 新增 `V8__audit_enhance.sql`：`SYS_AUDIT_LOG` 增加 `OPERATOR_ID`、`CLIENT_IP`、`USER_AGENT`、`HOSPITAL_ID`、`ERROR_TYPE`、`DURATION_MS` 与 IP 索引；可重入（列/索引已存在则跳过），达梦原生语法 + `COMMENT ON`。
- `AuditRecord` 增加上述字段；`AuditAspect`：
  - 从请求上下文取客户端 IP（优先 `X-Forwarded-For` 第一段）与 `User-Agent`（截断 255）；
  - 从登录用户取账号 ID 与默认医院（框架不反向依赖系统模块，用反射读取）；
  - 记录耗时；
  - **切面优先级提高到 `HIGHEST_PRECEDENCE + 100`，包在事务外层**：先提交或回滚、再写审计；
  - 失败时 `errorType` 记异常类型，`detail` 只记业务异常的中文提示（SQL、堆栈不进入审计）。
- 医院与科室的 create / update / updateStatus / delete 接入 `@BisAudit`。
- 去掉患者翻页的审计。
- `AuditLogVO` 去掉重复字段（原先把 `detail`、`createTime` 各传了两遍），补 IP、错误类型、耗时等；前端审计页改用 `createTime` 并更新接口类型。
- `GlobalExceptionHandler` 补 405（`HttpRequestMethodNotSupportedException`）、缺参（`MissingServletRequestParameterException`）、类型不匹配（`MethodArgumentTypeMismatchException`）；查询对象上的类型转换失败走 `BindException`，统一把 Spring 的英文消息换成「参数名 类型不正确」。

### 验证

- `cd backend && ./mvnw -q clean package`：225 个单元测试，0 失败（框架 76、系统 88、医院 13、科室 14、患者 20、服务端 14）。
- 前端 `pnpm lint`、`pnpm typecheck`、`pnpm build` 全部 0 error；`pnpm test:e2e` 2 个用例通过。
- `.tmp/verify/g9-audit.sh`（实机，17 项断言全部通过）：
  - 连续 3 次患者翻页后审计表无新增；
  - 新建与修改科室产生 `dept:update` 审计，含 `clientIp=127.0.0.1`、操作者、账号 ID 与耗时；
  - 修改不存在的科室返回 404，审计记录 `FAILURE`、异常类型 `BizException` 与中文原因「科室不存在」；
  - 只读接口发 POST、已删除的重复端点发 PUT 都返回 405 且提示中文；
  - 查询参数与路径参数类型错误都返回 400 且提示中文。
- `.tmp/verify/g4-refactor.sh` 的「重复端点」断言从「不是 200」收紧为 405，并通过；迁移版本断言改为「不低于 7」。

### 给后续任务的注意事项

- **新的写操作要审计就标 `@BisAudit`**，`targetId` 用 SpEL 引用参数（如 `#id`）；查询类方法不要标，否则审计表会被浏览行为淹没。
- 审计 `detail` 只能写业务异常的中文提示或不含敏感信息的说明；SQL、堆栈、口令、患者敏感字段一律不进审计。
- 审计切面必须在事务外层（`HIGHEST_PRECEDENCE + 100`），调整切面顺序时先确认这一点。
- 新增异常分支时优先在 `GlobalExceptionHandler` 里给出专用中文提示，不要落到兜底 500。
