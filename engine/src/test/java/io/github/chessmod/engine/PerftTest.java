package io.github.chessmod.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Число позиций на глубине N сверяется с эталонными значениями для генераторов ходов. */
class PerftTest {
	@ParameterizedTest
	@CsvSource(delimiter = ';', value = {
			"rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1; 4; 197281",
			"r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1; 3; 97862",
			"8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1; 4; 43238",
			"r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1; 3; 9467",
			"rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8; 3; 62379"
	})
	void perft(String fen, int depth, long expected) {
		assertEquals(expected, count(Position.fromFen(fen), depth));
	}

	private static long count(Position position, int depth) {
		if (depth == 0) return 1;
		long total = 0;
		for (Move move : position.legalMoves()) total += count(position.apply(move), depth - 1);
		return total;
	}
}
