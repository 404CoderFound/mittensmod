# Test report

## Build

The remapped Fabric mod built successfully with Gradle 8.12.1, Eclipse Temurin JDK 21.0.8, Yarn 1.21.1+build.3, Fabric Loader 0.16.14, and Fabric API 0.116.6+1.21.1. The JAR opens as a valid archive and includes the versioned metadata, client/server entrypoints, kitten and interface art, sounds, table recipe and loot table, and Chesslib license.

## Java tests

**14 passed, 0 failed.** Coverage includes the standard initial 8,902 leaf positions at depth three, illegal move rejection, checkmate, castling, en passant, four promotion choices, stalemate, minor-piece dead material, repetition, move-count draws, resignation, FEN import validation, PGN export, legal moves across six opponent difficulties, and a forced mate in one.

Run `./gradlew test` or `tools/test_chess.sh`.

## Dedicated Fabric GameTests

**3 passed, 0 failed.** The Minecraft 1.21.1 test server verified that the kitten spawns with the intended attributes, the chess table recipe loads, per-player visits and trust survive an NBT round trip, and both chess packet types encode and decode correctly.

Run `./gradlew runGametest`. The report is written to `build/gametest.xml`.

## Graphical client smoke test

Started Minecraft 1.21.1 under Fabric on Linux. Created a local world, rendered the custom kitten, opened the chess screen, played e2–e4, observed Mittens' reply, and verified the resulting FEN. Closed the board, reopened it from a placed Chess Table, and then used the phase test command to open the Final Board. Offered fish across staged kitten encounters and confirmed the Gambit ending at phase 7. The first client run exposed a blur over the board. The rebuilt client rendered the board, portrait, and move history sharply.

## Remaining verification

Perform a complete survival playthrough and multi-client test, check pacing and accessibility at additional GUI scales, and verify installation in Windows and macOS launchers.
