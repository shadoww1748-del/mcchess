package io.github.chessmod.command;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.chessmod.match.Match;
import io.github.chessmod.match.MatchActions;
import io.github.chessmod.match.MatchManager;
import io.github.chessmod.match.TimeControl;
import io.github.chessmod.network.ActionPayload.Kind;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

/** Отладочные команды этапа 2; после появления GUI останутся как запасной способ. */
public final class ChessCommands {
	private ChessCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				literal("chess")
						.then(literal("move").then(argument("move", StringArgumentType.word()).executes(context -> {
							MatchActions.perform(context.getSource().getPlayerOrException(), Kind.MOVE,
									StringArgumentType.getString(context, "move"), -1);
							return 1;
						})))
						.then(action("resign", Kind.RESIGN))
						.then(action("draw", Kind.DRAW))
						.then(action("takeback", Kind.TAKEBACK))
						.then(literal("time").then(argument("minutes", IntegerArgumentType.integer(0, 180))
								.then(argument("increment", IntegerArgumentType.integer(0, 60)).executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									MatchManager.setPreferredTime(player, TimeControl.of(
											IntegerArgumentType.getInteger(context, "minutes"),
											IntegerArgumentType.getInteger(context, "increment")));
									say(player, "Контроль применится, когда вы первым сядете за стол.");
									return 1;
								}))))
						.then(literal("status").executes(context -> {
							withMatch(context.getSource(), (player, match) -> say(player,
									MatchManager.describe(match) + " FEN: " + match.game().position().toFen()));
							return 1;
						}))
						.then(literal("pgn").executes(context -> {
							withMatch(context.getSource(), (player, match) -> say(player, match.game().toPgn(Map.of(
									"White", match.white().name(), "Black", match.black().name()))));
							return 1;
						}))
						.then(literal("abort").executes(context -> {
							ServerPlayer player = context.getSource().getPlayerOrException();
							if (!MatchManager.abort(player)) {
								say(player, "Отменить можно только партию, ждущую соперника после рестарта.");
							}
							return 1;
						}))));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> action(String name, Kind kind) {
		return literal(name).executes(context -> {
			MatchActions.perform(context.getSource().getPlayerOrException(), kind, "", -1);
			return 1;
		});
	}

	private interface MatchConsumer {
		void accept(ServerPlayer player, Match match);
	}

	private static void withMatch(CommandSourceStack source, MatchConsumer consumer) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		Match match = MatchManager.matchOf(player.getUUID());
		if (match == null) say(player, "У вас нет активной партии.");
		else consumer.accept(player, match);
	}

	private static void say(ServerPlayer player, String text) {
		player.sendSystemMessage(Component.literal(text));
	}
}
