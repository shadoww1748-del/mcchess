package io.github.chessmod.engine;

/** Стандартная алгебраическая нотация. */
final class San {
	private San() {
	}

	/** move обязан быть легальным в позиции before. */
	static String of(Position before, Move move) {
		Piece piece = before.pieceAt(move.from());
		Position after = before.apply(move);
		StringBuilder san = new StringBuilder();

		if (piece.type() == PieceType.KING && Math.abs(move.to() - move.from()) == 2) {
			san.append(move.to() > move.from() ? "O-O" : "O-O-O");
		} else {
			boolean pawn = piece.type() == PieceType.PAWN;
			boolean capture = before.pieceAt(move.to()) != null
					|| (pawn && Squares.file(move.from()) != Squares.file(move.to()));
			if (pawn) {
				if (capture) san.append(Squares.name(move.from()).charAt(0));
			} else {
				san.append(piece.type().letter()).append(disambiguation(before, move, piece));
			}
			if (capture) san.append('x');
			san.append(Squares.name(move.to()));
			if (move.promotion() != null) san.append('=').append(move.promotion().letter());
		}

		if (after.inCheck()) san.append(after.legalMoves().isEmpty() ? '#' : '+');
		return san.toString();
	}

	/** Уточнение, если на ту же клетку может пойти ещё одна такая же фигура. */
	private static String disambiguation(Position before, Move move, Piece piece) {
		boolean ambiguous = false, sameFile = false, sameRank = false;
		for (Move other : before.legalMoves()) {
			if (other.to() != move.to() || other.from() == move.from()
					|| !piece.equals(before.pieceAt(other.from()))) {
				continue;
			}
			ambiguous = true;
			sameFile |= Squares.file(other.from()) == Squares.file(move.from());
			sameRank |= Squares.rank(other.from()) == Squares.rank(move.from());
		}
		if (!ambiguous) return "";
		String from = Squares.name(move.from());
		if (!sameFile) return from.substring(0, 1);
		if (!sameRank) return from.substring(1);
		return from;
	}
}
