. "$PSScriptRoot/common.ps1"
Load-CampusConfig
$account = Read-Host '首个本地管理员账号（字母、数字、下划线，3至20位）'
if ($account -notmatch '^[A-Za-z0-9_]{3,20}$') { throw '账号格式不正确。' }
$secret = Read-Host '管理员密码（8至64位，输入隐藏）' -AsSecureString
$password = [System.Net.NetworkCredential]::new('', $secret).Password
if ($password.Length -lt 8 -or $password.Length -gt 64) { throw '密码长度应为8至64位。' }
$exists = @(Invoke-CampusSql "SELECT COUNT(*) FROM admin WHERE username='$account';")
if ([int]$exists[-1] -gt 0) { throw '该管理员账号已经存在，不覆盖其密码。' }
$escapedPassword = $password.Replace("'", "''")
$sql = "SET SESSION sql_mode='NO_BACKSLASH_ESCAPES'; INSERT INTO admin(username,password,nickname,roles,status) VALUES('$account','$escapedPassword','本地开发管理员','管理员','启用');"
Invoke-CampusSql $sql
$password = $null
$escapedPassword = $null
$sql = $null
Write-Host '本地管理员已创建。登录管理端后打开“拼单举报受理”；普通用户仍在用户端自行注册。'
