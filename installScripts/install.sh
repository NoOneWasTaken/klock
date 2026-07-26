#!/usr/bin/env bash
#
# klock installer for Linux and macOS.
#
#   curl -fsSL https://raw.githubusercontent.com/NoOneWasTaken/klock/main/installScripts/install.sh | bash
#
# Installs the latest release binary to /usr/local/bin (override with KLOCK_BIN_DIR),
# rolls back to the previous binary if anything fails, and finishes by running
# `klock init` to create ~/.klock.

set -Eeuo pipefail

REPO="NoOneWasTaken/klock"
BIN_DIR="${KLOCK_BIN_DIR:-/usr/local/bin}"
BIN_PATH="$BIN_DIR/klock"

RED=$'\033[31m'; GREEN=$'\033[32m'; CYAN=$'\033[36m'; YELLOW=$'\033[33m'; DIM=$'\033[2m'; RESET=$'\033[0m'

info()  { echo "${CYAN}[klock]${RESET} $1"; }
ok()    { echo "${GREEN}[klock]${RESET} $1"; }
warn()  { echo "${YELLOW}[klock]${RESET} $1"; }
fail()  { echo "${RED}[error]${RESET} $1" >&2; }

WORK_DIR=""
BACKUP_FILE=""
INSTALLED=0

cleanup() {
    [ -n "$WORK_DIR" ] && rm -rf "$WORK_DIR"
}

rollback() {
    fail "Install failed. Rolling back..."
    if [ -n "$BACKUP_FILE" ] && [ -f "$BACKUP_FILE" ]; then
        $SUDO cp -f "$BACKUP_FILE" "$BIN_PATH"
        $SUDO chmod +x "$BIN_PATH"
        warn "Restored the previous version."
    elif [ "$INSTALLED" -eq 1 ]; then
        $SUDO rm -f "$BIN_PATH"
        warn "No previous version to restore. Removed the partial install."
    else
        warn "Nothing was installed. Leaving the system as it was."
    fi
    exit 1
}

trap cleanup EXIT

# ---------------------------------------------------------------- platform

case "$(uname -s)" in
    Darwin) OS="mac" ;;
    Linux)  OS="linux" ;;
    *)      fail "Unsupported operating system: $(uname -s)."
            fail "Build from source instead: https://github.com/$REPO#build-from-source"
            exit 1 ;;
esac

ARCH="$(uname -m)"

# A shell under Rosetta reports x86_64 on Apple Silicon -- that would install the translated
# build onto a machine that has a native one.
if [ "$OS" = "mac" ] && [ "$ARCH" = "x86_64" ] && [ "$(sysctl -n sysctl.proc_translated 2>/dev/null || echo 0)" = "1" ]; then
    ARCH="arm64"
fi

case "$OS:$ARCH" in
    mac:arm64|mac:aarch64) ASSET="klock-macos-arm64" ;;
    mac:x86_64) ASSET="klock-macos-x64" ;;
    linux:x86_64|linux:amd64) ASSET="klock-linux-x64" ;;
    *)
        fail "No prebuilt binary for $OS/$ARCH."
        fail "Releases cover Intel and Apple Silicon macOS plus x86_64 Linux; build from source for anything else:"
        fail "  https://github.com/$REPO#build-from-source"
        exit 1 ;;
esac

# ---------------------------------------------------------------- privileges

SUDO=""
if [ "$(id -u)" -ne 0 ]; then
    if command -v sudo >/dev/null 2>&1; then
        SUDO="sudo"
    elif [ -w "$BIN_DIR" ]; then
        SUDO=""
    else
        fail "$BIN_DIR is not writable and sudo is not available."
        fail "Re-run as root, or set KLOCK_BIN_DIR to a directory you own."
        exit 1
    fi
fi

run_as_user() {
    if [ -n "${SUDO_USER:-}" ] && [ "${SUDO_USER}" != "root" ]; then
        sudo -u "$SUDO_USER" -H "$@"
    else
        "$@"
    fi
}

for tool in curl uname install; do
    command -v "$tool" >/dev/null 2>&1 || { fail "Required command not found: $tool"; exit 1; }
done

# ---------------------------------------------------------------- install

WORK_DIR="$(mktemp -d)"
TMP_FILE="$WORK_DIR/klock"

if [ -f "$BIN_PATH" ]; then
    BACKUP_FILE="$WORK_DIR/klock.bak"
    cp -f "$BIN_PATH" "$BACKUP_FILE"
    info "Backed up the existing install at $BIN_PATH."
fi

trap rollback ERR

info "Downloading the latest release ($ASSET)..."
curl -fL --proto '=https' --tlsv1.2 --retry 3 \
    "https://github.com/$REPO/releases/latest/download/$ASSET" -o "$TMP_FILE"

[ -s "$TMP_FILE" ] || { fail "Downloaded file is empty."; rollback; }

info "Installing to $BIN_PATH..."
$SUDO install -d "$BIN_DIR"
$SUDO install -m 755 "$TMP_FILE" "$BIN_PATH"
INSTALLED=1

info "Verifying..."
if ! VERSION_OUTPUT="$("$BIN_PATH" --version 2>&1)"; then
    fail "The installed binary did not run: $VERSION_OUTPUT"
    rollback
fi

trap - ERR
rm -f "$BACKUP_FILE"

ok "Installed $VERSION_OUTPUT"

# ---------------------------------------------------------------- first-run setup

info "Setting up ~/.klock..."
if run_as_user "$BIN_PATH" init; then
    echo
    ok "Done. Run ${CYAN}klock${RESET} to open your vault."
else
    echo
    warn "klock is installed, but setup did not complete."
    warn "Run ${CYAN}klock doctor${RESET} to see what is missing, then ${CYAN}klock init${RESET} again."
    exit 1
fi

case ":$PATH:" in
    *":$BIN_DIR:"*) ;;
    *) echo "${DIM}Note: $BIN_DIR is not on your PATH -- add it to your shell profile.${RESET}" ;;
esac
