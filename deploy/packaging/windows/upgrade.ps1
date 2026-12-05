<#
.SYNOPSIS  BIS Windows 升级：备份 → 替换 jar → 重启 → 健康检查，失败回滚。
.EXAMPLE   .\upgrade.ps1 -Jar "D:\incoming\bis-server-1.0.1.jar"
#>
param(
  [Parameter(Mandatory = $true)][string]$Jar,
  [string]$Prefix = "C:\BIS",
  [switch]$NoService
)
$ErrorActionPreference = "Stop"
if (-not (Test-Path $Jar)) { throw "找不到新 jar：$Jar" }
$stamp = Get-Date -Format "yyyyMMddHHmmss"
$backup = Join-Path $Prefix "backup\upgrade-$stamp"
New-Item -ItemType Directory -Force -Path $backup | Out-Null
Copy-Item (Join-Path $Prefix "app\bis-server.jar") $backup -Force
if (Test-Path (Join-Path $Prefix "conf\bis.env")) {
  Copy-Item (Join-Path $Prefix "conf\bis.env") $backup -Force
}

function Restart-Bis {
  if ($NoService) {
    & (Join-Path $Prefix "bin\stop.ps1") -Prefix $Prefix
    & (Join-Path $Prefix "bin\start.ps1") -Prefix $Prefix
  } else {
    & (Join-Path $Prefix "bis-service.exe") restart
    Start-Sleep -Seconds 5
    $envFile = Join-Path $Prefix "conf\bis.env"
    $portLine = Select-String -Path $envFile -Pattern "^BIS_SERVER_PORT=(.+)$"
    $port = if ($portLine) { $portLine.Matches[0].Groups[1].Value.Trim() } else { "8080" }
    for ($i = 0; $i -lt 90; $i++) {
      try {
        Invoke-WebRequest -Uri "http://127.0.0.1:$port/api/health" -UseBasicParsing -TimeoutSec 2 | Out-Null
        return $true
      } catch { Start-Sleep -Seconds 1 }
    }
    return $false
  }
}

Write-Host "备份到 $backup"
Copy-Item $Jar (Join-Path $Prefix "app\bis-server.jar") -Force
try {
  Restart-Bis | Out-Null
  Write-Host "升级完成"
} catch {
  Write-Warning "新版本启动失败，回滚"
  Copy-Item (Join-Path $backup "bis-server.jar") (Join-Path $Prefix "app\bis-server.jar") -Force
  Restart-Bis | Out-Null
  throw "已回滚到升级前版本，请检查日志：$Prefix\logs"
}
