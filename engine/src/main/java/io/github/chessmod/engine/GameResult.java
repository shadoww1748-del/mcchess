package io.github.chessmod.engine;

/** winner == null означает ничью. */
public record GameResult(Side winner, Reason reason) {
	public enum Reason {
		CHECKMATE, RESIGNATION, TIMEOUT, ABANDONED,
		STALEMATE, AGREEMENT, FIFTY_MOVES, THREEFOLD_REPETITION, INSUFFICIENT_MATERIAL, TIMEOUT_VS_INSUFFICIENT
	}

	public String pgnScore() {
		if (winner == null) return "1/2-1/2";
		return winner == Side.WHITE ? "1-0" : "0-1";
	}
}
