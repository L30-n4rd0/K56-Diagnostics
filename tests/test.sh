#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
B=$(realpath "${BUILD_DIR:-.build}")
d=$(mktemp -d)
trap 'rm -rf "$d"' EXIT
java -jar "$B"/ecj*.jar -17 -proc:none -encoding UTF-8 -d "$d" src/Archive.java tests/ArchiveTest.java
java -cp "$d" br.k56.diagnostico.ArchiveTest
