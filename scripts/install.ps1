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
if (-not $Dist -or -not (Test-Path -LiteralPath $Dist)) {
    throw 'distribution archive not found; run .\scripts\build.ps1 -Pdist verify'
}

$previous = $env:SDKTUI_DIST
try {
    $env:SDKTUI_DIST = (Resolve-Path -LiteralPath $Dist).Path
    & (Join-Path $repo 'install.ps1')
} finally {
    $env:SDKTUI_DIST = $previous
}
