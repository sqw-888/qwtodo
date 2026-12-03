. "$PSScriptRoot/common.ps1"
Load-CampusConfig
Require-Tool 'java'
Require-Tool 'mvn'
Set-CampusBackendEnvironment
Push-Location (Join-Path $CampusRoot '后端')
try {
    & mvn spring-boot:run
    if ($LASTEXITCODE -ne 0) { throw '后端启动失败，请查看上方日志。' }
} finally { Pop-Location }
