package io.github.chessmod.client;

import io.github.chessmod.client.gui.ChessScreen;
import io.github.chessmod.network.SnapshotPayload;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class ChessModClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(SnapshotPayload.TYPE, (payload, context) -> {
			ClientMatchState.update(payload);
			if (context.client().screen instanceof ChessScreen screen) {
				screen.onSnapshot(payload);
			} else if (payload.open()) {
				context.client().setScreen(new ChessScreen(payload));
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientMatchState.clear());
	}
}
