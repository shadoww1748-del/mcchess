package io.github.chessmod.match;

import io.github.chessmod.engine.Game;
import io.github.chessmod.engine.Move;
import io.github.chessmod.engine.Side;

import java.util.UUID;

/**
 * Партия между двумя игроками: правила (Game), часы, предложения и отключения.
 * Все методы получают текущее время в миллисекундах от монотонных часов.
 */
public final class Match {
	public static final long RECONNECT_MILLIS = 5 * 60_000L;

	public enum Reply { OK, OFFERED, NOT_PLAYER, NOT_YOUR_TURN, ILLEGAL, STALE, PAUSED, OVER, NOT_ALLOWED }

	private final UUID id;
	private final String table;
	private final PlayerRef white, black;
	private final TimeControl time;
	private final boolean hints, takebackAllowed;
	private final Game game = new Game();
	private final ChessClock clock;
	private final boolean[] present = {true, true};
	private final long[] deadline = {-1, -1};
	private boolean awaitingAfterRestart;
	private Side drawOffer, takebackOffer;

	private Match(UUID id, String table, PlayerRef white, PlayerRef black, TimeControl time,
			boolean hints, boolean takebackAllowed, long whiteMillis, long blackMillis) {
		this.id = id;
		this.table = table;
		this.white = white;
		this.black = black;
		this.time = time;
		this.hints = hints;
		this.takebackAllowed = takebackAllowed;
		this.clock = new ChessClock(whiteMillis, blackMillis);
	}

	public static Match start(String table, PlayerRef white, PlayerRef black, TimeControl time,
			boolean hints, boolean takebackAllowed, long now) {
		Match match = new Match(UUID.randomUUID(), table, white, black, time, hints, takebackAllowed,
				time.baseMillis(), time.baseMillis());
		match.syncClock(now);
		return match;
	}

	public UUID id() { return id; }
	public String table() { return table; }
	public PlayerRef white() { return white; }
	public PlayerRef black() { return black; }
	public TimeControl time() { return time; }
	public boolean hints() { return hints; }
	public Game game() { return game; }
	public boolean takebackAllowed() { return takebackAllowed; }
	public Side drawOffer() { return drawOffer; }
	public Side takebackOffer() { return takebackOffer; }
	public Side runningClock() { return clock.running(); }
	public long remaining(Side side, long now) { return clock.remaining(side, now); }
	public boolean paused() { return !present[0] || !present[1]; }
	public boolean awaitingAfterRestart() { return awaitingAfterRestart; }

	/** Один игрок за обе стороны — режим отладки. */
	public boolean solo() {
		return white.id().equals(black.id());
	}

	public boolean isPlayer(UUID player) {
		return white.id().equals(player) || black.id().equals(player);
	}

	private Side sideOf(UUID player) {
		if (solo() && isPlayer(player)) return game.position().sideToMove();
		if (white.id().equals(player)) return Side.WHITE;
		return black.id().equals(player) ? Side.BLACK : null;
	}

	/** expectedPly — сколько полуходов видел клиент; -1 отключает проверку. */
	public Reply move(UUID player, Move move, int expectedPly, long now) {
		Reply blocked = check(player, now);
		if (blocked != null) return blocked;
		Side side = sideOf(player);
		if (expectedPly >= 0 && expectedPly != game.moves().size()) return Reply.STALE;
		if (side != game.position().sideToMove()) return Reply.NOT_YOUR_TURN;
		if (!game.play(move)) return Reply.ILLEGAL;
		if (time.timed()) {
			clock.stop(now);
			clock.add(side, time.incrementMillis());
		}
		// ход отклоняет предложение ничьей соперника, своё остаётся в силе
		if (drawOffer != side) drawOffer = null;
		takebackOffer = null;
		syncClock(now);
		return Reply.OK;
	}

	public Reply resign(UUID player, long now) {
		expire(now);
		if (!isPlayer(player)) return Reply.NOT_PLAYER;
		if (game.isOver()) return Reply.OVER;
		game.resign(sideOf(player));
		syncClock(now);
		return Reply.OK;
	}

	/** Первый вызов предлагает ничью, вызов соперника принимает. */
	public Reply draw(UUID player, long now) {
		Reply blocked = check(player, now);
		if (blocked != null) return blocked;
		Side side = sideOf(player);
		if (!solo() && drawOffer != side.opposite()) {
			drawOffer = side;
			return Reply.OFFERED;
		}
		game.agreeDraw();
		syncClock(now);
		return Reply.OK;
	}

	/** Первый вызов просит отменить свой ход, вызов соперника соглашается. */
	public Reply takeback(UUID player, long now) {
		Reply blocked = check(player, now);
		if (blocked != null) return blocked;
		if (!takebackAllowed) return Reply.NOT_ALLOWED;
		if (solo()) {
			return undo(1, now);
		}
		Side side = sideOf(player);
		if (takebackOffer == side.opposite()) {
			return undo(pliesFor(takebackOffer), now);
		}
		if (game.moves().size() < pliesFor(side)) return Reply.NOT_ALLOWED;
		takebackOffer = side;
		return Reply.OFFERED;
	}

	// если уже ходит просящий, надо снять и ответ соперника
	private int pliesFor(Side requester) {
		return game.position().sideToMove() == requester ? 2 : 1;
	}

	private Reply undo(int plies, long now) {
		if (!game.undo(plies)) return Reply.NOT_ALLOWED;
		takebackOffer = null;
		drawOffer = null;
		syncClock(now);
		return Reply.OK;
	}

	public void disconnect(UUID player, long now) {
		expire(now);
		if (game.isOver()) return;
		for (Side side : Side.values()) {
			if (!idOf(side).equals(player)) continue;
			present[side.ordinal()] = false;
			// после рестарта отсчёт не запускается, пока оба не соберутся снова
			if (!awaitingAfterRestart) deadline[side.ordinal()] = now + RECONNECT_MILLIS;
		}
		syncClock(now);
	}

	public void reconnect(UUID player, long now) {
		expire(now);
		if (game.isOver()) return;
		for (Side side : Side.values()) {
			if (!idOf(side).equals(player)) continue;
			present[side.ordinal()] = true;
			deadline[side.ordinal()] = -1;
		}
		if (!paused()) awaitingAfterRestart = false;
		syncClock(now);
	}

	/** Вызывается каждый тик. true, если партия только что закончилась. */
	public boolean tick(long now) {
		boolean wasOver = game.isOver();
		expire(now);
		return !wasOver && game.isOver();
	}

	private void expire(long now) {
		if (game.isOver()) return;
		Side gone = null;
		for (Side side : Side.values()) {
			long limit = deadline[side.ordinal()];
			if (limit >= 0 && now >= limit && (gone == null || limit < deadline[gone.ordinal()])) gone = side;
		}
		Side running = clock.running();
		if (gone != null) {
			game.abandon(gone);
		} else if (running != null && clock.remaining(running, now) == 0) {
			game.timeout(running);
		} else {
			return;
		}
		clock.stop(now);
	}

	private Reply check(UUID player, long now) {
		expire(now);
		if (!isPlayer(player)) return Reply.NOT_PLAYER;
		if (game.isOver()) return Reply.OVER;
		return paused() ? Reply.PAUSED : null;
	}

	private UUID idOf(Side side) {
		return side == Side.WHITE ? white.id() : black.id();
	}

	private void syncClock(long now) {
		if (!time.timed() || game.isOver() || paused()) {
			clock.stop(now);
		} else if (clock.running() != game.position().sideToMove()) {
			clock.start(game.position().sideToMove(), now);
		}
	}

	/** Строка для сохранения незаконченной партии. */
	public String serialize(long now) {
		return String.join("|",
				id.toString(), table,
				white.id().toString(), white.name(),
				black.id().toString(), black.name(),
				Long.toString(time.baseMillis()), Long.toString(time.incrementMillis()),
				Boolean.toString(hints), Boolean.toString(takebackAllowed),
				Long.toString(clock.remaining(Side.WHITE, now)), Long.toString(clock.remaining(Side.BLACK, now)),
				String.join(" ", game.moves().stream().map(Move::toString).toList()));
	}

	/** Восстановленная партия стоит на паузе, пока не вернутся оба игрока. */
	public static Match restore(String data) {
		String[] f = data.split("\\|", -1);
		if (f.length != 13) throw new IllegalArgumentException("Bad match data");
		Match match = new Match(UUID.fromString(f[0]), f[1],
				new PlayerRef(UUID.fromString(f[2]), f[3]), new PlayerRef(UUID.fromString(f[4]), f[5]),
				new TimeControl(Long.parseLong(f[6]), Long.parseLong(f[7])),
				Boolean.parseBoolean(f[8]), Boolean.parseBoolean(f[9]),
				Long.parseLong(f[10]), Long.parseLong(f[11]));
		for (String move : f[12].split(" ")) {
			if (!move.isEmpty() && !match.game.play(Move.parse(move))) {
				throw new IllegalArgumentException("Illegal saved move: " + move);
			}
		}
		match.present[0] = false;
		match.present[1] = false;
		match.awaitingAfterRestart = true;
		return match;
	}
}
