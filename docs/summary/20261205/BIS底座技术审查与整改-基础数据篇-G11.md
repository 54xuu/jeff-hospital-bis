# BIS 底座技术审查与整改 · 基础数据篇（G11）

- 日期：2026-12-06
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`（G11 见 git log）
- 状态：已完成（G11 数据字典）
- 未决事项：
  - 字典值编码是英文短码（如 `male`、`clinical`），与卫生信息数据元值域代码的对照需在实际对接时确认；本次未逐条套用国标编码
  - 字典缓存是进程内的（10 分钟），多实例部署时各实例的失效互不可见，最迟 10 分钟同步

本篇是 [`BIS底座技术审查与整改.md`](BIS底座技术审查与整改.md) 的分篇。

## G11 数据字典

### 发现

- 性别、科室类型、医院等级/性质这些取值直接写死在前后端代码里（下拉选项、校验正则、列表文案各一份）。改一个取值要同时改后端校验、前端下拉与展示，容易不一致。
- 新增业务模块（员工、检验、工作流）还会继续引入新的枚举，没有统一承载的地方。

### 修复

- `V11__dict.sql`：新增 `SYS_DICT_TYPE`、`SYS_DICT_DATA`（含唯一索引与注释），并写入权限码 `system:dict:list` / `save` / `delete` 与 10 类种子字典：
  性别、证件类型、科室类型、医院等级、医院性质、民族、婚姻状况、职业、血型、审计动作。
- 后端 `SysDictService`：类型与数据的增删改查；`listEnabledData` 供业务下拉使用，结果按类型做 10 分钟进程内缓存，字典变更在事务内直接失效缓存（字典是低频写、高频读）。
- 接口：
  - 管理：`/api/system/dict/type/*`、`/api/system/dict/data/*`（需 `system:dict:*`）；
  - 业务下拉：`GET /api/system/dict/items?typeCode=gender`，任何已登录用户可用，只返回启用项。
- 前端：
  - `api/modules/dict.ts`、`composables/useDict.ts`（页面间共享缓存、`labelOf` 文案转换）；
  - `BisDictSelect`、`BisDictTag` 两个共享组件；
  - 数据字典管理页：左侧类型、右侧数据，支持搜索、启停、增删改；
  - 顺手修了 `BisDataTable` 不透传属性与事件的问题（`highlight-current-row`、`@row-click` 之前无效），改为 `inheritAttrs: false` + `v-bind="$attrs"`。

### 验证

- 后端 `./mvnw -q clean package`：263 个单元测试，0 失败（框架 82、系统 99、医院 13、科室 14、患者 20、服务端 14）。新增 `SysDictServiceImplTest`（7 个）：启用项缓存只查一次库、停用项不出现、增改删后缓存失效、删类型连带删数据、编码与字典值不可修改。
- 实机：种子 10 类字典全部就位；`items?typeCode=gender` 返回「男/女/未知」；新建类型与数据后下拉立即出现，**停用后下拉立即为空**（缓存失效生效）；删除类型后其数据一并消失。
- 前端 `pnpm lint`、`pnpm typecheck`、`pnpm build` 0 error；`pnpm test:e2e` 2 个用例通过（冒烟已覆盖新增的「数据字典」菜单）。

### 给后续任务的注意事项

- **业务取值不要再写死**：下拉用 `BisDictSelect`，列表/详情用 `BisDictTag` 或 `useDict().labelOf()`；新增取值走字典管理页或迁移脚本里的种子。
- 后端校验如果需要「值必须存在于字典」，请查 `listEnabledData` 而不是再写一份枚举；注意缓存 10 分钟的语义。
- 字典种子写在迁移脚本里（幂等、按编码判重），不要放在应用启动逻辑里——升级与测试模式重放都靠迁移。
- 新增字典表以外的全局表时，记得在 `SystemModuleConfig` 的全局表登记里补上（G8 的规则）。
