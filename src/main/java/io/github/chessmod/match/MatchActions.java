package io.github.chessmod.match;

import io.github.chessmod.engine.Move;
import io.github.chessmod.network.ActionPayload;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Общий вход для действий из пакетов и из команд. */
public final class MatchActions {
	private MatchActions() {
	}

	public static void perform(ServerPlayer player, ActionPayload.Kind kind, String uci, int ply) {
		Match match = MatchManager.matchOf(player.getUUID());
		if (match == null) {
			say(player, "У вас нет активной партии.");
			return;
		}
		Move move = null;
		if (kind == ActionPayload.Kind.MOVE) {
			try {
				move = Move.parse(uci);
			} catch (IllegalArgumentException e) {
				say(player, "Формат хода: e2e4 или e7e8q.");
				return;
			}
		}
		long now = MatchManager.now();
		String name = player.getName().getString();
		Match.Reply reply = switch (kind) {
			case MOVE -> match.move(player.getUUID(), move, ply, now);
			case RESIGN -> match.resign(player.getUUID(), now);
			case DRAW -> match.draw(player.getUUID(), now);
			case TAKEBACK -> match.takeback(player.getUUID(), now);
		};

		// партия могла закончиться по времени во время этого же вызова
		boolean over = match.game().isOver();
		if (reply == Match.Reply.OK || over) {
			MatchManager.changed(player.level().getServer(), match, over ? "Партия окончена." : "");
		} else if (reply == Match.Reply.OFFERED) {
			String offer = kind == ActionPayload.Kind.DRAW
					? " предлагает ничью (/chess draw)."
					: " просит отменить ход (/chess takeback).";
			MatchManager.changed(player.level().getServer(), match, name + offer);
		} else {
			say(player, switch (reply) {
				case NOT_YOUR_TURN -> "Сейчас не ваш ход.";
				case ILLEGAL -> "Такой ход невозможен.";
				case STALE -> "Позиция уже изменилась.";
				case PAUSED -> "Партия на паузе.";
				case NOT_ALLOWED -> "Сейчас это нельзя.";
				default -> "Действие отклонено.";
			});
		}
	}

	private static void say(ServerPlayer player, String text) {
		player.sendSystemMessage(Component.literal(text));
	}
}
