#!/bin/sh
# Builds one jar per supported Minecraft version into release/, running the in-game tests on each.
# Usage: tools/build-all.sh [--no-tests] [version ...]   (default: every file in versions/)
set -e
cd "$(dirname "$0")/.."
tests=runClientGameTest
if [ "$1" = "--no-tests" ]; then tests=; shift; fi
versions="$*"
[ -n "$versions" ] || versions=$(ls versions | sed 's/\.properties$//' | sort -t. -k1,1n -k2,2n)
mkdir -p release
for v in $versions; do
    echo "== Minecraft $v"
    ./gradlew -Pmc="$v" clean build $tests --console=plain </dev/null
    cp "build/libs/modern-chat-$(grep '^mod_version=' gradle.properties | cut -d= -f2)+$v.jar" release/
done
ls -l release
