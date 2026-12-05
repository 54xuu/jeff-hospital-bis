<#
.SYNOPSIS
  BIS Windows 离线安装脚本（幂等）。

.DESCRIPTION
  把 jar、脚本与配置模板安装到目标目录，可选注册为 Windows 服务（WinSW）。
  目标机需要预装 JDK 17（或包内自带 jdk\ 目录）与达梦客户端网络可达；全程不联网。

.EXAMPLE
  .\install.ps1 -Prefix "D:\BIS" -Port 8080
  .\install.ps1 -Prefix "D:\BIS" -NoService
#>
[CmdletBinding()]
param(
  [string]$Prefix = "C:\BIS",
  [int]$Port = 8080,
  [switch]$NoService,
  [switch]$NoStart
)

$ErrorActionPreference = "Stop"
$Package = Split-Path -Parent $PSScriptRoot
if (-not (Test-Path (Join-Path $Package "app\bis-server.jar"))) {
  throw "安装包不完整：缺少 app\bis-server.jar"
}

function Write-Info($message) { Write-Host "提示：$message" }

Write-Info "检查运行环境"
$java = Join-Path $Package "jdk\bin\java.exe"
if (Test-Path $java) {
  Write-Info "使用包内 JDK：$java"
} else {
  $java = (Get-Command java.exe -ErrorAction SilentlyContinue).Source
  if (-not $java) { throw "未找到 java.exe：请安装 JDK 17，或以 -WithJdk 打包时携带 JDK" }
  $version = (& $java -version 2>&1 | Select-Object -First 1)
  Write-Info "使用系统 JDK：$version"
}

Write-Info "创建目录 $Prefix"
foreach ($dir in @("app", "bin", "conf", "conf\certs", "logs", "backup")) {
  New-Item -ItemType Directory -Force -Path (Join-Path $Prefix $dir) | Out-Null
}

Write-Info "复制程序与脚本"
Copy-Item (Join-Path $Package "app\bis-server.jar") (Join-Path $Prefix "app\bis-server.jar") -Force
Get-ChildItem (Join-Path $Package "bin") -Filter *.ps1 | ForEach-Object {
  Copy-Item $_.FullName (Join-Path $Prefix "bin") -Force
}

$envFile = Join-Path $Prefix "conf\bis.env"
if (-not (Test-Path $envFile)) {
  Copy-Item (Join-Path $Package "conf\env.example") $envFile
  (Get-Content $envFile) -replace "^BIS_SERVER_PORT=.*", "BIS_SERVER_PORT=$Port" | Set-Content $envFile -Encoding UTF8
  Write-Warning "已生成配置模板 $envFile，请填写达梦与管理员口令后重新执行；口令仍是 CHANGE_ME 时不会启动"
  return
}

if (Select-String -Path $envFile -Pattern "CHANGE_ME" -Quiet) {
  Write-Warning "配置里仍有 CHANGE_ME 占位值，先填写后再启动；本次安装结束"
  return
}

if (-not $NoService) {
  $winsw = Join-Path $Package "third-party\winsw.exe"
  if (-not (Test-Path $winsw)) {
    throw "缺少 third-party\winsw.exe：请从内网下载 WinSW 后放入安装包 third-party\ 目录（安装过程不联网）"
  }
  Write-Info "注册 Windows 服务 BIS"
  $serviceExe = Join-Path $Prefix "bis-service.exe"
  Copy-Item $winsw $serviceExe -Force
  $xml = @"
<service>
  <id>BIS</id>
  <name>BIS 医院基础信息系统</name>
  <description>医院基础信息系统后端（含内置前端）</description>
  <executable>$java</executable>
  <arguments>-jar "$Prefix\app\bis-server.jar"</arguments>
  <workingdirectory>$Prefix</workingdirectory>
  <env name="BIS_ENV_FILE" value="$envFile" />
  <logpath>$Prefix\logs</logpath>
  <log mode="roll-by-size"><sizeThreshold>10240</sizeThreshold><keepFiles>8</keepFiles></log>
  <onfailure action="restart" delay="10 sec" />
  <stoptimeout>30 sec</stoptimeout>
</service>
"@
  Set-Content -Path (Join-Path $Prefix "bis-service.xml") -Value $xml -Encoding UTF8
  & $serviceExe install
  if (-not $NoStart) {
    & $serviceExe start
    Write-Info "服务已安装并启动（sc query BIS 查看状态）"
  }
} else {
  Write-Info "未注册服务；手动启动：$Prefix\bin\start.ps1"
  if (-not $NoStart) { & (Join-Path $Prefix "bin\start.ps1") }
}

Write-Info "安装完成。健康检查：http://127.0.0.1:$Port/api/health"
