package dev.mittens.chess;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.move.Move;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class ChessGameTest {
    @Test
    void standardOpeningAndPerft() {
        ChessGame game = new ChessGame();
        assertEquals(20, game.legalMoves().size());
        assertEquals(8902, perft(game.snapshot(), 3));
    }

    @Test
    void rejectsIllegalMovesWithoutChangingState() {
        ChessGame game = new ChessGame();
        String start = game.fen();
        for (String invalid : List.of("e2e5", "e7e5", "e2e4q", "hello", "/")) {
            assertFalse(game.play(invalid));
            assertEquals(start, game.fen());
        }
        assertFalse(game.play(null));
        assertTrue(game.play("e2e4"));
        assertFalse(game.whiteTurn());
        assertEquals("e2e4", game.lastMove());
        assertEquals(List.of("e4"), game.san());
    }

    @Test
    void registersCheckmateAndExportsPgn() {
        ChessGame game = new ChessGame();
        play(game, "f2f3", "e7e5", "g2g4", "d8h4");
        assertTrue(game.inCheck());
        assertEquals(ChessGame.Result.MITTENS_WIN, game.result());
        assertEquals("Checkmate", game.reason());
        assertTrue(game.pgn().endsWith("1. f3 e5 2. g4 Qh4# 0-1"));
        assertFalse(game.play("g4g5"));
    }

    @Test
    void threefoldIsClaimableAndFivefoldIsAutomatic() {
        ChessGame first = new ChessGame();
        for (int repeat = 0; repeat < 2; repeat++) {
            play(first, "g1f3", "g8f6", "f3g1", "f6g8");
        }
        assertEquals(ChessGame.Result.ACTIVE, first.result());
        assertTrue(first.canClaimDraw());
        assertTrue(first.claimDraw());
        assertEquals(ChessGame.Result.DRAW, first.result());

        ChessGame second = new ChessGame();
        for (int repeat = 0; repeat < 4; repeat++) {
            play(second, "g1f3", "g8f6", "f3g1", "f6g8");
        }
        assertEquals(ChessGame.Result.DRAW, second.result());
        assertEquals("Fivefold repetition", second.reason());
    }

    @Test
    void castleAndEnPassantUseServerLegalMoves() {
        ChessGame castle = new ChessGame();
        play(castle, "e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6", "e1g1");
        assertEquals("O-O", castle.san().getLast());

        ChessGame passant = new ChessGame();
        play(passant, "e2e4", "a7a6", "e4e5", "d7d5", "e5d6");
        assertTrue(passant.fen().startsWith("rnbqkbnr/1pp1pppp/p2P4/8/"));
        assertEquals("exd6", passant.san().getLast());
    }

    @Test
    void fourPromotionChoicesAndStalematePositions() {
        Board board = new Board();
        board.loadFromFen("4k3/P7/8/8/8/8/8/4K3 w - - 0 1");
        List<String> moves = board.legalMoves().stream().map(Move::toString).toList();
        assertTrue(moves.containsAll(List.of("a7a8q", "a7a8r", "a7a8b", "a7a8n")));
        board.loadFromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1");
        assertTrue(board.isStaleMate());
        board.loadFromFen("7k/8/6K1/8/8/8/8/8 b - - 0 1");
        assertTrue(board.isInsufficientMaterial());
    }

    @Test
    void everyDifficultyReturnsALegalMoveWithoutChangingPosition() throws InterruptedException {
        ChessGame game = new ChessGame();
        play(game, "d2d4");
        List<String> legal = new ArrayList<>(game.legalMoves());
        for (int level = 0; level < ChessOpponent.LEVELS.size(); level++) {
            Board snapshot = game.snapshot();
            String selection = ChessOpponent.choose(snapshot, level, Duration.ofMillis(70));
            assertTrue(legal.contains(selection), selection);
            assertEquals(game.fen(), snapshot.getFen());
        }
    }

    @Test
    void strongestDifficultyFindsMateInOne() throws InterruptedException {
        ChessGame game = new ChessGame();
        play(game, "f2f3", "e7e5", "g2g4");
        assertEquals("d8h4", ChessOpponent.choose(game.snapshot(), 5, Duration.ofMillis(400)));
    }

    @Test
    void importsPositionAndPreservesPgnMoveNumber() {
        var game = ChessGame.fromFen("4k3/8/8/8/8/8/P7/4K3 b - - 0 42");
        assertFalse(game.whiteTurn());
        play(game, "e8d8", "a2a3");
        assertTrue(game.pgn().contains("[SetUp \"1\"]"));
        assertTrue(game.pgn().endsWith("42... Kd8 43. a3 *"));
        assertDoesNotThrow(() -> ChessGame.fromFen("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1"));
    }

    @Test
    void rejectsMalformedAndIllegalPositions() {
        for (String invalid : List.of("garbage", "8/8/8/8/8/8/P7/4K3 b - - 0 42",
                "4k3/8/8/8/8/8/P7/4K3 b K - 0 42", "4k3/8/8/8/8/8/P7/4K3 b - e3 0 42",
                "4k3/4Q3/8/8/8/8/8/4K3 w - - 0 42")) {
            assertThrows(IllegalArgumentException.class, () -> ChessGame.fromFen(invalid), invalid);
        }
    }

    @Test
    void supportsFiftyMoveClaimOnTheBoardAndByNominatingAMove() {
        var game = ChessGame.fromFen("4k3/8/8/8/8/8/P7/4K3 w - - 99 42");
        assertFalse(game.canClaimDraw());
        assertFalse(game.claimDrawAfter("a2a3"));
        assertTrue(game.claimDrawAfter("e1d1"));
        assertEquals(ChessGame.Result.DRAW, game.result());
        assertTrue(game.san().isEmpty());

        var played = ChessGame.fromFen("4k3/8/8/8/8/8/P7/4K3 w - - 99 42");
        play(played, "e1d1");
        assertTrue(played.canClaimDraw());
        assertTrue(played.claimDraw());
    }

    @Test
    void seventyFiveMovesAreAutomaticAndMateTakesPrecedence() {
        var game = ChessGame.fromFen("4k3/8/8/8/8/8/P7/4K3 w - - 149 42");
        play(game, "e1d1");
        assertEquals("Seventy-five-move rule", game.reason());

        var mate = ChessGame.fromFen("7k/8/6K1/5Q2/8/8/8/8 w - - 149 42");
        play(mate, "f5f8");
        assertEquals("Checkmate", mate.reason());
    }

    @Test
    void minorPiecesOnBothSidesCanStillPermitMate() {
        var knights = ChessGame.fromFen("7k/8/6K1/8/8/8/8/nN6 b - - 0 1");
        assertEquals(ChessGame.Result.ACTIVE, knights.result());
        var bishopKnight = ChessGame.fromFen("7k/8/6K1/8/8/8/8/nB6 b - - 0 1");
        assertEquals(ChessGame.Result.ACTIVE, bishopKnight.result());
        var bishops = ChessGame.fromFen("7k/8/6K1/8/8/8/1b6/B7 w - - 0 1");
        assertEquals(ChessGame.Result.DRAW, bishops.result());
    }

    @Test
    void resignationEndsMatch() {
        ChessGame game = new ChessGame();
        game.resign();
        assertEquals(ChessGame.Result.MITTENS_WIN, game.result());
        assertEquals("You resigned", game.reason());
        assertFalse(game.canClaimDraw());
        assertTrue(game.legalMoves().isEmpty());
    }

    private static void play(ChessGame game, String... moves) {
        for (String move : moves) {
            assertTrue(game.play(move), move);
        }
    }

    private static long perft(Board board, int depth) {
        if (depth == 0) {
            return 1;
        }
        long count = 0;
        for (Move move : board.legalMoves()) {
            board.doMove(move);
            count += perft(board, depth - 1);
            board.undoMove();
        }
        return count;
    }
}
