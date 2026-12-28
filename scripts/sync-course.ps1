# 从开发源码刷新课程提交副本，过滤秘密配置、依赖、构建产物与运行日志。
[CmdletBinding()]
param([switch]$RefreshOpenApi)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$dest = Join-Path $root '大作业/03-源码'
function Sync-Source([string]$sourceName, [string]$destName, [string[]]$allow) {
    $source = Join-Path $root $sourceName
    $target = Join-Path $dest $destName
    New-Item -ItemType Directory -Path $target -Force | Out-Null
    $source = (Resolve-Path -LiteralPath $source).Path
    $target = (Resolve-Path -LiteralPath $target).Path
    if (-not $target.StartsWith($dest + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) { throw '提交目录路径不安全' }
    $paths = [Collections.Generic.HashSet[string]]::new([StringComparer]::OrdinalIgnoreCase)
    foreach ($entry in $allow) {
        $item = Get-Item -LiteralPath (Join-Path $source $entry) -Force
        $files = if ($item.PSIsContainer) { Get-ChildItem -LiteralPath $item.FullName -Recurse -File -Force } else { $item }
        foreach ($file in $files) {
            $rel = $file.FullName.Substring($source.Length + 1)
            if ($rel -match '(^|[\\/])(?:\.env(?:\..*)?|application-dev\.yml|application-local\.yml|logs|target|dist|node_modules|\.idea|__pycache__)([\\/]|$)' -or $rel -match '\.(?:log(?:\..*)?|iml|class|pem|key|p12|jks)$') { continue }
            [void]$paths.Add($rel)
            $out = Join-Path $target $rel
            New-Item -ItemType Directory -Path (Split-Path $out -Parent) -Force | Out-Null
            Copy-Item -LiteralPath $file.FullName -Destination $out -Force
        }
    }
    foreach ($file in Get-ChildItem -LiteralPath $target -Recurse -File -Force) {
        $rel = $file.FullName.Substring($target.Length + 1)
        if (-not $paths.Contains($rel)) { Remove-Item -LiteralPath $file.FullName -Force }
    }
    foreach ($dir in Get-ChildItem -LiteralPath $target -Recurse -Directory -Force | Sort-Object FullName -Descending) {
        if (-not (Get-ChildItem -LiteralPath $dir.FullName -Force | Select-Object -First 1)) { Remove-Item -LiteralPath $dir.FullName -Force }
    }
    Write-Host "$destName : $($paths.Count) files"
}
Sync-Source 'backend1/TrainLog' 'backend' @('src','sql','.mvn','pom.xml','mvnw','mvnw.cmd','Dockerfile','.dockerignore','.gitignore','.gitattributes')
Sync-Source 'frontend' 'frontend' @('src','tests','scripts','index.html','package.json','package-lock.json','vite.config.js','Dockerfile','nginx.conf')
Copy-Item -LiteralPath (Join-Path $root '.env.example') -Destination (Join-Path $dest '.env.example') -Force
Copy-Item -LiteralPath (Join-Path $root 'AGENTS.md') -Destination (Join-Path $dest 'AGENTS.md') -Force
Copy-Item -LiteralPath (Join-Path $root '.gitignore') -Destination (Join-Path $dest '.gitignore') -Force
$compose = (Get-Content -LiteralPath (Join-Path $root 'docker-compose.yml') -Raw -Encoding UTF8).Replace('./backend1/TrainLog','./backend')
Set-Content -LiteralPath (Join-Path $dest 'docker-compose.yml') -Value $compose -Encoding utf8
$dockerIgnore = (Get-Content -LiteralPath (Join-Path $root '.dockerignore') -Raw -Encoding UTF8).Replace('backend1','backend')
Set-Content -LiteralPath (Join-Path $dest '.dockerignore') -Value $dockerIgnore -Encoding utf8
# 提交副本可独立作为仓库；将 CI 路径从开发仓库结构转换为独立源码布局。
$ciDir = Join-Path $dest '.github/workflows'
New-Item -ItemType Directory -Path $ciDir -Force | Out-Null
$ci = (Get-Content -LiteralPath (Join-Path $root '.github/workflows/ci.yml') -Raw -Encoding UTF8).Replace('backend1/TrainLog','backend').Replace("python '大作业/02-开发Skill/module-generator/scripts/check-layering.py'",'python docs/check-layering.py backend/src/main/java')
Set-Content -LiteralPath (Join-Path $ciDir 'ci.yml') -Value $ci -Encoding utf8
$docsDir = Join-Path $dest 'docs'
New-Item -ItemType Directory -Path $docsDir -Force | Out-Null
Copy-Item -LiteralPath (Join-Path $root '大作业/02-开发Skill/module-generator/scripts/check-layering.py') -Destination (Join-Path $docsDir 'check-layering.py') -Force
Copy-Item -LiteralPath (Join-Path $root 'scripts/course-read-load.mjs') -Destination (Join-Path $docsDir 'course-read-load.mjs') -Force
if ($RefreshOpenApi) {
    $response = Invoke-WebRequest 'http://localhost:8080/v3/api-docs' -TimeoutSec 10
    $api = $response.Content | ConvertFrom-Json
    if (-not $api.paths.PSObject.Properties.Name.Contains('/api/coach/students')) { throw '运行的后端尚未包含教练接口，拒绝覆盖 API 文档' }
    $apiDir = Join-Path $dest 'docs/api'
    New-Item -ItemType Directory -Path $apiDir -Force | Out-Null
    Set-Content -LiteralPath (Join-Path $apiDir 'openapi.json') -Value ($api | ConvertTo-Json -Depth 100) -Encoding utf8
    # JSON 是合法的 YAML 1.2，保留任务书要求的文件名并避免重复的两份接口协议。
    Move-Item -LiteralPath (Join-Path $apiDir 'openapi.json') -Destination (Join-Path $apiDir 'openapi.yaml') -Force
    Write-Host "OpenAPI: $(@($api.paths.PSObject.Properties).Count) paths"
}
