param(
    [Parameter(Mandatory = $true)]
    [string]$Dist
)

$ErrorActionPreference = 'Stop'
$tmp = Join-Path $env:TEMP ("sdktui-smoke-" + [guid]::NewGuid())
New-Item -ItemType Directory -Path $tmp | Out-Null
try {
    Expand-Archive -LiteralPath $Dist -DestinationPath $tmp
    $root = Get-ChildItem $tmp -Directory -Filter 'sdktui-*' | Select-Object -First 1
    if (-not $root) { throw 'distribution root not found' }

    $savedJavaHome = $env:JAVA_HOME
    $savedPath = $env:Path
    $env:JAVA_HOME = $null
    $env:Path = "$env:SystemRoot\System32"
    try {
        $output = & (Join-Path $root.FullName 'bin\sdktui.bat') --version 2>&1 | Out-String
        Write-Output $output.Trim()
        if ($output -notmatch 'sdktui ' -or $output -notmatch 'Java 27') {
            throw 'smoke test failed: unexpected --version output'
        }
    } finally {
        $env:JAVA_HOME = $savedJavaHome
        $env:Path = $savedPath
    }
} finally {
    Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue
}
