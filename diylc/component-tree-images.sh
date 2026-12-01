#!/bin/bash
# Renders the component tree into PNG images for the book: one with every category collapsed and
# one per category, split into columns as configured in component-tree-images.json.
#
# Usage: ./component-tree-images.sh [config.json] [output directory]
set -e

cd "$(dirname "$0")"
CONFIG="${1:-component-tree-images.json}"
OUTPUT="$2"

mvn -q -pl diylc-swing -am test-compile dependency:build-classpath \
  -Dmdep.outputFile=target/cp.txt -Dmdep.includeScope=test

java \
  -Dapple.awt.UIElement=true \
  --add-exports java.desktop/com.apple.eawt.event=ALL-UNNAMED \
  --add-exports java.desktop/com.apple.eio=ALL-UNNAMED \
  --add-opens java.base/java.util=ALL-UNNAMED \
  --add-opens java.base/java.lang=ALL-UNNAMED \
  --add-opens java.base/java.text=ALL-UNNAMED \
  --add-opens java.desktop/java.awt=ALL-UNNAMED \
  --add-opens java.desktop/java.awt.font=ALL-UNNAMED \
  --add-opens java.desktop/java.awt.geom=ALL-UNNAMED \
  -cp "diylc-swing/target/test-classes:diylc-swing/target/classes:diylc-core/target/classes:diylc-library/target/classes:$(cat diylc-swing/target/cp.txt):$(cat diylc-core/target/cp.txt):$(cat diylc-library/target/cp.txt)" \
  org.diylc.ComponentTreeImageGenerator "$CONFIG" $OUTPUT
