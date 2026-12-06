package dev.mittens.chess;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.move.Move;
import com.github.bhlangonijr.chesslib.move.MoveList;

import java.util.List;

/** Mutable match owned by the server thread. Searches receive a copy of the position. */
public final class ChessGame {
    public enum Result {
        ACTIVE("*"), PLAYER_WIN("1-0"), MITTENS_WIN("0-1"), DRAW("1/2-1/2");

        private final String pgn;

        Result(String pgn) {
            this.pgn = pgn;
        }
    }

    private final Board board;
    private final MoveList history;
    private final String importedFen;
    private final int firstMoveNumber;
    private final boolean startsWhite;
    private Result result = Result.ACTIVE;
    private String reason = "";

    public ChessGame() {
        this(new Board(), false);
    }

    private ChessGame(Board board, boolean imported) {
        this.board = board;
        this.history = new MoveList(board.getFen());
        this.importedFen = imported ? board.getFen() : "";
        this.firstMoveNumber = board.getMoveCounter();
        this.startsWhite = whiteTurn();
        updateResult();
    }

    public static ChessGame fromFen(String fen) {
        return new ChessGame(FenPosition.parse(fen), true);
    }

    public boolean play(String notation) {
        if (result != Result.ACTIVE || notation == null || notation.length() < 4 || notation.length() > 5) {
            return false;
        }
        for (Move move : board.legalMoves()) {
            if (move.toString().equals(notation)) {
                board.doMove(move);
                history.add(move);
                updateResult();
                return true;
            }
        }
        return false;
    }

    private void updateResult() {
        if (board.isMated()) {
            finish(whiteTurn() ? Result.MITTENS_WIN : Result.PLAYER_WIN, "Checkmate");
        } else if (board.isStaleMate()) {
            finish(Result.DRAW, "Stalemate");
        } else if (DrawMaterial.isDead(board)) {
            finish(Result.DRAW, "Insufficient material");
        } else if (board.getHalfMoveCounter() >= 150) {
            finish(Result.DRAW, "Seventy-five-move rule");
        } else if (board.isRepetition(5)) {
            finish(Result.DRAW, "Fivefold repetition");
        }
    }

    public boolean canClaimDraw() {
        return result == Result.ACTIVE && (board.getHalfMoveCounter() >= 100 || board.isRepetition(3));
    }

    public boolean claimDraw() {
        if (!canClaimDraw()) {
            return false;
        }
        finish(Result.DRAW, "Draw claimed");
        return true;
    }

    public boolean claimDrawAfter(String notation) {
        if (result != Result.ACTIVE || notation == null || notation.length() < 4 || notation.length() > 5) {
            return false;
        }
        for (Move move : board.legalMoves()) {
            if (move.toString().equals(notation)) {
                Board candidate = board.clone();
                candidate.doMove(move);
                if (candidate.isRepetition(3) || candidate.getHalfMoveCounter() >= 100) {
                    finish(Result.DRAW, "Draw claimed");
                    return true;
                }
            }
        }
        return false;
    }

    public void resign() {
        if (result == Result.ACTIVE) {
            finish(Result.MITTENS_WIN, "You resigned");
        }
    }

    private void finish(Result outcome, String description) {
        result = outcome;
        reason = description;
    }

    public boolean whiteTurn() {
        return board.getSideToMove() == Side.WHITE;
    }

    public Result result() {
        return result;
    }

    public String reason() {
        return reason;
    }

    public String fen() {
        return board.getFen();
    }

    public boolean inCheck() {
        return board.isKingAttacked();
    }

    public List<String> legalMoves() {
        return result == Result.ACTIVE ? board.legalMoves().stream().map(Move::toString).toList() : List.of();
    }

    public String lastMove() {
        return history.isEmpty() ? "" : history.getLast().toString();
    }

    public List<String> san() {
        return List.of(history.toSanArray());
    }

    public String pgn() {
        StringBuilder pgn = new StringBuilder("[Event \"Mittens\"]\n[White \"Player\"]\n[Black \"Mittens\"]\n[Result \"")
                .append(result.pgn).append("\"]\n");
        if (!importedFen.isEmpty()) {
            pgn.append("[SetUp \"1\"]\n[FEN \"").append(importedFen).append("\"]\n");
        }
        pgn.append('\n');
        List<String> moves = san();
        for (int ply = 0; ply < moves.size(); ply++) {
            int halfMove = ply + (startsWhite ? 0 : 1);
            if (halfMove % 2 == 0) {
                pgn.append(firstMoveNumber + halfMove / 2).append(". ");
            } else if (ply == 0) {
                pgn.append(firstMoveNumber).append("... ");
            }
            pgn.append(moves.get(ply)).append(' ');
        }
        return pgn.append(result.pgn).toString();
    }

    public Board snapshot() {
        return board.clone();
    }
}
