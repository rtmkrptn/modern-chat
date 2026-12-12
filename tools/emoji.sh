#!/bin/sh
# Downloads Twemoji and Unicode's emoji list, then builds the emoji textures and font files
# into src/main/resources. Run once before the first build. Needs curl, tar and JDK 25.
set -e
cd "$(dirname "$0")/.."

TWEMOJI=17.0.3
UNICODE=18.0
work=build/emoji-src
rm -rf "$work"
mkdir -p "$work/twemoji"

curl -fsSL -o "$work/twemoji.tar.gz" "https://github.com/jdecked/twemoji/archive/refs/tags/v$TWEMOJI.tar.gz"
curl -fsSL -o "$work/emoji-test.txt" "https://www.unicode.org/Public/$UNICODE.0/emoji/emoji-test.txt"
tar -xzf "$work/twemoji.tar.gz" -C "$work/twemoji" --strip-components=1

java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
"$java" tools/EmojiPack.java "$work/twemoji/assets/72x72" "$work/emoji-test.txt" src/main/resources
cp "$work/twemoji/LICENSE-GRAPHICS" src/main/resources/assets/modernchat/textures/font/TWEMOJI-LICENSE-CC-BY-4.0.txt
echo "Emoji files are in src/main/resources/assets."
