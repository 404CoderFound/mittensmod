package dev.mittens.chess;

import com.github.bhlangonijr.chesslib.Bitboard;
import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;

/** Standard dead-material cases, including all bishops confined to one square color. */
final class DrawMaterial {
    private DrawMaterial() {}

    static boolean isDead(Board board) {
        long bishops = board.getBitboard(Piece.WHITE_BISHOP) | board.getBitboard(Piece.BLACK_BISHOP);
        long knights = board.getBitboard(Piece.WHITE_KNIGHT) | board.getBitboard(Piece.BLACK_KNIGHT);
        long kings = board.getBitboard(Piece.WHITE_KING) | board.getBitboard(Piece.BLACK_KING);
        if (board.getBitboard() != (bishops | knights | kings)) {
            return false;
        }
        return Long.bitCount(bishops | knights) <= 1
                || knights == 0 && ((bishops & Bitboard.lightSquares) == 0 || (bishops & Bitboard.darkSquares) == 0);
    }
}
