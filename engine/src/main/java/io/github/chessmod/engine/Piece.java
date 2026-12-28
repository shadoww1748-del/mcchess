package io.github.chessmod.engine;

public record Piece(Side side, PieceType type) {
	public char fenChar() {
		return side == Side.WHITE ? type.letter() : Character.toLowerCase(type.letter());
	}

	static Piece fromFen(char c) {
		for (PieceType type : PieceType.values()) {
			if (type.letter() == Character.toUpperCase(c)) {
				return new Piece(Character.isUpperCase(c) ? Side.WHITE : Side.BLACK, type);
			}
		}
		throw new IllegalArgumentException("Unknown piece: " + c);
	}
}
