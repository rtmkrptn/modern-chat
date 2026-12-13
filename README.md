# Modern Chat

Client-side Fabric mod for Minecraft 26.1, 26.2, 26.3 and 26.4. Adds pictures, GIFs, link previews, emoji, a clipboard history, chat styles and an input bar you arrange yourself. Works on any server.

Download: https://modrinth.com/mod/modernchat

## Requirements

- JDK 25
- curl and tar (for the emoji script)

If your default `java` is not 25, set `JAVA_HOME` to a JDK 25.

## Build

The emoji images are not in the repository. Make them once:

```
tools/emoji.sh
```

It downloads Twemoji 17.0.3 and Unicode's emoji-test.txt 18.0 and writes the textures into `src/main/resources/assets`.

Then build:

```
./gradlew build
```

The jar is in `build/libs`. The default target is 26.3. For another version:

```
./gradlew -Pmc=26.1 build
```

`-Pmc` takes 26.1, 26.2, 26.3 or 26.4. `tools/build-all.sh` builds all four, runs the tests and puts the jars in `release/`.

## Run and test

```
./gradlew runClient
./gradlew runClientGameTest
```

`runClientGameTest` starts a real client, creates a world and checks chat, pictures, emoji and the rest. Add `-Pmc=...` to test another version.

## Versions

`versions/<mc>.properties` holds the Minecraft and Fabric API versions for each jar and the range of game versions it accepts.

The code is written for 26.3. Where the game's API differs, the code is in blocks like this:

```java
//#if MC>=26.4
//$$ newCall();
//#else
oldCall();
//#endif
```

When you build another version, Gradle copies the sources and switches these blocks first (`PreprocessSources` in `build.gradle`). Most of the differences are in `compat/Mc.java`.

## Layout

Code is in `src/main/java/dev/rtmkrptn/modernchat`.

| Package | What it does |
|---|---|
| `ModernChatClient` | Entry point, key bindings, `/modernchat` command |
| `OutgoingMessage` | Turns `:shortcodes:` and `:coords:` into emoji and coordinates before sending |
| `chat` | Chat behaviour: grouping, selection and copy, message lifetime, smooth scroll, anti-spam, server chat formats, emoji and clipboard popups, GIF search |
| `chat/view` | Layout and animation of the messages on screen |
| `design` | The three styles (Modern, Messenger, Classic), their drawing parts and animation curves |
| `design/theme` | Theme files and their defaults |
| `media` | Downloading, decoding and caching pictures and GIFs, link detection |
| `render` | Drawing pictures, GIFs and link preview cards in chat |
| `emoji` | Emoji data, colour emoji rendering, `:code` suggestions |
| `clipboard` | Clipboard history |
| `coords` | Coordinate sharing |
| `config` | Settings file |
| `screen` | Settings and Appearance screens |
| `mixin` | Hooks into the game's chat, chat screen, text box and keyboard |
| `compat` | Differences between game versions |
| `api` | For other mods: show their own media in chat through a link scheme of theirs |

Tests are in `src/gametest`. Translations are in `src/main/resources/assets/modernchat/lang`.

## License

LGPL-3.0-only. See `COPYING.LESSER` and `COPYING`.

Emoji images made by `tools/emoji.sh` come from [Twemoji](https://github.com/jdecked/twemoji) by Twitter, Inc. and other contributors, under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
