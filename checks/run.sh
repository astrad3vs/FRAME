#!/bin/bash
set -eu
cd "$(dirname "$0")"/..
p=app/src/main/java/studio/frame
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
kotlinc "$p"/{Director,GlareWeights,Develop,Tracking,Intelligence}.kt checks/Test.kt -include-runtime -d "$tmp/checks.jar"
java -jar "$tmp/checks.jar"
