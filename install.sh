#!/usr/bin/env bash
# Deploy or package Pwn Phone 2 (Termux on-device with su, OR CI/PC zip build)
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
OUT_DIR="$ROOT_DIR/out"
MOD_ID="pwnphone2_raphael"
ZIP_NAME="pwnphone2-magisk-v1.0.0.zip"

package_zip() {
  local stage
  stage="$(mktemp -d)"
  trap 'rm -rf "$stage"' RETURN
  cp -a "$ROOT_DIR/magisk-module/." "$stage/"
  mkdir -p "$stage/kali-scripts/lib"
  cp -f "$ROOT_DIR/kali-scripts/"*.sh "$ROOT_DIR/kali-scripts/"*.py "$stage/kali-scripts/"
  cp -f "$ROOT_DIR/kali-scripts/lib/"* "$stage/kali-scripts/lib/"
  chmod 755 "$stage/kali-scripts/"*.sh "$stage/kali-scripts/"*.py "$stage/kali-scripts/lib/"* \
    "$stage/customize.sh" "$stage/service.sh" "$stage/uninstall.sh" \
    "$stage/system/bin/pwn2"

  mkdir -p "$OUT_DIR"
  if command -v zip >/dev/null 2>&1; then
    (cd "$stage" && zip -qr "$OUT_DIR/$ZIP_NAME" .)
  elif command -v python3 >/dev/null 2>&1; then
    python3 - "$stage" "$OUT_DIR/$ZIP_NAME" <<'PY'
import os, sys, zipfile
src, out = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as zf:
    for root, _, files in os.walk(src):
        for f in files:
            p = os.path.join(root, f)
            zf.write(p, os.path.relpath(p, src))
PY
  else
    echo "[!] Neither zip nor python3 found to build $ZIP_NAME" >&2
    exit 1
  fi
  echo "[+] Built Magisk module: $OUT_DIR/$ZIP_NAME"
}

deploy_local() {
  if ! command -v su >/dev/null 2>&1; then
    echo "[!] su not found. Run with Magisk root or package with: $0 --zip" >&2
    exit 1
  fi
  echo "[+] Deploying Kali scripts locally..."
  su -c "
    CH=/data/local/nhsystem/kali-arm64
    DEST=\$CH/opt/pwnphone2/scripts
    mkdir -p \$DEST/lib \$CH/opt/pwnphone2/captures/wireless \$CH/opt/pwnphone2/captures/handshakes \$CH/opt/pwnphone2/captures/net \$CH/opt/pwnphone2/captures/can
    cp -f '$ROOT_DIR/kali-scripts/'*.sh '$ROOT_DIR/kali-scripts/'*.py \$DEST/
    cp -f '$ROOT_DIR/kali-scripts/lib/'* \$DEST/lib/
    chmod 755 \$DEST/*.sh \$DEST/*.py \$DEST/lib/*
    if command -v magisk >/dev/null 2>&1 && [ -f '$OUT_DIR/$ZIP_NAME' ]; then
      magisk --install-module '$OUT_DIR/$ZIP_NAME'
    fi
  "
  echo "[+] Deployed! Test with: su -c 'pwn2 status'"
}

case "${1:-}" in
  --zip)
    package_zip
    ;;
  --install|"")
    package_zip
    deploy_local
    ;;
  *)
    echo "usage: $0 [--zip|--install]" >&2
    exit 2
    ;;
esac
