# Development status

**Version:** 1.0.0-alpha.1  
**Target:** Minecraft Java Edition 1.21.1, Fabric Loader 0.16.14, Fabric API 0.116.6+1.21.1, and Java 21

## Completed

- Gradle project and wrapper with separate client and server-side source code.
- Standalone chess rules and six search difficulties, validated on JDK 21. Includes FEN import, FEN and PGN export, promotion, resignation, and automatic and claimable draws.
- Server-owned matches with revision-checked moves, bounded background search, and connection lifecycle cleanup. Responsive chess GUI code with an original blinking portrait, piece art, keyboard controls, promotion, and recent moves.
- Original kitten model, ginger-and-cream texture and blink variant. Entity behaviours cover staring, trailing, and disappearing when ignored. Two original audio cues and Minecraft subtitles.
- Versioned Overworld journal stores per-player trust, repeated visits, encounter history, and endings. Loaded-terrain apparition placement avoids forced chunk loads. Story code covers seven phases, gifts, learned locations, cave sounds, a brief late darkness cue, a final match, and three endings.
- Craftable Chess Table, Wooden Pawn clue, and recipe unlock. Original release artwork and draft release copy.

The remapped alpha JAR builds successfully. All 14 Java chess tests and three Fabric GameTests passed. The GameTests cover entity spawning and attributes, recipe loading, packet round trips, and journal NBT round trips. The graphical Linux client smoke test verified kitten rendering, the chess board, a player move and AI reply, table interaction, entry into the Final Board, and the fish-based Gambit ending.

## Architecture

- The server thread owns active matches and journal entries. Search workers receive isolated chess board snapshots. Search results are applied on the server thread only when the match still belongs to the same player and awaits a move.
- Chesslib 1.3.4 is vendored with its license. The code uses an explicit dead-material rule because chesslib 1.3.4 can prematurely draw certain minor-piece endings.
- Route memory stores up to 24 visited anchors per UUID. Encounter timing, staged kitten entities, and current chess matches are session-local. World NBT retains phase, trust, and the final outcome.
- The original reference image guided the kitten art. The assets were drawn for this project and the supplied reference image is excluded from distribution.

## Build and verification

`./gradlew build runGametest` builds the remapped JAR and runs automated verification. The remapped JAR was inspected for its alpha metadata, client and server entrypoints, original resources, and embedded chess library license.

## Resume here

1. Play the full progression loop in a fresh survival world, especially natural pacing, repeated routes, a final match, and the fish ending with two players.
2. Test the same JAR from a standard Fabric launcher across Windows and macOS and with multiple real clients connected to a dedicated server.
3. Build the generated Final Board, environmental puzzle and survival mechanics, spectral pieces, expanded lore, clocks, and deeper multiplayer tests.
4. Update CurseForge release materials and reverify the final remapped JAR before publication.

## Known issues and open scope

- Full multiplayer playtesting and progression balance remain open.
- The Final Board is a story match at an existing Chess Table or kitten encounter. Dedicated world generation, structures, spectral mobs, and the full ending set remain open.
- No clocks, cross-restart match resumption, or timed tournament play. The game recognizes standard dead-material cases and stalemate. Rare dead positions caused by permanent blockades are outside the current adjudicator.
- Messages only reflect route observations from sampled in-game movement. There is no filesystem, account, or out-of-game observation.
