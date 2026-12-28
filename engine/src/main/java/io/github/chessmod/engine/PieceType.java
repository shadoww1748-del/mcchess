package io.github.chessmod.engine;

public enum PieceType {
	PAWN('P'), KNIGHT('N'), BISHOP('B'), ROOK('R'), QUEEN('Q'), KING('K');

	private final char letter;

	PieceType(char letter) {
		this.letter = letter;
	}

	public char letter() {
		return letter;
	}
}
