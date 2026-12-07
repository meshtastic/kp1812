#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Checks that every Kotlin source starts with config/license-header.txt, any four-digit year standing
# for its $YEAR. ktlint does not check headers. The two generated fixtures are excluded: their header is
# the generator's, and carries the reference pin.
#
#   scripts/license-header.sh            check, and list the files that fail
#   scripts/license-header.sh <file>...  stamp the header onto files that lack one
set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
template=$root/config/license-header.txt
lines=$(wc -l < "$template" | tr -d ' ')

sources() {
  find "$root/kp1812/src" "$root/kp1812/test" -name '*.kt' \
    ! -name ReferenceFixtures.kt ! -name E2EFixtures.kt | sort
}

# The template as a line-anchored regex: $YEAR matches a year, everything else is literal.
pattern=$(sed -e 's/[][\.*^$/]/\\&/g' -e 's/\\\$YEAR/[0-9]\\{4\\}/' "$template")

has_header() {
  [ "$(head -n "$lines" "$1" | sed "$(printf '%s\n' "$pattern" | awk '{ printf "%ds/^%s$//;", NR, $0 }')" | tr -d '\n')" = "" ]
}

if [ $# -gt 0 ]; then
  year=$(date +%Y)
  for f in "$@"; do
    has_header "$f" && continue
    { sed "s/\$YEAR/$year/" "$template"; cat "$f"; } > "$f.tmp" && mv "$f.tmp" "$f"
    echo "stamped $f"
  done
  exit 0
fi

fail=0
count=0
while IFS= read -r f; do
  count=$((count + 1))
  if ! has_header "$f"; then
    echo "::error file=${f#"$root"/}::missing the license header in config/license-header.txt"
    fail=1
  fi
done < <(sources)
[ "$fail" -eq 0 ] || exit 1
echo "ok   $count Kotlin sources carry the license header"
