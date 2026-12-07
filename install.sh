#!/usr/bin/env bash
# sdktui installer for macOS and Linux.
#
# Usage:
#   curl -fsSL https://github.com/zhitloff/sdktui/releases/latest/download/install.sh | bash
#
# Environment variables:
#   SDKTUI_VERSION        version to install (default: latest release)
#   SDKTUI_PREFIX         install directory (default: ~/.local/share/sdktui)
#   SDKTUI_BIN_DIR        directory for the sdktui launcher (default: ~/.local/bin)
#   SDKTUI_REPO           GitHub repository (default: zhitloff/sdktui)
#   SDKTUI_DOWNLOAD_BASE  base URL with release assets (default: GitHub releases)
#   SDKTUI_DIST           install a local .tar.gz or .zip instead of downloading
#   SDKTUI_SHA256         expected SHA-256 for SDKTUI_DIST

set -euo pipefail

REPO="${SDKTUI_REPO:-zhitloff/sdktui}"
VERSION="${SDKTUI_VERSION:-}"
PREFIX="${SDKTUI_PREFIX:-$HOME/.local/share/sdktui}"
BIN_DIR="${SDKTUI_BIN_DIR:-$HOME/.local/bin}"
LOCAL_DIST="${SDKTUI_DIST:-}"

TMP="$(mktemp -d "${TMPDIR:-/tmp}/sdktui-install.XXXXXX")"
trap 'rm -rf "$TMP"' EXIT HUP INT TERM

log() {
    printf 'sdktui: %s\n' "$*"
}

fail() {
    printf 'sdktui: error: %s\n' "$*" >&2
    exit 1
}

have() {
    command -v "$1" >/dev/null 2>&1
}

try_download() {
    url="$1"
    dest="$2"
    if have curl; then
        curl -fsSL --retry 3 --connect-timeout 15 -o "$dest" "$url"
    elif have wget; then
        wget -q --tries=3 --timeout=15 -O "$dest" "$url"
    else
        return 1
    fi
}

download() {
    try_download "$1" "$2" || fail "failed to download $1"
}

detect_os() {
    case "$(uname -s)" in
        Darwin) printf 'macos' ;;
        Linux) printf 'linux' ;;
        MINGW*|MSYS*|CYGWIN*) printf 'windows' ;;
        *) fail "unsupported operating system: $(uname -s)" ;;
    esac
}

detect_arch() {
    case "$(uname -m)" in
        x86_64|amd64) printf 'x86_64' ;;
        arm64|aarch64) printf 'arm64' ;;
        *) fail "unsupported architecture: $(uname -m)" ;;
    esac
}

latest_tag() {
    if have curl; then
        location="$(curl -fsS -o /dev/null -w '%{redirect_url}' \
            "https://github.com/${REPO}/releases/latest" || true)"
    else
        location="$(wget -qS --max-redirect=0 -O /dev/null \
            "https://github.com/${REPO}/releases/latest" 2>&1 |
            awk 'tolower($1) == "location:" { print $2 }' | tr -d '\r' | head -n 1)"
    fi
    tag="${location##*/}"
    tag="${tag%%\?*}"
    [ -n "$tag" ] || fail "cannot resolve the latest sdktui release for ${REPO}"
    printf '%s' "$tag"
}

verify_sha256() {
    file="$1"
    expected="$2"
    if have sha256sum; then
        actual="$(sha256sum "$file" | awk '{ print $1 }')"
    elif have shasum; then
        actual="$(shasum -a 256 "$file" | awk '{ print $1 }')"
    else
        log "warning: sha256sum/shasum not found; skipping checksum verification"
        return 0
    fi
    if [ "$actual" != "$expected" ]; then
        fail "checksum mismatch for $(basename "$file")"
    fi
}

OS="$(detect_os)"
ARCH="$(detect_arch)"
ARCHIVE="sdktui-${VERSION}-${OS}-${ARCH}.tar.gz"
CHECKSUM="sdktui-${VERSION}-${OS}-${ARCH}.sha256"

if [ -n "$LOCAL_DIST" ]; then
    [ -f "$LOCAL_DIST" ] || fail "distribution not found: $LOCAL_DIST"
    archive="$LOCAL_DIST"
    if [ -n "${SDKTUI_SHA256:-}" ]; then
        verify_sha256 "$archive" "$SDKTUI_SHA256"
    fi
else
    if [ -z "$VERSION" ]; then
        VERSION="$(latest_tag)"
        VERSION="${VERSION#v}"
    else
        VERSION="${VERSION#v}"
    fi
    ARCHIVE="sdktui-${VERSION}-${OS}-${ARCH}.tar.gz"
    CHECKSUM="sdktui-${VERSION}-${OS}-${ARCH}.sha256"
    BASE="${SDKTUI_DOWNLOAD_BASE:-https://github.com/${REPO}/releases/download/v${VERSION}}"
    BASE="${BASE%/}"
    archive="$TMP/$ARCHIVE"
    log "downloading ${ARCHIVE}"
    download "$BASE/$ARCHIVE" "$archive"
    if try_download "$BASE/$CHECKSUM" "$TMP/$CHECKSUM" 2>/dev/null; then
        expected="$(awk -v name="$ARCHIVE" '$2 == name { print $1 }' "$TMP/$CHECKSUM" | head -n 1)"
        if [ -n "$expected" ]; then
            verify_sha256 "$archive" "$expected"
        else
            log "warning: checksum for ${ARCHIVE} is missing; skipping verification"
        fi
    else
        log "warning: checksum file ${CHECKSUM} is missing; skipping verification"
    fi
fi

mkdir -p "$TMP/unpack"
case "$archive" in
    *.tar.gz|*.tgz)
        have tar || fail "tar is required"
        tar -xzf "$archive" -C "$TMP/unpack"
        ;;
    *.zip)
        have unzip || fail "unzip is required"
        unzip -q "$archive" -d "$TMP/unpack"
        ;;
    *)
        fail "unsupported archive format: $archive"
        ;;
esac

ROOT="$(find "$TMP/unpack" -maxdepth 1 -type d -name 'sdktui-*' | head -n 1)"
[ -n "$ROOT" ] || fail "distribution root not found in $archive"

rm -rf "$PREFIX"
mkdir -p "$PREFIX" "$BIN_DIR"
cp -R "$ROOT/." "$PREFIX/"
chmod +x "$PREFIX/bin/sdktui"
ln -sfn "$PREFIX/bin/sdktui" "$BIN_DIR/sdktui"

log "installed $("$BIN_DIR/sdktui" --version)"
log "launcher: $BIN_DIR/sdktui"

case ":$PATH:" in
    *":$BIN_DIR:"*) ;;
    *)
        if [ "$BIN_DIR" = "$HOME/.local/bin" ]; then
            bin_expr='$HOME/.local/bin'
        else
            bin_expr="$BIN_DIR"
        fi

        shell_name="$(basename "${SHELL:-sh}")"
        profile_path=""
        profile_label="~/.profile"
        reload="."
        case "$shell_name" in
            zsh)
                profile_path="$HOME/.zshrc"
                profile_label="~/.zshrc"
                reload="source"
                ;;
            bash)
                if [ "$(uname -s)" = "Darwin" ]; then
                    profile_path="$HOME/.bash_profile"
                    profile_label="~/.bash_profile"
                else
                    profile_path="$HOME/.bashrc"
                    profile_label="~/.bashrc"
                fi
                reload="source"
                ;;
        esac

        if [ "$shell_name" = "fish" ]; then
            log "add $BIN_DIR to PATH permanently, then restart the terminal:"
            log "  fish_add_path $BIN_DIR"
        elif [ -n "$profile_path" ] && [ -f "$profile_path" ] &&
                { grep -qF "$bin_expr" "$profile_path" || grep -qF "$BIN_DIR" "$profile_path"; }; then
            log "$BIN_DIR is already configured in $profile_label"
            log "  restart the terminal or run: $reload $profile_label"
        else
            log "add $BIN_DIR to PATH permanently, then restart the terminal:"
            log "  echo 'export PATH=\"$bin_expr:\$PATH\"' >> $profile_label"
            log "  $reload $profile_label"
        fi
        ;;
esac
