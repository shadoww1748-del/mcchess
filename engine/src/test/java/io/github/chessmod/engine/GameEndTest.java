package io.github.chessmod.engine;

import static io.github.chessmod.engine.TestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class GameEndTest {
	@Test
	void stalemate() {
		Game game = game("7k/8/5K2/8/8/8/8/6Q1 w - - 0 1");
		play(game, "g1g6");
		assertEquals(new GameResult(null, GameResult.Reason.STALEMATE), game.result());
	}

	@Test
	void checkmateAndPgn() {
		Game game = new Game();
		play(game, "f2f3", "e7e5", "g2g4", "d8h4");
		assertEquals(new GameResult(Side.BLACK, GameResult.Reason.CHECKMATE), game.result());
		assertTrue(game.toPgn(Map.of()).endsWith("1. f3 e5 2. g4 Qh4# 0-1"));
		assertFalse(game.undo(1));
	}

	@Test
	void threefoldRepetition() {
		Game game = new Game();
		play(game, "g1f3", "g8f6", "f3g1", "f6g8", "g1f3", "g8f6", "f3g1");
		assertFalse(game.isOver());
		play(game, "f6g8");
		assertEquals(GameResult.Reason.THREEFOLD_REPETITION, game.result().reason());
	}

	@Test
	void fiftyMoves() {
		Game game = game("4k3/8/8/8/8/8/8/R3K3 w - - 99 80");
		play(game, "a1a2");
		assertEquals(GameResult.Reason.FIFTY_MOVES, game.result().reason());
	}

	@Test
	void insufficientMaterial() {
		assertTrue(game("4k3/8/8/8/8/8/8/4KN2 w - - 0 1").isOver());
		assertTrue(game("2b1k3/8/8/8/8/8/8/4KB2 w - - 0 1").isOver());
		assertFalse(game("4kb2/8/8/8/8/8/8/4KB2 w - - 0 1").isOver());
		assertFalse(game("4k3/8/8/8/8/8/8/3NKN2 w - - 0 1").isOver());
	}

	@Test
	void timeoutAgainstLoneKingIsDraw() {
		Game game = game("4k3/8/8/8/8/8/8/R3K3 w - - 0 1");
		game.timeout(Side.WHITE);
		assertNull(game.result().winner());
	}

	@Test
	void undoRestoresPosition() {
		Game game = new Game();
		play(game, "e2e4", "e7e5");
		assertTrue(game.undo(2));
		assertEquals(Position.START_FEN, game.position().toFen());
		assertTrue(game.sanMoves().isEmpty());
	}

	@Test
	void sanDisambiguation() {
		Game game = game("4k3/8/8/8/8/8/4K3/R6R w - - 0 1");
		play(game, "a1d1");
		assertEquals("Rad1", game.sanMoves().getLast());
	}
}
