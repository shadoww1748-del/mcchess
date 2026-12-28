package io.github.chessmod.match;

import io.github.chessmod.engine.Side;

/** Часы на двоих. Время передаётся снаружи, поэтому поведение легко тестировать. */
final class ChessClock {
	private final long[] remaining;
	private Side running;
	private long since;

	ChessClock(long whiteMillis, long blackMillis) {
		remaining = new long[] {whiteMillis, blackMillis};
	}

	long remaining(Side side, long now) {
		long left = remaining[side.ordinal()] - (side == running ? now - since : 0);
		return Math.max(0, left);
	}

	Side running() {
		return running;
	}

	void start(Side side, long now) {
		stop(now);
		running = side;
		since = now;
	}

	void stop(long now) {
		if (running != null) {
			remaining[running.ordinal()] = remaining(running, now);
			running = null;
		}
	}

	void add(Side side, long millis) {
		remaining[side.ordinal()] += millis;
	}
}
