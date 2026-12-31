#!/bin/bash
set -eu
cd "$(dirname "$0")"/..
p=app/src/main/java/studio/frame
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
kotlinc "$p"/{Director,GlareWeights,Develop,Woodland,Tracking,TrackWeights,Intelligence,Scout,CropWeights,Quality,QualityWeights}.kt checks/Test.kt checks/Replay.kt -include-runtime -d "$tmp/checks.jar"
java -cp "$tmp/checks.jar" TestKt
java -cp "$tmp/checks.jar" ReplayKt
