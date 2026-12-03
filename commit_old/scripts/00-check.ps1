. "$PSScriptRoot/common.ps1"
foreach ($tool in @('java', 'mvn', 'mysql', 'node', 'pnpm')) { Require-Tool $tool }
& java -version
& mvn -version
& mysql --version
& node --version
& pnpm --version
foreach ($port in @(1000, 5173, 5174)) {
    $occupied = Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue
    if ($occupied) { Write-Host "注意：端口 $port 已被占用，先确认是否已有本项目服务。" }
}
Write-Host '工具检查完成。请核对Java为17；Node满足管理端engines要求。数据库密码不会在这里显示。'
