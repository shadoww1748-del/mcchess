package io.github.chessmod.match;

import io.github.chessmod.ChessMod;
import io.github.chessmod.engine.Side;
import io.github.chessmod.network.ChessNetworking;
import io.github.chessmod.registry.ModBlocks;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Все партии сервера. Используется только из серверного потока. */
public final class MatchManager {
	private record Seat(PlayerRef player, TimeControl time) {
	}

	private static final TimeControl DEFAULT_TIME = TimeControl.of(10, 0);

	private static final Map<String, Match> MATCHES = new HashMap<>();
	private static final Map<String, Seat> WAITING = new HashMap<>();
	private static final Map<UUID, TimeControl> PREFERRED_TIME = new HashMap<>();
	private static ChessSavedData data;
	private static int ticks;

	private MatchManager() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(MatchManager::load);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			MATCHES.clear();
			WAITING.clear();
			PREFERRED_TIME.clear();
			data = null;
		});
		ServerTickEvents.END_SERVER_TICK.register(MatchManager::tick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> onJoin(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> onLeave(server, handler.player));
		// стол с идущей партией сломать нельзя
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			if (level.isClientSide() || !state.is(ModBlocks.CHESS_TABLE)) return true;
			String table = tableKey(level, pos);
			if (MATCHES.containsKey(table)) return false;
			WAITING.remove(table);
			return true;
		});
	}

	public static long now() {
		return System.nanoTime() / 1_000_000;
	}

	public static String tableKey(Level level, BlockPos pos) {
		return level.dimension().identifier() + ";" + pos.getX() + ";" + pos.getY() + ";" + pos.getZ();
	}

	public static Match matchOf(UUID player) {
		for (Match match : MATCHES.values()) {
			if (match.isPlayer(player)) return match;
		}
		return null;
	}

	public static void setPreferredTime(ServerPlayer player, TimeControl time) {
		PREFERRED_TIME.put(player.getUUID(), time);
	}

	/** Первый клик занимает место, клик второго игрока начинает партию. */
	public static void useTable(ServerPlayer player, String table) {
		Match existing = MATCHES.get(table);
		if (existing != null) {
			if (existing.isPlayer(player.getUUID())) {
				ChessNetworking.sendSnapshot(player, existing, true);
				say(player, describe(existing));
			} else {
				say(player, "За этим столом уже идёт партия.");
			}
			return;
		}
		if (matchOf(player.getUUID()) != null) {
			say(player, "Сначала закончите свою партию.");
			return;
		}

		PlayerRef ref = new PlayerRef(player.getUUID(), player.getName().getString());
		Seat seat = WAITING.get(table);
		if (seat == null) {
			WAITING.values().removeIf(other -> other.player().id().equals(ref.id()));
			WAITING.put(table, new Seat(ref, PREFERRED_TIME.getOrDefault(ref.id(), DEFAULT_TIME)));
			say(player, "Вы заняли место за белых. Ждём соперника (повторный клик отменит, Shift+клик — партия с собой).");
			return;
		}
		if (seat.player().id().equals(ref.id()) && !player.isShiftKeyDown()) {
			WAITING.remove(table);
			say(player, "Вы встали из-за стола.");
			return;
		}

		WAITING.remove(table);
		WAITING.values().removeIf(other -> other.player().id().equals(ref.id())
				|| other.player().id().equals(seat.player().id()));
		Match match = Match.start(table, seat.player(), ref, seat.time(), true, true, now());
		MATCHES.put(table, match);
		changed(player.level().getServer(), match, "Партия началась!", true);
	}

	/** Отменяет без результата партию, в которую соперник не вернулся после рестарта. */
	public static boolean abort(ServerPlayer player) {
		Match match = matchOf(player.getUUID());
		if (match == null || !match.awaitingAfterRestart()) return false;
		MATCHES.remove(match.table());
		markDirty();
		say(player, "Партия отменена.");
		return true;
	}

	/** Рассылает новое состояние после действия; законченную партию убирает. */
	public static void changed(MinecraftServer server, Match match, String message) {
		changed(server, match, message, false);
	}

	// обычные ходы (пустое message) в чат не пишутся: их видно на доске
	private static void changed(MinecraftServer server, Match match, String message, boolean open) {
		for (ServerPlayer player : online(server, match)) {
			ChessNetworking.sendSnapshot(player, match, open);
			if (!message.isEmpty()) say(player, message + " " + describe(match));
		}
		if (match.game().isOver()) {
			MATCHES.remove(match.table());
		}
		markDirty();
	}

	public static String describe(Match match) {
		long now = now();
		List<String> san = match.game().sanMoves();
		String text = match.white().name() + " — " + match.black().name()
				+ (san.isEmpty() ? "" : ". Последний ход: " + san.getLast());
		if (match.time().timed()) {
			text += ". Часы: " + clock(match.remaining(Side.WHITE, now)) + " / " + clock(match.remaining(Side.BLACK, now));
		}
		var result = match.game().result();
		if (result != null) {
			return text + ". Итог: " + result.pgnScore() + " (" + result.reason() + ")";
		}
		if (match.paused()) return text + ". Пауза: ждём игрока.";
		return text + (match.game().position().sideToMove() == Side.WHITE ? ". Ход белых." : ". Ход чёрных.");
	}

	private static String clock(long millis) {
		long seconds = (millis + 999) / 1000;
		return String.format("%d:%02d", seconds / 60, seconds % 60);
	}

	private static List<ServerPlayer> online(MinecraftServer server, Match match) {
		List<ServerPlayer> players = new ArrayList<>(2);
		ServerPlayer white = server.getPlayerList().getPlayer(match.white().id());
		if (white != null) players.add(white);
		if (!match.solo()) {
			ServerPlayer black = server.getPlayerList().getPlayer(match.black().id());
			if (black != null) players.add(black);
		}
		return players;
	}

	private static void say(ServerPlayer player, String text) {
		player.sendSystemMessage(Component.literal(text));
	}

	private static void load(MinecraftServer server) {
		data = server.overworld().getDataStorage().computeIfAbsent(ChessSavedData.TYPE);
		for (String line : data.loaded()) {
			try {
				Match match = Match.restore(line);
				MATCHES.put(match.table(), match);
			} catch (RuntimeException e) {
				ChessMod.LOGGER.error("Не удалось загрузить партию: {}", line, e);
			}
		}
		data.bind(() -> MATCHES.values().stream()
				.filter(match -> !match.game().isOver())
				.map(match -> match.serialize(now()))
				.toList());
	}

	private static void markDirty() {
		if (data != null) data.setDirty();
	}

	private static void tick(MinecraftServer server) {
		long now = now();
		for (Match match : List.copyOf(MATCHES.values())) {
			match.tick(now);
			// партия могла закончиться и при входе или выходе игрока
			if (match.game().isOver()) changed(server, match, "Партия окончена.");
		}
		// часы идут постоянно, поэтому помечаем данные раз в секунду
		if (++ticks % 20 == 0 && !MATCHES.isEmpty()) markDirty();
	}

	private static void onJoin(ServerPlayer player) {
		Match match = matchOf(player.getUUID());
		if (match == null) return;
		match.reconnect(player.getUUID(), now());
		changed(player.level().getServer(), match, player.getName().getString() + " в игре.");
	}

	private static void onLeave(MinecraftServer server, ServerPlayer player) {
		WAITING.values().removeIf(seat -> seat.player().id().equals(player.getUUID()));
		Match match = matchOf(player.getUUID());
		if (match == null) return;
		match.disconnect(player.getUUID(), now());
		markDirty();
		for (ServerPlayer other : online(server, match)) {
			if (other == player) continue;
			ChessNetworking.sendSnapshot(other, match, false);
			say(other, player.getName().getString() + " отключился. " + describe(match));
		}
	}
}
