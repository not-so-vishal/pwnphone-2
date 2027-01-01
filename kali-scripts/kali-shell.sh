#!/bin/bash
# Pwn Phone 2 Interactive Kali Root Shell

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

pwn2_banner "Kali Root Shell"
sh "$SCRIPT_DIR/pwn2-status.sh"
echo
exec /bin/bash -l
