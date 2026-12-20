#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out="$PWD/app/src/main/assets/vision"
mkdir -p "$out"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cd "$tmp"
archive=$(npm pack --silent --ignore-scripts @mediapipe/tasks-vision@0.10.21)
tar -xzf "$archive"
cp package/vision_bundle.mjs package/wasm/* "$out/"
curl --fail --retry 3 -L https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/1/hand_landmarker.task -o "$out/hand.task"
test "$(wc -c < "$out/hand.task")" -gt 1000000
