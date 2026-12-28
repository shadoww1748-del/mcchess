package io.github.chessmod.engine;

import static io.github.chessmod.engine.TestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PromotionTest {
	private static final String FEN = "1r5k/P7/8/8/8/8/8/4K3 w - - 0 1";

	@Test
	void offersFourPiecesForPushAndCapture() {
		long promotions = game(FEN).legalMoves().stream().filter(m -> m.promotion() != null).count();
		assertEquals(8, promotions);
	}

	@Test
	void requiresChosenPiece() {
		assertFalse(game(FEN).play(Move.parse("a7a8")));
	}

	@Test
	void underpromotionWithCapture() {
		Game game = game(FEN);
		play(game, "a7b8n");
		assertEquals(new Piece(Side.WHITE, PieceType.KNIGHT), game.position().pieceAt(Squares.parse("b8")));
		assertEquals("axb8=N", game.sanMoves().getLast());
	}
}
