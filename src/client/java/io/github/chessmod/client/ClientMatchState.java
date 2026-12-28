package io.github.chessmod.client;

import io.github.chessmod.network.SnapshotPayload;

/** Последнее состояние партии от сервера; GUI этапа 3 будет читать отсюда. */
public final class ClientMatchState {
	private static SnapshotPayload snapshot;

	private ClientMatchState() {
	}

	public static SnapshotPayload snapshot() {
		return snapshot;
	}

	static void update(SnapshotPayload next) {
		snapshot = next;
	}

	static void clear() {
		snapshot = null;
	}
}
