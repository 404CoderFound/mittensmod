#!/usr/bin/env bash
# Run chess tests without a resolved Minecraft/Loom toolchain.
set -euo pipefail

cd "$(dirname "$0")/.."
cache="${MITTENS_TEST_CACHE:-${TMPDIR:-/tmp}/mittens-chess-tests}"
mkdir -p "$cache"
scratch="$(mktemp -d)"
trap 'rm -rf "$scratch"' EXIT

fetch() {
    local relative_path="$1" destination="$2" expected="$3"
    if [[ ! -f "$destination" ]]; then
        curl -fsSL "https://repo.maven.apache.org/maven2/$relative_path" -o "$scratch/download.jar"
        printf '%s  %s\n' "$expected" "$scratch/download.jar" | shasum -a 256 -c
        mv "$scratch/download.jar" "$destination"
    fi
    printf '%s  %s\n' "$expected" "$destination" | shasum -a 256 -c
}

fetch org/apache/commons/commons-lang3/3.14.0/commons-lang3-3.14.0.jar "$cache/commons.jar" \
    7b96bf3ee68949abb5bc465559ac270e0551596fa34523fddf890ec418dde13c
fetch org/junit/platform/junit-platform-console-standalone/1.11.4/junit-platform-console-standalone-1.11.4.jar "$cache/junit.jar" \
    b016ef6b1c3454d6d7c2c88ce081dabf289699686af6622d6e4e2e1b54b4a2fc

java_tool="${JAVA_HOME:+$JAVA_HOME/bin/}java"
javac_tool="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
find vendor/chesslib/java src/test/java src/main/java/dev/mittens/chess -name '*.java' ! -name ChessMatches.java -print0 |
    xargs -0 "$javac_tool" --release 21 -cp "$cache/commons.jar:$cache/junit.jar" -d "$scratch/classes"
"$java_tool" -jar "$cache/junit.jar" execute --disable-ansi-colors \
    --class-path "$scratch/classes:$cache/commons.jar" --scan-class-path
