#!/usr/bin/env bash
# Verifies that every LOAD segment in the given shared libraries is aligned
# for 16 KB page-size devices (alignment >= 0x4000).
set -euo pipefail

if [[ $# -lt 1 ]]; then
  echo "usage: $0 <dir-or-so> [more...]" >&2
  exit 2
fi

NDK_ROOT="${ANDROID_NDK_HOME:-${ANDROID_HOME:-}/ndk/28.2.13676358}"
READELF="${READELF:-$NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf}"

if [[ ! -x "$READELF" ]]; then
  echo "llvm-readelf not found: $READELF (set ANDROID_NDK_HOME)" >&2
  exit 2
fi

status=0
found=0
while IFS= read -r -d '' so; do
  found=$((found + 1))
  if "$READELF" -l "$so" | python3 -c '
import sys
aligns = []
for line in sys.stdin:
    parts = line.split()
    if parts and parts[0] == "LOAD":
        aligns.append(int(parts[-1], 16))
raise SystemExit(0 if aligns and all(a >= 0x4000 for a in aligns) else 1)
'; then
    echo "OK   $so"
  else
    echo "FAIL 16KB alignment: $so" >&2
    status=1
  fi
done < <(find "$@" -name '*.so' -print0 2>/dev/null)

if [[ $found -eq 0 ]]; then
  echo "FAIL: no .so files found in: $*" >&2
  exit 1
fi

if [[ $status -eq 0 ]]; then
  echo "All shared libraries are 16KB-aligned."
fi
exit $status
