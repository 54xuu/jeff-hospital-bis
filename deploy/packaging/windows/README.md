# BIS Windows 离线安装与运维

适用于 Windows Server 2016 及以上（Win7 客户端只作为浏览器终端，见 README 的浏览器基线）。

## 安装包要求

```
bis/
├── app/bis-server.jar        后端（含内置前端）
├── bin/                      install.ps1 start.ps1 stop.ps1 upgrade.ps1 backup.ps1
├── conf/env.example          环境变量模板
├── third-party/winsw.exe     WinSW（**由用户预先放入**，安装过程不联网）
├── jdk/                      可选，携带 JDK 17
└── README.md
```

WinSW 从公司内网软件库获取后放入 `third-party\winsw.exe`；没有它时用 `install.ps1 -NoService` 以进程方式运行。

## 安装

以管理员身份打开 PowerShell：

```powershell
Expand-Archive bis-1.0.0-windows.zip -DestinationPath C:\temp
cd C:\temp\bis
.\bin\install.ps1 -Prefix "D:\BIS" -Port 8080          # 注册为 Windows 服务 BIS
.\bin\install.ps1 -Prefix "D:\BIS" -NoService          # 不注册服务，进程方式
```

首次执行生成 `D:\BIS\conf\bis.env` 并提示填写口令；口令仍是 `CHANGE_ME` 时不会启动，填好后再次执行即可。

## 日常操作

| 操作 | 服务方式 | 进程方式 |
| --- | --- | --- |
| 启动 | `sc start BIS` 或 `D:\BIS\bis-service.exe start` | `.\bin\start.ps1 -Prefix D:\BIS` |
| 停止 | `sc stop BIS` | `.\bin\stop.ps1 -Prefix D:\BIS` |
| 日志 | `D:\BIS\logs\` | `D:\BIS\logs\bis.out.log` |
| 健康检查 | `Invoke-WebRequest http://127.0.0.1:8080/api/health` | 同左 |

## 升级与备份

```powershell
.\bin\upgrade.ps1 -Jar "D:\incoming\bis-server-1.0.1.jar" -Prefix "D:\BIS"
.\bin\backup.ps1 -Prefix "D:\BIS" -Out "E:\backup"
```

升级脚本先备份当前 jar 与配置，替换后重启并做健康检查，失败自动回滚。
备份使用 `dexp.exe`（默认 `C:\dmdbms\bin\dexp.exe`，可用 `-DexpPath` 指定），备份目录 ACL 只留 Administrators 与 SYSTEM。

## 注意

- 不要用 `CHANGE_ME` 口令启动；脚本会拦截。
- 服务名固定 `BIS`，端口以 `conf\bis.env` 的 `BIS_SERVER_PORT` 为准。
- Win7 客户端用 Chromium 109 内核的浏览器访问；服务端建议 Windows Server 2016+。
- PowerShell 执行策略：如被限制，用 `powershell -ExecutionPolicy Bypass -File .\bin\install.ps1 ...`。
