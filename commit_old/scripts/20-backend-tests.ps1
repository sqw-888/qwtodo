. "$PSScriptRoot/common.ps1"
Load-CampusConfig
Require-Tool 'java'
Require-Tool 'mvn'
Set-CampusBackendEnvironment
Push-Location (Join-Path $CampusRoot '后端')
try {
    & mvn test
    if ($LASTEXITCODE -ne 0) { throw '后端测试未全部通过，请查看测试报告。' }
} finally { Pop-Location }
