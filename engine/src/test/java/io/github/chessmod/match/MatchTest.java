package io.github.chessmod.match;

import static io.github.chessmod.match.Match.RECONNECT_MILLIS;
import static org.junit.jupiter.api.Assertions.*;

import io.github.chessmod.engine.GameResult;
import io.github.chessmod.engine.Move;
import io.github.chessmod.engine.Side;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class MatchTest {
	private final PlayerRef white = new PlayerRef(UUID.randomUUID(), "Alice");
	private final PlayerRef black = new PlayerRef(UUID.randomUUID(), "Bob");

	private Match match() {
		return Match.start("t", white, black, TimeControl.of(10, 2), true, true, 0);
	}

	private void move(Match match, PlayerRef player, String uci, long now) {
		assertEquals(Match.Reply.OK, match.move(player.id(), Move.parse(uci), -1, now));
	}

	@Test
	void clockSwitchesAndAddsIncrement() {
		Match match = match();
		move(match, white, "e2e4", 5_000);
		assertEquals(597_000, match.remaining(Side.WHITE, 9_000));
		assertEquals(596_000, match.remaining(Side.BLACK, 9_000));
	}

	@Test
	void rejectsWrongTurnAndStalePacket() {
		Match match = match();
		assertEquals(Match.Reply.NOT_YOUR_TURN, match.move(black.id(), Move.parse("e7e5"), 0, 1));
		assertEquals(Match.Reply.STALE, match.move(white.id(), Move.parse("e2e4"), 3, 1));
		assertEquals(Match.Reply.NOT_PLAYER, match.move(UUID.randomUUID(), Move.parse("e2e4"), 0, 1));
	}

	@Test
	void flagFall() {
		Match match = match();
		assertFalse(match.tick(599_999));
		assertTrue(match.tick(600_000));
		assertEquals(GameResult.Reason.TIMEOUT, match.game().result().reason());
	}

	@Test
	void disconnectPausesThenForfeits() {
		Match match = match();
		match.disconnect(black.id(), 1_000);
		assertEquals(599_000, match.remaining(Side.WHITE, 200_000));
		assertFalse(match.tick(1_000 + RECONNECT_MILLIS - 1));
		assertTrue(match.tick(1_000 + RECONNECT_MILLIS));
		assertEquals(new GameResult(Side.WHITE, GameResult.Reason.ABANDONED), match.game().result());
	}

	@Test
	void returningInTimeResumes() {
		Match match = match();
		match.disconnect(black.id(), 1_000);
		match.reconnect(black.id(), 100_000);
		assertFalse(match.tick(1_000 + RECONNECT_MILLIS));
		assertEquals(Side.WHITE, match.runningClock());
	}

	@Test
	void restartKeepsGameWithoutForfeit() {
		Match match = match();
		move(match, white, "e2e4", 1_000);
		Match restored = Match.restore(match.serialize(4_000));
		assertEquals(match.game().position().toFen(), restored.game().position().toFen());
		assertEquals(597_000, restored.remaining(Side.BLACK, 50_000));
		restored.reconnect(white.id(), 50_000);
		restored.disconnect(white.id(), 60_000);
		assertFalse(restored.tick(60_000 + 2 * RECONNECT_MILLIS));
		restored.reconnect(white.id(), 1_000_000);
		restored.reconnect(black.id(), 1_000_000);
		assertEquals(Side.BLACK, restored.runningClock());
	}

	@Test
	void drawNeedsBothPlayers() {
		Match match = match();
		assertEquals(Match.Reply.OFFERED, match.draw(white.id(), 1));
		assertEquals(Match.Reply.OFFERED, match.draw(white.id(), 2));
		assertEquals(Match.Reply.OK, match.draw(black.id(), 3));
		assertNull(match.game().result().winner());
	}

	@Test
	void takebackAfterReplyRemovesTwoPlies() {
		Match match = match();
		move(match, white, "e2e4", 1);
		move(match, black, "e7e5", 2);
		assertEquals(Match.Reply.OFFERED, match.takeback(white.id(), 3));
		assertEquals(Match.Reply.OK, match.takeback(black.id(), 4));
		assertTrue(match.game().moves().isEmpty());
	}
}
