#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Sets the version kp1812/module.yaml publishes, for a build that is not the committed placeholder.
#
#   scripts/set-version.sh [<version>]
#
# With no argument the release tag is the version: on an exact vX.Y.Z tag it is X.Y.Z, elsewhere the next
# patch as a -SNAPSHOT, and 0.0.0-SNAPSHOT with no tag. --exclude keeps a v0.3.0-rc1 from reading as a
# release. The committed value stays 0.0.0-SNAPSHOT; do not commit the edit.
set -euo pipefail
command -v yq >/dev/null || { echo "$0 needs mikefarah/yq v4: https://github.com/mikefarah/yq" >&2; exit 1; }

root=$(cd "$(dirname "$0")/.." && pwd)
if [ $# -gt 1 ]; then
  sed -n '4,10p' "$0" | sed 's/^# \{0,1\}//' >&2
  exit 2
fi

if [ $# -eq 1 ]; then
  version=${1#v}
else
  described=$(git -C "$root" describe --tags --match 'v*' --exclude 'v*-*' 2>/dev/null || true)
  described=${described#v}
  case "$described" in
    "") version=0.0.0-SNAPSHOT ;;
    *-*)
      IFS=. read -r major minor patch <<< "${described%%-*}"
      version="$major.$minor.$((patch + 1))-SNAPSHOT"
      ;;
    *) version=$described ;;
  esac
fi

V="$version" yq -i '.settings.publishing.version = strenv(V)' "$root/kp1812/module.yaml"
echo "$version"
