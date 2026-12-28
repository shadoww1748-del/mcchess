package io.github.chessmod.network;

import io.github.chessmod.ChessMod;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;
import java.util.UUID;

/**
 * Полное состояние партии для клиента. running, drawOffer, takebackOffer, winner:
 * -1 — нет, 0 — белые, 1 — чёрные. yourSide == 2 — партия с самим собой.
 * Пустой reason — партия идёт. open — клиенту нужно открыть доску.
 */
public record SnapshotPayload(UUID matchId, String table, String whiteName, String blackName,
		String fen, List<String> sanMoves, List<String> legalMoves,
		long whiteMillis, long blackMillis, int running, boolean paused,
		int drawOffer, int takebackOffer, int winner, String reason,
		int yourSide, String lastMove, boolean timed, boolean takebackAllowed, boolean open) implements CustomPacketPayload {

	public static final Type<SnapshotPayload> TYPE = new Type<>(ChessMod.id("snapshot"));
	public static final StreamCodec<FriendlyByteBuf, SnapshotPayload> CODEC =
			CustomPacketPayload.codec(SnapshotPayload::write, SnapshotPayload::read);

	private void write(FriendlyByteBuf buf) {
		buf.writeUUID(matchId);
		buf.writeUtf(table);
		buf.writeUtf(whiteName);
		buf.writeUtf(blackName);
		buf.writeUtf(fen);
		buf.writeCollection(sanMoves, (b, s) -> b.writeUtf(s));
		buf.writeCollection(legalMoves, (b, s) -> b.writeUtf(s));
		buf.writeLong(whiteMillis);
		buf.writeLong(blackMillis);
		buf.writeVarInt(running);
		buf.writeBoolean(paused);
		buf.writeVarInt(drawOffer);
		buf.writeVarInt(takebackOffer);
		buf.writeVarInt(winner);
		buf.writeUtf(reason);
		buf.writeVarInt(yourSide);
		buf.writeUtf(lastMove);
		buf.writeBoolean(timed);
		buf.writeBoolean(takebackAllowed);
		buf.writeBoolean(open);
	}

	private static SnapshotPayload read(FriendlyByteBuf buf) {
		// порядок аргументов совпадает с порядком записи
		return new SnapshotPayload(buf.readUUID(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(),
				buf.readList(b -> b.readUtf()), buf.readList(b -> b.readUtf()),
				buf.readLong(), buf.readLong(), buf.readVarInt(), buf.readBoolean(),
				buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(),
				buf.readVarInt(), buf.readUtf(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
