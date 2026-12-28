package io.github.chessmod.match;

/** baseMillis == 0 — партия без таймера. */
public record TimeControl(long baseMillis, long incrementMillis) {
	public static TimeControl of(int minutes, int incrementSeconds) {
		return new TimeControl(minutes * 60_000L, incrementSeconds * 1000L);
	}

	public boolean timed() {
		return baseMillis > 0;
	}
}
