#!/usr/bin/env sh
set -eu

BUILD_DIR="${TMPDIR:-/tmp}/media-job-visibility-classes"
rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR"
javac -d "$BUILD_DIR" $(find src/main/java -name '*.java')
java -cp "$BUILD_DIR" learning.media.MediaDeliveryExample
