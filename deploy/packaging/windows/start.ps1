<#
.SYNOPSIS  启动 BIS（非服务方式）
#>
param([string]$Prefix = (Split-Path -Parent (Split-Path -Parent $PSScriptRoot)))
$ErrorActionPreference = "Stop"
if (-not (Test-Path (Join-Path $Prefix "app\bis-server.jar"))) {
  $Prefix = Split-Path -Parent $PSScriptRoot
}
$envFile = Join-Path $Prefix "conf\bis.env"
if (-not (Test-Path $envFile)) { throw "缺少配置：$envFile" }
Get-Content $envFile | Where-Object { $_ -match "^[A-Za-z_]+=" } | ForEach-Object {
  $name, $value = $_ -split "=", 2
  [Environment]::SetEnvironmentVariable($name.Trim(), $value.Trim(), "Process")
}
$jar = Join-Path $Prefix "app\bis-server.jar"
$java = Join-Path $Prefix "jdk\bin\java.exe"
if (-not (Test-Path $java)) { $java = "java.exe" }
$log = Join-Path $Prefix "logs\bis.out.log"
Start-Process -FilePath $java -ArgumentList @("-jar", "`"$jar`"") -WorkingDirectory $Prefix `
  -RedirectStandardOutput $log -RedirectStandardError $log -WindowStyle Hidden
$port = if ($env:BIS_SERVER_PORT) { $env:BIS_SERVER_PORT } else { "8080" }
for ($i = 0; $i -lt 90; $i++) {
  try {
    Invoke-WebRequest -Uri "http://127.0.0.1:$port/api/health" -UseBasicParsing -TimeoutSec 2 | Out-Null
    Write-Host "后端就绪：http://127.0.0.1:$port"
    exit 0
  } catch { Start-Sleep -Seconds 1 }
}
throw "90 秒内未就绪，请查看日志：$log"
