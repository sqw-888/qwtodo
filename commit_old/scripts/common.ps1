$ErrorActionPreference = 'Stop'
$CampusRoot = Split-Path $PSScriptRoot -Parent
function Require-Tool([string]$Name) {
    if (-not (Get-Command $Name -ErrorAction SilentlyContinue)) { throw "缺少 $Name，请安装并加入 PATH 后重开终端。" }
}
function Load-CampusConfig {
    $config = Join-Path $CampusRoot '配置/local.ps1'
    if (-not (Test-Path -LiteralPath $config)) { throw '请先复制 配置/local.example.ps1 为 配置/local.ps1 并填写本机数据库配置。' }
    . $config
    if ($CampusDbName -notmatch '^[A-Za-z][A-Za-z0-9_]{0,63}$') { throw '数据库名只能以字母开头，包含字母、数字、下划线。' }
    if ($CampusDbPassword -eq 'CHANGE_ME') { throw '请先填写自己的数据库密码；本地确实为空时可填空字符串。' }
    $script:CampusDbHost = $CampusDbHost
    $script:CampusDbPort = $CampusDbPort
    $script:CampusDbName = $CampusDbName
    $script:CampusDbUser = $CampusDbUser
    $script:CampusDbPassword = $CampusDbPassword
    $script:CampusBackendPort = $CampusBackendPort
}
function Invoke-CampusSql([string]$Sql, [switch]$WithoutDatabase) {
    Require-Tool 'mysql'
    $arguments = @('--host', $CampusDbHost, '--port', "$CampusDbPort", '--user', $CampusDbUser, '--default-character-set=utf8mb4', '--batch', '--skip-column-names')
    if (-not $WithoutDatabase) { $arguments += @('--database', $CampusDbName) }
    $previousPassword = $env:MYSQL_PWD
    $previousEncoding = $OutputEncoding
    try {
        $env:MYSQL_PWD = $CampusDbPassword
        $OutputEncoding = New-Object System.Text.UTF8Encoding $false
        $Sql | & mysql @arguments
        if ($LASTEXITCODE -ne 0) { throw 'MySQL操作失败，请核对服务、账号、密码、端口和数据库权限。' }
    } finally {
        $env:MYSQL_PWD = $previousPassword
        $OutputEncoding = $previousEncoding
    }
}
function Set-CampusBackendEnvironment {
    $env:SPRING_DATASOURCE_URL = "jdbc:mysql://${CampusDbHost}:${CampusDbPort}/${CampusDbName}?useUnicode=true&useSSL=false&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true"
    $env:SPRING_DATASOURCE_USERNAME = $CampusDbUser
    $env:SPRING_DATASOURCE_PASSWORD = $CampusDbPassword
    $env:SERVER_PORT = "$CampusBackendPort"
}
