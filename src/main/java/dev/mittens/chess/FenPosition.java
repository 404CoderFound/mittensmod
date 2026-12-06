package dev.mittens.chess;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;

/** Validates the position before handing untrusted notation to the move generator. */
final class FenPosition {
    private FenPosition() {}

    static Board parse(String fen) {
        if (fen == null || fen.length() > 120) {
            throw invalid();
        }
        String[] fields = fen.strip().split("\\s+");
        if (fields.length != 6 || !fields[1].matches("[wb]")
                || !fields[2].matches("-|(?=.+)K?Q?k?q?")
                || !fields[3].matches("-|[a-h][36]")
                || !fields[4].matches("[0-9]{1,6}") || !fields[5].matches("[1-9][0-9]{0,5}")) {
            throw invalid();
        }
        String[] ranks = fields[0].split("/", -1);
        if (ranks.length != 8) {
            throw invalid();
        }
        int white = 0;
        int black = 0;
        int whitePawns = 0;
        int blackPawns = 0;
        int whiteKing = 0;
        int blackKing = 0;
        for (int rank = 0; rank < 8; rank++) {
            int files = 0;
            for (char token : ranks[rank].toCharArray()) {
                if (token >= '1' && token <= '8') {
                    files += token - '0';
                    continue;
                }
                if ("PNBRQKpnbrqk".indexOf(token) < 0 || (rank == 0 || rank == 7) && (token == 'P' || token == 'p')) {
                    throw invalid();
                }
                if (Character.isUpperCase(token)) {
                    white++;
                } else {
                    black++;
                }
                switch (token) {
                    case 'K' -> whiteKing++;
                    case 'k' -> blackKing++;
                    case 'P' -> whitePawns++;
                    case 'p' -> blackPawns++;
                    default -> {}
                }
                files++;
            }
            if (files != 8) {
                throw invalid();
            }
        }
        if (white > 16 || black > 16 || whiteKing != 1 || blackKing != 1 || whitePawns > 8 || blackPawns > 8) {
            throw invalid();
        }

        Board board = new Board();
        board.loadFromFen(String.join(" ", fields));
        Side move = board.getSideToMove();
        if (board.squareAttackedBy(board.getKingSquare(move.flip()), move) != 0
                || !validCastle(board, fields[2]) || !validEnPassant(board, fields[3], move)) {
            throw invalid();
        }
        return board;
    }

    private static boolean validCastle(Board board, String rights) {
        for (char right : rights.toCharArray()) {
            switch (right) {
                case 'K' -> {
                    if (board.getPiece(Square.E1) != Piece.WHITE_KING || board.getPiece(Square.H1) != Piece.WHITE_ROOK) return false;
                }
                case 'Q' -> {
                    if (board.getPiece(Square.E1) != Piece.WHITE_KING || board.getPiece(Square.A1) != Piece.WHITE_ROOK) return false;
                }
                case 'k' -> {
                    if (board.getPiece(Square.E8) != Piece.BLACK_KING || board.getPiece(Square.H8) != Piece.BLACK_ROOK) return false;
                }
                case 'q' -> {
                    if (board.getPiece(Square.E8) != Piece.BLACK_KING || board.getPiece(Square.A8) != Piece.BLACK_ROOK) return false;
                }
                default -> {}
            }
        }
        return true;
    }

    private static boolean validEnPassant(Board board, String field, Side move) {
        if (field.equals("-")) {
            return true;
        }
        boolean white = move == Side.WHITE;
        Square square = board.getEnPassant();
        if (field.charAt(1) != (white ? '6' : '3') || square == Square.NONE || board.getPiece(square) != Piece.NONE) {
            return false;
        }
        return board.getPiece(Square.squareAt(square.ordinal() + (white ? -8 : 8)))
                == (white ? Piece.BLACK_PAWN : Piece.WHITE_PAWN)
                && board.getPiece(Square.squareAt(square.ordinal() + (white ? 8 : -8))) == Piece.NONE
                && board.getHalfMoveCounter() == 0;
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Invalid FEN. Expected a legal chess position with six fields.");
    }
}
