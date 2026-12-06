param(
    [string]$Dist
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
if (-not $Dist) {
    $Dist = Get-ChildItem (Join-Path $repo 'target') -Filter 'sdktui-*-dist.zip' |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1 |
        ForEach-Object { $_.FullName }
}
if (-not $Dist -or -not (Test-Path $Dist)) {
    throw 'distribution zip not found; run .\scripts\build.ps1 -Pdist verify'
}

$tmp = Join-Path $env:TEMP ("sdktui-install-" + [guid]::NewGuid())
New-Item -ItemType Directory -Path $tmp | Out-Null
try {
    Expand-Archive -LiteralPath $Dist -DestinationPath $tmp
    $root = Get-ChildItem $tmp -Directory -Filter 'sdktui-*' | Select-Object -First 1
    if (-not $root) { throw 'distribution root not found' }

    $prefix = if ($env:SDKTUI_PREFIX) { $env:SDKTUI_PREFIX } else { Join-Path $env:LOCALAPPDATA 'sdktui' }
    if (Test-Path $prefix) { Remove-Item -Recurse -Force $prefix }
    New-Item -ItemType Directory -Path $prefix | Out-Null
    Copy-Item -Path (Join-Path $root.FullName '*') -Destination $prefix -Recurse -Force

    $bin = Join-Path $prefix 'bin'
    Write-Output "installed $(& (Join-Path $bin 'sdktui.bat') --version)"
    Write-Output "launcher: $bin\sdktui.bat"
    Write-Output "add $bin to PATH to run 'sdktui' from any terminal"
} finally {
    Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue
}
