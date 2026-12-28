package io.github.chessmod.client;

import io.github.chessmod.network.SnapshotPayload;

/** Последнее состояние партии от сервера. */
public final class ClientMatchState {
	private static SnapshotPayload snapshot;
	private static long receivedAt;

	private ClientMatchState() {
	}

	public static SnapshotPayload snapshot() {
		return snapshot;
	}

	/** Сколько миллисекунд прошло с получения снимка: для плавного отсчёта часов. */
	public static long age() {
		return (System.nanoTime() - receivedAt) / 1_000_000;
	}

	static void update(SnapshotPayload next) {
		snapshot = next;
		receivedAt = System.nanoTime();
	}

	static void clear() {
		snapshot = null;
	}
}
