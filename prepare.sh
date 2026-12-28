#!/bin/bash
set -eu
cd "$(dirname "$0")"
ROOT=$PWD
mkdir -p "${BUILD_DIR:-.build}"
cd "${BUILD_DIR:-.build}"
for f in platform-35_r02.zip build-tools_r35_linux.zip; do
 [ -f "$f" ] || curl -fsSL "https://dl.google.com/android/repository/$f" -o "$f"
done
for i in api provider shared aidl; do
 curl -fsSL "https://repo.maven.apache.org/maven2/dev/rikka/shizuku/$i/13.1.5/$i-13.1.5.aar" -o "$i.aar"
done
curl -fsSL https://dl.google.com/dl/android/maven2/androidx/annotation/annotation/1.3.0/annotation-1.3.0.jar -o annotation.jar
curl -fsSL https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.39.0/ecj-3.39.0.jar -o ecj-3.39.0.jar
sha256sum --check "$ROOT/toolchain.sha256"
for i in api provider shared aidl; do unzip -p "$i.aar" classes.jar >"$i.jar";done
unzip -qo platform-35_r02.zip
unzip -qo build-tools_r35_linux.zip
