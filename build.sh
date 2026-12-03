#!/bin/sh
# Builds Companions: models, descriptors, sounds and companions.jar.
# Required: Python 3 + numpy, ffmpeg with libvorbis, JDK 17+,
#   GAME_JAR   = a local copy of the game's jar (never redistribute it)
#   LOADER_JAR = EdenModLoader.jar 0.8.0 or newer
# Usage: GAME_JAR=/path/to/AlchemistPG.jar LOADER_JAR=/path/to/EdenModLoader.jar ./build.sh
# Output: pkg/EdenMods/mods/companions/
set -e
cd "$(dirname "$0")"
[ -n "$GAME_JAR" ] && [ -f "$GAME_JAR" ] || { echo "Set GAME_JAR to your local game jar." >&2; exit 1; }
[ -n "$LOADER_JAR" ] && [ -f "$LOADER_JAR" ] || { echo "Set LOADER_JAR to EdenModLoader.jar 0.8.0 or newer." >&2; exit 1; }
MOD=pkg/EdenMods/mods/companions
rm -rf pkg build
mkdir -p "$MOD/sounds" "$MOD/data/models" "$MOD/data/descriptors" build/tools build/game build/classes build/wav
echo "1/5 models and descriptors"
python3 models/gen_models.py "$MOD/data/models"
python3 tools/gen_descriptors.py "$MOD/data/descriptors"
cp data/menu.json "$MOD/data/"
echo "2/5 sounds"
python3 sound/gen_sounds.py build/wav
for f in build/wav/*.wav; do n=$(basename "$f" .wav); ffmpeg -y -loglevel error -i "$f" -c:a libvorbis -q:a 5 "$MOD/sounds/$n.ogg"; done
cp mod.json companions.properties README.md CREDITS-LICENSE.txt "$MOD/"
mkdir -p "$MOD/fonts" && cp fonts/hud.fnt fonts/hud.png fonts/LICENSE-DejaVu.txt "$MOD/fonts/"     # HUD font (tools/gen_font.py)
echo "3/5 compile"
LIB=tools/lib
ASM="$LIB/asm-9.7.1.jar:$LIB/asm-commons-9.7.1.jar:$LIB/asm-tree-9.7.1.jar"
javac --release 17 -encoding UTF-8 -cp "$ASM" -d build/tools tools/Unclash.java
java -cp "build/tools:$ASM" Unclash "$GAME_JAR" build/game/game-unclashed.jar
javac --release 17 -encoding UTF-8 -Xlint:-options -d build/classes -cp "build/game/game-unclashed.jar:$LOADER_JAR" $(find src -name '*.java')
java -cp "build/tools:$ASM" Unclash --back build/classes
echo "4/5 jar"
mkdir -p build/classes/edenmods-font && cp fonts/hud.fnt fonts/hud.png build/classes/edenmods-font/
jar --create --file "$MOD/companions.jar" -C build/classes .
rm -f build/game/game-unclashed.jar
echo "5/5 check against the real game jar"
javac --release 17 -encoding UTF-8 -cp "$ASM" -d build/tools tools/CheckRefs.java
java -cp "build/tools:$ASM" CheckRefs "$MOD/companions.jar" "$GAME_JAR" "$LOADER_JAR" > build/checkrefs.log || { cat build/checkrefs.log; exit 1; }
tail -2 build/checkrefs.log
echo "Built $MOD"
