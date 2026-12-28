package io.github.chessmod.engine;

import static io.github.chessmod.engine.TestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CastlingTest {
	private static final String OPEN = "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1";

	@Test
	void bothSidesMoveRookAndKing() {
		Game game = game(OPEN);
		play(game, "e1g1", "e8c8");
		assertEquals("2kr3r/8/8/8/8/8/8/R4RK1 w - - 2 2", game.position().toFen());
		assertEquals(java.util.List.of("O-O", "O-O-O"), game.sanMoves());
	}

	@Test
	void forbiddenWhenInCheck() {
		Game game = game("4r1k1/8/8/8/8/8/8/R3K2R w KQ - 0 1");
		assertFalse(legal(game, "e1g1"));
		assertFalse(legal(game, "e1c1"));
	}

	@Test
	void forbiddenThroughAttackedSquare() {
		Game game = game("5rk1/8/8/8/8/8/8/R3K2R w KQ - 0 1");
		assertFalse(legal(game, "e1g1"));
		assertTrue(legal(game, "e1c1"));
	}

	@Test
	void attackedB1DoesNotBlockLongCastle() {
		assertTrue(legal(game("1r4k1/8/8/8/8/8/8/R3K3 w Q - 0 1"), "e1c1"));
	}

	@Test
	void forbiddenThroughPieces() {
		assertFalse(legal(game("4k3/8/8/8/8/8/8/RN2K3 w Q - 0 1"), "e1c1"));
	}

	@Test
	void rightIsLostAfterKingReturns() {
		Game game = game(OPEN);
		play(game, "e1e2", "e8e7", "e2e1", "e7e8");
		assertFalse(legal(game, "e1g1"));
		assertFalse(legal(game, "e1c1"));
	}

	@Test
	void capturingRookRemovesRight() {
		Game game = game(OPEN);
		play(game, "h1h8");
		assertEquals("r3k2R/8/8/8/8/8/8/R3K3 b Qq - 0 1", game.position().toFen());
	}
}
