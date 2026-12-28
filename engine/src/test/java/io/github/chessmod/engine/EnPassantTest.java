package io.github.chessmod.engine;

import static io.github.chessmod.engine.TestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class EnPassantTest {
	@Test
	void capturesThePassingPawn() {
		Game game = game("4k3/3p4/8/4P3/8/8/8/4K3 b - - 0 1");
		play(game, "d7d5", "e5d6");
		assertNull(game.position().pieceAt(Squares.parse("d5")));
		assertEquals("exd6", game.sanMoves().getLast());
	}

	@Test
	void expiresAfterOneMove() {
		Game game = game("4k3/3p4/8/4P3/8/8/8/4K3 b - - 0 1");
		play(game, "d7d5", "e1e2", "e8e7");
		assertFalse(legal(game, "e5d6"));
	}

	@Test
	void forbiddenIfItExposesKing() {
		// после взятия обе пешки уходят с 5-й горизонтали и открывают ладью
		Game game = game("4k3/3p4/8/K3P2r/8/8/8/8 b - - 0 1");
		play(game, "d7d5");
		assertFalse(legal(game, "e5d6"));
	}
}
