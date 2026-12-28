package io.github.chessmod.engine;

/** Ход. promotion == null, если это не превращение. Рокировка — ход короля на две клетки. */
public record Move(int from, int to, PieceType promotion) {
	public Move(int from, int to) {
		this(from, to, null);
	}

	/** Формат UCI: e2e4, e7e8q. */
	public static Move parse(String uci) {
		if (uci.length() != 4 && uci.length() != 5) {
			throw new IllegalArgumentException("Bad move: " + uci);
		}
		PieceType promotion = uci.length() == 5
				? Piece.fromFen(uci.charAt(4)).type()
				: null;
		return new Move(Squares.parse(uci.substring(0, 2)), Squares.parse(uci.substring(2, 4)), promotion);
	}

	@Override
	public String toString() {
		return Squares.name(from) + Squares.name(to)
				+ (promotion == null ? "" : String.valueOf(Character.toLowerCase(promotion.letter())));
	}
}
