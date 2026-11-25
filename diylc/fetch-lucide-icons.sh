#!/bin/bash
# Downloads the Lucide icons that IconLoader uses into diylc-swing-icons, together with Lucide's
# licence, and removes icons that IconLoader no longer uses. The SVGs are committed, so this only
# needs running after adding an icon to IconLoader or when deliberately moving to another Lucide
# release, which may rename or drop icons.
#
# Usage: ./fetch-lucide-icons.sh
set -e

cd "$(dirname "$0")"
VERSION=1.80.0
LOADER=diylc-swing/src/main/java/org/diylc/utils/IconLoader.java
TARGET=diylc-swing/src/main/resources/diylc-swing-icons
BASE_URL="https://unpkg.com/lucide-static@$VERSION"

mkdir -p "$TARGET"
NAMES=$(grep -oE '^  [A-Z][A-Za-z0-9]*\("[a-z0-9-]+"\)' "$LOADER" | sed -E 's/.*\("(.*)"\)/\1/' | sort -u)

for name in $NAMES; do
  curl -sfL "$BASE_URL/icons/$name.svg" -o "$TARGET/$name.svg" \
    || { echo "Lucide $VERSION has no icon '$name'" >&2; exit 1; }
done
curl -sfL "$BASE_URL/LICENSE" -o "$TARGET/LICENSE"

for file in "$TARGET"/*.svg; do
  name=$(basename "$file" .svg)
  echo "$NAMES" | grep -qx "$name" || rm "$file"
done

echo "$(echo "$NAMES" | wc -l | tr -d ' ') icons from Lucide $VERSION in $TARGET"
