package dev.mittens.chess;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.PieceType;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.move.Move;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class ChessOpponent {
    public static final List<String> LEVELS = List.of("Pawn", "Knight", "Bishop", "Rook", "Queen", "Mittens");
    private static final int MATE = 30_000;

    private ChessOpponent() {}

    public static String choose(Board board, int difficulty, Duration budget) throws InterruptedException {
        int level = Math.clamp(difficulty, 0, LEVELS.size() - 1);
        long deadline = System.nanoTime() + budget.toNanos();
        List<Move> moves = orderedMoves(board);
        if (moves.isEmpty()) {
            return "";
        }

        Move best = moves.getFirst();
        for (int depth = 1; depth <= level + 1; depth++) {
            try {
                int bestScore = -MATE - 1;
                Move iterationBest = best;
                for (Move move : moves) {
                    checkTime(deadline);
                    board.doMove(move);
                    int score;
                    try {
                        score = -search(board, depth - 1, -MATE, MATE, 1, deadline);
                    } finally {
                        board.undoMove();
                    }
                    if (level < 2 && Math.abs(score) < MATE / 2) {
                        score += ThreadLocalRandom.current().nextInt(level == 0 ? 230 : 70);
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        iterationBest = move;
                    }
                }
                best = iterationBest;
                moves.remove(best);
                moves.addFirst(best);
                if (Math.abs(bestScore) >= MATE - 20) {
                    break;
                }
            } catch (SearchTimeout ignored) {
                break;
            }
        }
        return best.toString();
    }

    private static int search(Board board, int depth, int alpha, int beta, int ply, long deadline)
            throws SearchTimeout, InterruptedException {
        checkTime(deadline);
        List<Move> moves = orderedMoves(board);
        if (moves.isEmpty()) {
            return board.isKingAttacked() ? -MATE + ply : 0;
        }
        if (DrawMaterial.isDead(board) || board.isRepetition(3) || board.getHalfMoveCounter() >= 150) {
            return 0;
        }
        if (depth == 0) {
            return evaluate(board);
        }

        for (Move move : moves) {
            board.doMove(move);
            int score;
            try {
                score = -search(board, depth - 1, -beta, -alpha, ply + 1, deadline);
            } finally {
                board.undoMove();
            }
            alpha = Math.max(alpha, score);
            if (alpha >= beta) {
                break;
            }
        }
        return alpha;
    }

    private static List<Move> orderedMoves(Board board) {
        List<Move> moves = board.legalMoves();
        moves.sort(Comparator.comparingInt((Move move) -> {
            Piece captured = board.getPiece(move.getTo());
            int promotion = move.getPromotion() == Piece.NONE ? 0 : value(move.getPromotion().getPieceType());
            return (captured == Piece.NONE ? 0 : 10 * value(captured.getPieceType())
                    - value(board.getPiece(move.getFrom()).getPieceType())) + promotion;
        }).reversed());
        return moves;
    }

    private static int evaluate(Board board) {
        int score = 0;
        for (int index = 0; index < 64; index++) {
            Piece piece = board.getPiece(Square.squareAt(index));
            if (piece == Piece.NONE) {
                continue;
            }
            PieceType type = piece.getPieceType();
            boolean white = piece.getPieceSide() == Side.WHITE;
            int file = index % 8;
            int rank = index / 8;
            int center = 14 - Math.abs(7 - file * 2) - Math.abs(7 - rank * 2);
            int position = switch (type) {
                case PAWN -> 7 * (white ? rank : 7 - rank) + center;
                case KNIGHT, BISHOP -> center * 4;
                case KING -> -center;
                default -> center;
            };
            score += (white ? 1 : -1) * (value(type) + position);
        }
        return board.getSideToMove() == Side.WHITE ? score : -score;
    }

    private static int value(PieceType type) {
        return switch (type) {
            case PAWN -> 100;
            case KNIGHT -> 320;
            case BISHOP -> 335;
            case ROOK -> 500;
            case QUEEN -> 900;
            case KING -> 20_000;
            default -> 0;
        };
    }

    private static void checkTime(long deadline) throws SearchTimeout, InterruptedException {
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedException();
        }
        if (System.nanoTime() - deadline >= 0) {
            throw new SearchTimeout();
        }
    }

    private static final class SearchTimeout extends Exception {}
}
