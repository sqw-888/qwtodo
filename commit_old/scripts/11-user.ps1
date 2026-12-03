. "$PSScriptRoot/common.ps1"
Require-Tool 'node'
Require-Tool 'pnpm'
Push-Location (Join-Path $CampusRoot '用户端')
$previousHusky = $env:HUSKY
try {
    $env:HUSKY = '0'
    & pnpm install --frozen-lockfile
    if ($LASTEXITCODE -ne 0) { throw '依赖安装失败；请先解决网络或版本错误，不要删除锁文件绕过。' }
    & pnpm dev:h5
    if ($LASTEXITCODE -ne 0) { throw '开发服务启动失败，请查看上方日志。' }
} finally {
    $env:HUSKY = $previousHusky
    Pop-Location
}
