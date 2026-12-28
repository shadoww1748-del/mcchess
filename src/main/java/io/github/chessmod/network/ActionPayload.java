package io.github.chessmod.network;

import io.github.chessmod.ChessMod;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

/** Намерение клиента. move — ход в формате UCI для Kind.MOVE, иначе пустая строка. */
public record ActionPayload(UUID matchId, Kind kind, String move, int ply) implements CustomPacketPayload {
	public enum Kind { MOVE, RESIGN, DRAW, TAKEBACK }

	public static final Type<ActionPayload> TYPE = new Type<>(ChessMod.id("action"));
	public static final StreamCodec<FriendlyByteBuf, ActionPayload> CODEC =
			CustomPacketPayload.codec(ActionPayload::write, ActionPayload::read);

	private void write(FriendlyByteBuf buf) {
		buf.writeUUID(matchId);
		buf.writeEnum(kind);
		buf.writeUtf(move, 5);
		buf.writeVarInt(ply);
	}

	private static ActionPayload read(FriendlyByteBuf buf) {
		return new ActionPayload(buf.readUUID(), buf.readEnum(Kind.class), buf.readUtf(5), buf.readVarInt());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
