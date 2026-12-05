<#
.SYNOPSIS  停止 BIS（非服务方式）
#>
param([string]$Prefix = (Split-Path -Parent $PSScriptRoot))
$ErrorActionPreference = "Stop"
if (-not (Test-Path (Join-Path $Prefix "conf\bis.env"))) { $Prefix = Split-Path -Parent $PSScriptRoot }
$envFile = Join-Path $Prefix "conf\bis.env"
$portLine = Select-String -Path $envFile -Pattern "^BIS_SERVER_PORT=(.+)$"
$port = if ($portLine) { $portLine.Matches[0].Groups[1].Value.Trim() } else { "8080" }
$conn = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
if (-not $conn) { Write-Host "端口 $port 没有监听进程"; exit 0 }
$conn | Select-Object -ExpandProperty OwningProcess -Unique | ForEach-Object {
  Stop-Process -Id $_ -Force
}
Write-Host "已停止"
