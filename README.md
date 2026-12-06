# Mittens — You Are Being Outplayed

Mittens is a psychological-horror mod project for Minecraft Java 1.21.1 on Fabric. A small ginger kitten remembers places you revisit, watches you from a distance, and challenges you to chess. Practice at a craftable table or wait for Mittens to appear during survival play.

The current version is **1.0.0-alpha.1**, built on Java 21 for Minecraft 1.21.1. See [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md) for the completed core and remaining release work.

## Play

- Walk and explore the Overworld in survival. Mittens' first appearance needs several samples of actual movement, an elapsed encounter interval, and safe nearby terrain.
- Right-click Mittens with an empty hand to accept a challenge. Offer raw cod or salmon during separate visits to build trust.
- Craft a Chess Table in a 2×2 square using oak and dark oak planks arranged diagonally. Use the table with an empty hand.
- Click a piece and its highlighted destination. Keyboard play uses arrow keys and Enter or Space. On promotion, choose a piece with the mouse or use Q, R, B, or N.
- The Draw button claims an available draw. Hold Shift while submitting a specific legal move to claim a draw based on the position it would create. Escape closes the board and leaves the match available for reopening while you stay connected.

| Command | Effect |
| --- | --- |
| `/mittens chess start [difficulty]` | Start or resume a standard match. Use 1 through 6 for Pawn, Knight, Bishop, Rook, Queen, or Mittens. The command defaults to Knight. |
| `/mittens chess import <FEN>` | Open a practice position when your current match is finished. |
| `/mittens chess fen` | Print the active or most recent position to chat. |
| `/mittens chess pgn` | Print the active or most recent match as PGN. |
| `/mittens status` | Show personal story state. Requires permission level 2. |
| `/mittens phase set <1–6>` | Set your active story phase for testing. Requires permission level 2. |
| `/mittens spawn` | Stage a temporary kitten near you. Requires permission level 2. |
| `/mittens encounter` | Attempt the next story encounter nearby. Requires permission level 2. |

## Development

Use Java 21 and run `./gradlew build` or `gradlew.bat build`. The remapped JAR is written to `build/libs/mittens-1.0.0-alpha.1.jar`. Install Fabric API alongside it. See [INSTALLATION.md](INSTALLATION.md).

Run `tools/test_chess.sh` to compile and exercise the standalone chess code with just JDK 21, Bash, curl, shasum, and Maven Central access. The regular Gradle build runs the same tests. See [TEST_REPORT.md](TEST_REPORT.md).

Run `python tools/make_assets.py` with Pillow and ffmpeg to regenerate the committed PNG, Ogg Vorbis, recipe, loot, and model resources. The build uses the committed assets.
