<#
.SYNOPSIS  BIS Windows 备份：dimp/dexp 逻辑导出 + 配置 + jar。
.DESCRIPTION
  优先使用本机 dexp.exe（DM 安装目录，默认 C:\dmdbms\bin\dexp.exe）；
  没有时提示用达梦客户端或容器方式手工导出。备份目录只允许管理员访问。
.EXAMPLE   .\backup.ps1 -Prefix "D:\BIS" -Out "E:\backup"
#>
param(
  [string]$Prefix = "C:\BIS",
  [string]$Out = "",
  [string]$DexpPath = "C:\dmdbms\bin\dexp.exe"
)
$ErrorActionPreference = "Stop"
$envFile = Join-Path $Prefix "conf\bis.env"
if (-not (Test-Path $envFile)) { throw "缺少配置：$envFile" }
$config = @{}
Get-Content $envFile | Where-Object { $_ -match "^[A-Za-z_]+=" } | ForEach-Object {
  $name, $value = $_ -split "=", 2
  $config[$name.Trim()] = $value.Trim()
}
$stamp = Get-Date -Format "yyyyMMddHHmmss"
$target = if ($Out) { Join-Path $Out "manual-$stamp" } else { Join-Path $Prefix "backup\manual-$stamp" }
New-Item -ItemType Directory -Force -Path $target | Out-Null

Copy-Item $envFile (Join-Path $target "bis.env")
Copy-Item (Join-Path $Prefix "app\bis-server.jar") (Join-Path $target "bis-server.jar")

if (-not (Test-Path $DexpPath)) {
  Write-Warning "未找到 dexp：$DexpPath，数据库未备份；其余文件已备份到 $target"
  exit 1
}
$dump = Join-Path $target "bis-$stamp.dmp"
$log = Join-Path $target "dexp.log"
$userId = "$($config['BIS_MIG_USER'])/$($config['BIS_MIG_PASSWORD'])@$($config['BIS_DB_HOST']):$($config['BIS_DB_PORT'])"
& $DexpPath "USERID=$userId" "SCHEMAS=$($config['BIS_DB_SCHEMA'])" "FILE=$dump" "LOG=$log"
if (-not (Test-Path $dump) -or (Get-Item $dump).Length -eq 0) { throw "导出文件为空：$dump" }

# 收紧权限：只允许管理员与 SYSTEM 访问
$acl = New-Object System.Security.AccessControl.DirectorySecurity
$acl.SetAccessRuleProtection($true, $false)
foreach ($identity in @("Administrators", "SYSTEM")) {
  $rule = New-Object System.Security.AccessControl.FileSystemAccessRule(
    $identity, "FullControl", "ContainerInherit,ObjectInherit", "None", "Allow")
  $acl.AddAccessRule($rule)
}
Set-Acl -Path $target -AclObject $acl
Write-Host "备份完成：$target"
