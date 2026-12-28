package io.github.chessmod.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Партия: история позиций и ходов, результат. Не потокобезопасна (на сервере — только из главного потока). */
public final class Game {
	private final List<Position> positions = new ArrayList<>();
	private final List<String> keys = new ArrayList<>();
	private final List<Move> moves = new ArrayList<>();
	private final List<String> sanMoves = new ArrayList<>();
	private GameResult result;

	public Game() {
		this(Position.start());
	}

	public Game(Position initial) {
		positions.add(initial);
		keys.add(initial.repetitionKey());
		result = evaluate();
	}

	public Position position() {
		return positions.getLast();
	}

	public List<Move> moves() {
		return Collections.unmodifiableList(moves);
	}

	public List<String> sanMoves() {
		return Collections.unmodifiableList(sanMoves);
	}

	/** null, пока партия идёт. */
	public GameResult result() {
		return result;
	}

	public boolean isOver() {
		return result != null;
	}

	public List<Move> legalMoves() {
		return isOver() ? List.of() : position().legalMoves();
	}

	/** Возвращает false и ничего не меняет, если ход нелегален или партия окончена. */
	public boolean play(Move move) {
		if (!legalMoves().contains(move)) return false;
		Position before = position();
		sanMoves.add(San.of(before, move));
		moves.add(move);
		Position after = before.apply(move);
		positions.add(after);
		keys.add(after.repetitionKey());
		result = evaluate();
		return true;
	}

	/** Отмена последних полуходов (takeback). Только пока партия идёт. */
	public boolean undo(int plies) {
		if (isOver() || plies < 1 || plies > moves.size()) return false;
		for (int i = 0; i < plies; i++) {
			positions.removeLast();
			keys.removeLast();
			moves.removeLast();
			sanMoves.removeLast();
		}
		return true;
	}

	public void resign(Side side) {
		finish(new GameResult(side.opposite(), GameResult.Reason.RESIGNATION));
	}

	/** Игрок side не вернулся после отключения. */
	public void abandon(Side side) {
		finish(new GameResult(side.opposite(), GameResult.Reason.ABANDONED));
	}

	/** Согласие обоих игроков проверяет сервер. */
	public void agreeDraw() {
		finish(new GameResult(null, GameResult.Reason.AGREEMENT));
	}

	/** У стороны flagged кончилось время. */
	public void timeout(Side flagged) {
		Position position = position();
		boolean cannotWin = position.hasLoneKing(flagged.opposite()) || position.hasInsufficientMaterial();
		finish(cannotWin
				? new GameResult(null, GameResult.Reason.TIMEOUT_VS_INSUFFICIENT)
				: new GameResult(flagged.opposite(), GameResult.Reason.TIMEOUT));
	}

	private void finish(GameResult outcome) {
		if (result == null) result = outcome;
	}

	// порядок важен: мат на сотом полуходе сильнее правила 50 ходов
	private GameResult evaluate() {
		Position position = position();
		if (position.legalMoves().isEmpty()) {
			return position.inCheck()
					? new GameResult(position.sideToMove().opposite(), GameResult.Reason.CHECKMATE)
					: new GameResult(null, GameResult.Reason.STALEMATE);
		}
		if (position.hasInsufficientMaterial()) {
			return new GameResult(null, GameResult.Reason.INSUFFICIENT_MATERIAL);
		}
		if (position.halfmoveClock() >= 100) {
			return new GameResult(null, GameResult.Reason.FIFTY_MOVES);
		}
		if (Collections.frequency(keys, keys.getLast()) >= 3) {
			return new GameResult(null, GameResult.Reason.THREEFOLD_REPETITION);
		}
		return null;
	}

	/** Теги (Event, White, Black, Date...) передаёт вызывающий; Result и FEN добавляются сами. */
	public String toPgn(Map<String, String> tags) {
		String score = result == null ? "*" : result.pgnScore();
		StringBuilder pgn = new StringBuilder();
		tags.forEach((name, value) -> tag(pgn, name, value));
		tag(pgn, "Result", score);
		Position initial = positions.getFirst();
		if (!initial.toFen().equals(Position.START_FEN)) {
			tag(pgn, "SetUp", "1");
			tag(pgn, "FEN", initial.toFen());
		}
		pgn.append('\n');
		for (int i = 0; i < sanMoves.size(); i++) {
			Position before = positions.get(i);
			if (before.sideToMove() == Side.WHITE) {
				pgn.append(before.fullmoveNumber()).append(". ");
			} else if (i == 0) {
				pgn.append(before.fullmoveNumber()).append("... ");
			}
			pgn.append(sanMoves.get(i)).append(' ');
		}
		return pgn.append(score).toString();
	}

	private static void tag(StringBuilder pgn, String name, String value) {
		String escaped = value.replace("\\", "\\\\").replace("\"", "\\\"");
		pgn.append('[').append(name).append(" \"").append(escaped).append("\"]\n");
	}
}
