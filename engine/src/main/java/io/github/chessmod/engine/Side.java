package io.github.chessmod.engine;

public enum Side {
	WHITE, BLACK;

	public Side opposite() {
		return this == WHITE ? BLACK : WHITE;
	}

	/** Направление движения пешки по горизонталям. */
	int forward() {
		return this == WHITE ? 1 : -1;
	}

	int homeRank() {
		return this == WHITE ? 0 : 7;
	}
}
