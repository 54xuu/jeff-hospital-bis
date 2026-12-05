# BIS 底座技术审查与整改 · Windows 工具链篇（G24）

- 日期：2026-12-06
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐能力.md`（G24 见 git log）
- 状态：**脚本已交付，计划项保持未完成**——按计划需用户在 Windows Server 实测确认后才勾选
- 未决事项：
  - 需要用户在 Windows Server 2016+ 上用真实达梦与 JDK 17 跑一遍安装 → 启动 → 升级 → 备份
  - WinSW 需用户从内网放入 `third-party\winsw.exe`（安装过程不联网，本机无法提供）

本篇是 [`BIS底座技术审查与整改.md`](BIS底座技术审查与整改.md) 的分篇。

## G24 Windows 交付工具链（待用户实测）

### 交付内容

`deploy/packaging/windows/`：

| 文件 | 作用 |
| --- | --- |
| `install.ps1` | 检查 JDK、建目录、复制 jar 与脚本、生成 `conf\bis.env`（CHANGE_ME 时拒绝启动）；`-NoService` 进程方式；有 `third-party\winsw.exe` 时注册 Windows 服务 BIS |
| `start.ps1` / `stop.ps1` | 进程方式启停，启动后轮询 `/api/health` 最多 90 秒 |
| `upgrade.ps1` | 备份当前 jar 与配置 → 替换 → 重启 → 健康检查，失败回滚 |
| `backup.ps1` | `dexp.exe` 导出 + 配置 + jar；备份目录 ACL 只留 Administrators 与 SYSTEM |
| `README.md` | 中文安装与运维说明（含执行策略、WinSW 放置、快捷键对照） |

### 设计取舍

- **不内置也不下载 WinSW**：安装过程要求离线，WinSW 由用户从内网放入 `third-party\`；没有时以进程方式运行（`-NoService`）。
- 服务名固定 `BIS`，端口与数据库配置只认 `conf\bis.env`，不在脚本里写死。
- 备份 ACL 收紧：备份含业务数据，默认只允许管理员与 SYSTEM 读取。

### 验证（本机可做的部分）

- 脚本语法与结构已按 PowerShell 语义编写；本机为 Ubuntu，**无法执行 PowerShell**，因此只做了静态审阅。
- 可复用的逻辑（目录结构、env 文件格式、健康检查、备份文件构成、CHANGE_ME 拦截）与已实测的 Linux 脚本一一对应。

### 需要用户确认的事项

1. 在 Windows Server 上安装 JDK 17 与达梦客户端（或保证能连到达梦服务器）；
2. 准备 `third-party\winsw.exe`；
3. 按 `README.md` 执行 `install.ps1 -Prefix D:\BIS`，确认服务能起来、浏览器能登录；
4. 执行一次 `upgrade.ps1` 与 `backup.ps1`，确认回滚与备份产物可用；
5. 把结果（成功/失败与日志）反馈，我再勾选计划中的 G24。
