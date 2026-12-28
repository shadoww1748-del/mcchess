package io.github.chessmod.network;

import io.github.chessmod.engine.Game;
import io.github.chessmod.engine.GameResult;
import io.github.chessmod.engine.Move;
import io.github.chessmod.engine.Side;
import io.github.chessmod.match.Match;
import io.github.chessmod.match.MatchActions;
import io.github.chessmod.match.MatchManager;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class ChessNetworking {
	private ChessNetworking() {
	}

	public static void register() {
		PayloadTypeRegistry.playS2C().register(SnapshotPayload.TYPE, SnapshotPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ActionPayload.TYPE, ActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ActionPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			Match match = MatchManager.matchOf(player.getUUID());
			// пакет от прошлой партии игнорируется
			if (match == null || !match.id().equals(payload.matchId())) return;
			MatchActions.perform(player, payload.kind(), payload.move(), payload.ply());
		});
	}

	public static void sendSnapshot(ServerPlayer player, Match match, boolean open) {
		if (!ServerPlayNetworking.canSend(player, SnapshotPayload.TYPE)) return;
		long now = MatchManager.now();
		Game game = match.game();
		GameResult result = game.result();
		boolean myTurn = match.solo() || (game.position().sideToMove() == Side.WHITE
				? match.white() : match.black()).id().equals(player.getUUID());
		List<String> legal = match.hints() && myTurn && !match.paused()
				? game.legalMoves().stream().map(Move::toString).toList()
				: List.of();
		ServerPlayNetworking.send(player, new SnapshotPayload(
				match.id(), match.table(), match.white().name(), match.black().name(),
				game.position().toFen(), game.sanMoves(), legal,
				match.remaining(Side.WHITE, now), match.remaining(Side.BLACK, now),
				index(match.runningClock()), match.paused(),
				index(match.drawOffer()), index(match.takebackOffer()),
				result == null ? -1 : index(result.winner()),
				result == null ? "" : result.reason().name(),
				match.solo() ? 2 : match.white().id().equals(player.getUUID()) ? 0 : 1,
				game.moves().isEmpty() ? "" : game.moves().getLast().toString(),
				match.time().timed(), match.takebackAllowed(), open));
	}

	private static int index(Side side) {
		return side == null ? -1 : side.ordinal();
	}
}
