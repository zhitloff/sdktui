param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$MavenArgs
)

$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)

function Test-Java27([string]$Java) {
    if (-not (Test-Path $Java)) { return $false }
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $output = & $Java -version 2>&1 | Out-String
    } finally {
        $ErrorActionPreference = $previous
    }
    return $output -match 'version "27'
}

$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { $null }
if (-not $java -or -not (Test-Java27 $java)) {
    $candidates = @()
    if ($env:JAVA27_HOME) { $candidates += $env:JAVA27_HOME }
    $sdkman = Join-Path $env:USERPROFILE '.sdkman\candidates\java'
    if (Test-Path $sdkman) {
        $candidates += Get-ChildItem $sdkman -Directory -Filter '27*' -ErrorAction SilentlyContinue |
            ForEach-Object { $_.FullName }
    }
    $adoptium = 'C:\Program Files\Eclipse Adoptium'
    if (Test-Path $adoptium) {
        $candidates += Get-ChildItem $adoptium -Directory -Filter 'jdk-27*' -ErrorAction SilentlyContinue |
            ForEach-Object { $_.FullName }
    }
    foreach ($candidate in $candidates) {
        $candidateJava = Join-Path $candidate 'bin\java.exe'
        if (Test-Java27 $candidateJava) {
            $env:JAVA_HOME = $candidate
            $env:Path = "$candidate\bin;$env:Path"
            $java = $candidateJava
            break
        }
    }
}

if (-not $java -or -not (Test-Java27 $java)) {
    throw 'Java 27 is required. Set JAVA_HOME to a JDK 27 installation.'
}

$previousErrorAction = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
try {
    & (Join-Path $PSScriptRoot '..\mvnw.cmd') @MavenArgs
    $code = $LASTEXITCODE
} finally {
    $ErrorActionPreference = $previousErrorAction
}
exit $code
