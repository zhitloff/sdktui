# sdktui installer for Windows.
#
# Usage (PowerShell):
#   irm https://github.com/zhitloff/sdktui/releases/latest/download/install.ps1 | iex
#
# Environment variables:
#   SDKTUI_VERSION        version to install (default: latest release)
#   SDKTUI_PREFIX         install directory (default: %LOCALAPPDATA%\sdktui)
#   SDKTUI_REPO           GitHub repository (default: zhitloff/sdktui)
#   SDKTUI_DOWNLOAD_BASE  base URL with release assets (default: GitHub releases)
#   SDKTUI_DIST           install a local .zip instead of downloading
#   SDKTUI_SHA256         expected SHA-256 for SDKTUI_DIST

$ErrorActionPreference = 'Stop'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

function Write-Sdktui([string]$Message) {
    Write-Host "sdktui: $Message"
}

function Fail([string]$Message) {
    throw "sdktui: $Message"
}

$repo = if ($env:SDKTUI_REPO) { $env:SDKTUI_REPO } else { 'zhitloff/sdktui' }
$version = $env:SDKTUI_VERSION
$localDist = $env:SDKTUI_DIST
$prefix = if ($env:SDKTUI_PREFIX) {
    $env:SDKTUI_PREFIX
} else {
    Join-Path $env:LOCALAPPDATA 'sdktui'
}

$arch = switch ($env:PROCESSOR_ARCHITECTURE.ToUpperInvariant()) {
    'AMD64' { 'x86_64' }
    'ARM64' { 'arm64' }
    default { Fail "unsupported architecture: $env:PROCESSOR_ARCHITECTURE" }
}

$tmp = Join-Path ([IO.Path]::GetTempPath()) ("sdktui-install-" + [guid]::NewGuid())
New-Item -ItemType Directory -Path $tmp | Out-Null
try {
    if ($localDist) {
        if (-not (Test-Path -LiteralPath $localDist)) {
            Fail "distribution not found: $localDist"
        }
        $archive = $localDist
        if ($env:SDKTUI_SHA256) {
            $actual = (Get-FileHash -Algorithm SHA256 -LiteralPath $archive).Hash
            if ($actual -ne $env:SDKTUI_SHA256.ToUpperInvariant()) {
                Fail 'checksum mismatch'
            }
        }
    } else {
        if (-not $version) {
            $release = Invoke-RestMethod `
                -Uri "https://api.github.com/repos/$repo/releases/latest" `
                -Headers @{ 'User-Agent' = 'sdktui-installer' }
            $version = $release.tag_name
        }
        if (-not $version) {
            Fail "cannot resolve the latest sdktui release for $repo"
        }
        $version = $version.TrimStart('v')
        $asset = "sdktui-$version-windows-$arch.zip"
        $checksumAsset = "sdktui-$version-windows-$arch.sha256"
        $base = if ($env:SDKTUI_DOWNLOAD_BASE) {
            $env:SDKTUI_DOWNLOAD_BASE.TrimEnd('/')
        } else {
            "https://github.com/$repo/releases/download/v$version"
        }

        $archive = Join-Path $tmp $asset
        Write-Sdktui "downloading $asset"
        Invoke-WebRequest -Uri "$base/$asset" -OutFile $archive -UseBasicParsing

        $sums = $null
        try {
            $sums = Invoke-WebRequest -Uri "$base/$checksumAsset" -UseBasicParsing
        } catch {
            Write-Sdktui "warning: checksum file $checksumAsset is missing; skipping verification"
        }
        if ($sums) {
            $line = ($sums.Content -split "`n") |
                Where-Object { $_ -match [regex]::Escape($asset) } |
                Select-Object -First 1
            if ($line) {
                $expected = ($line -split '\s+')[0].ToUpperInvariant()
                $actual = (Get-FileHash -Algorithm SHA256 -LiteralPath $archive).Hash
                if ($actual -ne $expected) {
                    Fail "checksum mismatch for $asset"
                }
            } else {
                Write-Sdktui "warning: checksum for $asset is missing; skipping verification"
            }
        }
    }

    $unpack = Join-Path $tmp 'unpack'
    Expand-Archive -LiteralPath $archive -DestinationPath $unpack -Force
    $root = Get-ChildItem -LiteralPath $unpack -Directory -Filter 'sdktui-*' |
        Select-Object -First 1
    if (-not $root) {
        Fail "distribution root not found in $archive"
    }

    if (Test-Path -LiteralPath $prefix) {
        Remove-Item -LiteralPath $prefix -Recurse -Force
    }
    New-Item -ItemType Directory -Path $prefix | Out-Null
    Copy-Item -Path (Join-Path $root.FullName '*') -Destination $prefix -Recurse -Force

    $launcher = Join-Path $prefix 'bin\sdktui.bat'
    Write-Sdktui "installed $(& $launcher --version)"
    Write-Sdktui "launcher: $launcher"
    Write-Sdktui "add $(Join-Path $prefix 'bin') to PATH to run 'sdktui' from any terminal"
} finally {
    Remove-Item -LiteralPath $tmp -Recurse -Force -ErrorAction SilentlyContinue
}
