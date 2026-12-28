package io.github.chessmod.engine;

import static org.junit.jupiter.api.Assertions.assertTrue;

final class TestSupport {
	static Game game(String fen) {
		return new Game(Position.fromFen(fen));
	}

	static void play(Game game, String... moves) {
		for (String move : moves) {
			assertTrue(game.play(Move.parse(move)), () -> "Illegal: " + move);
		}
	}

	static boolean legal(Game game, String move) {
		return game.legalMoves().contains(Move.parse(move));
	}
}
