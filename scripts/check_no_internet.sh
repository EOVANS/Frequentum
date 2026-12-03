#!/usr/bin/env bash
# Privacy gate: the app must never declare the INTERNET permission.
set -euo pipefail

manifest="${1:-app/src/main/AndroidManifest.xml}"

if grep -q 'android.permission.INTERNET' "$manifest"; then
  echo "FAIL: INTERNET permission declared in $manifest" >&2
  exit 1
fi

echo "OK: no INTERNET permission in $manifest"
