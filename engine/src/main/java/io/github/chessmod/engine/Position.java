package io.github.chessmod.engine;

import java.util.ArrayList;
import java.util.List;

/** Неизменяемая позиция: фигуры, очередь хода, права на рокировку, en passant, счётчики. */
public final class Position {
	public static final String START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

	// биты прав на рокировку
	private static final int WK = 1, WQ = 2, BK = 4, BQ = 8;

	private static final int[][] KNIGHT = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
	private static final int[][] STRAIGHT = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
	private static final int[][] DIAGONAL = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
	private static final int[][] ALL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
	private static final PieceType[] PROMOTIONS = {PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT};

	private final Piece[] board;
	private final Side sideToMove;
	private final int castling;
	private final int enPassant;
	private final int halfmoveClock;
	private final int fullmoveNumber;

	private Position(Piece[] board, Side sideToMove, int castling, int enPassant, int halfmoveClock, int fullmoveNumber) {
		this.board = board;
		this.sideToMove = sideToMove;
		this.castling = castling;
		this.enPassant = enPassant;
		this.halfmoveClock = halfmoveClock;
		this.fullmoveNumber = fullmoveNumber;
	}

	public static Position start() {
		return fromFen(START_FEN);
	}

	public static Position fromFen(String fen) {
		String[] parts = fen.trim().split("\\s+");
		if (parts.length < 4) {
			throw new IllegalArgumentException("Bad FEN: " + fen);
		}
		String[] ranks = parts[0].split("/");
		if (ranks.length != 8) {
			throw new IllegalArgumentException("Bad FEN: " + fen);
		}
		Piece[] board = new Piece[64];
		for (int i = 0; i < 8; i++) {
			int file = 0;
			for (char c : ranks[i].toCharArray()) {
				if (Character.isDigit(c)) {
					file += c - '0';
				} else if (file < 8) {
					board[Squares.of(file++, 7 - i)] = Piece.fromFen(c);
				} else {
					throw new IllegalArgumentException("Bad FEN: " + fen);
				}
			}
			if (file != 8) {
				throw new IllegalArgumentException("Bad FEN: " + fen);
			}
		}
		int castling = 0;
		if (parts[2].contains("K")) castling |= WK;
		if (parts[2].contains("Q")) castling |= WQ;
		if (parts[2].contains("k")) castling |= BK;
		if (parts[2].contains("q")) castling |= BQ;
		return new Position(board,
				parts[1].equals("w") ? Side.WHITE : Side.BLACK,
				castling,
				parts[3].equals("-") ? Squares.NONE : Squares.parse(parts[3]),
				parts.length > 4 ? Integer.parseInt(parts[4]) : 0,
				parts.length > 5 ? Integer.parseInt(parts[5]) : 1);
	}

	public String toFen() {
		return placement() + " " + (sideToMove == Side.WHITE ? "w" : "b") + " " + castlingText() + " "
				+ (enPassant == Squares.NONE ? "-" : Squares.name(enPassant))
				+ " " + halfmoveClock + " " + fullmoveNumber;
	}

	/** Ключ для троекратного повторения: en passant учитывается, только если взятие реально возможно. */
	String repetitionKey() {
		boolean canCapture = enPassant != Squares.NONE && legalMoves().stream()
				.anyMatch(m -> m.to() == enPassant && board[m.from()].type() == PieceType.PAWN);
		return placement() + " " + sideToMove + " " + castlingText() + " " + (canCapture ? enPassant : "-");
	}

	private String placement() {
		StringBuilder out = new StringBuilder();
		for (int rank = 7; rank >= 0; rank--) {
			int empty = 0;
			for (int file = 0; file < 8; file++) {
				Piece piece = board[Squares.of(file, rank)];
				if (piece == null) {
					empty++;
					continue;
				}
				if (empty > 0) out.append(empty);
				empty = 0;
				out.append(piece.fenChar());
			}
			if (empty > 0) out.append(empty);
			if (rank > 0) out.append('/');
		}
		return out.toString();
	}

	private String castlingText() {
		String text = ((castling & WK) != 0 ? "K" : "") + ((castling & WQ) != 0 ? "Q" : "")
				+ ((castling & BK) != 0 ? "k" : "") + ((castling & BQ) != 0 ? "q" : "");
		return text.isEmpty() ? "-" : text;
	}

	public Piece pieceAt(int square) {
		return board[square];
	}

	public Side sideToMove() {
		return sideToMove;
	}

	public int halfmoveClock() {
		return halfmoveClock;
	}

	public int fullmoveNumber() {
		return fullmoveNumber;
	}

	public boolean inCheck() {
		return isKingAttacked(sideToMove);
	}

	/** Клетка короля или Squares.NONE. */
	public int kingSquare(Side side) {
		for (int s = 0; s < 64; s++) {
			if (is(s, side, PieceType.KING)) return s;
		}
		return Squares.NONE;
	}

	private boolean isKingAttacked(Side side) {
		int king = kingSquare(side);
		return king != Squares.NONE && isAttacked(king, side.opposite());
	}

	public boolean isAttacked(int square, Side by) {
		int file = Squares.file(square);
		int rank = Squares.rank(square);
		// пешка атакует «вперёд», поэтому ищем её на горизонталь позади
		for (int df : new int[] {-1, 1}) {
			if (at(file + df, rank - by.forward(), by, PieceType.PAWN)) return true;
		}
		for (int[] d : KNIGHT) {
			if (at(file + d[0], rank + d[1], by, PieceType.KNIGHT)) return true;
		}
		for (int[] d : ALL) {
			if (at(file + d[0], rank + d[1], by, PieceType.KING)) return true;
		}
		return rayHits(file, rank, STRAIGHT, by, PieceType.ROOK) || rayHits(file, rank, DIAGONAL, by, PieceType.BISHOP);
	}

	private boolean rayHits(int file, int rank, int[][] directions, Side by, PieceType slider) {
		for (int[] d : directions) {
			for (int f = file + d[0], r = rank + d[1]; inside(f, r); f += d[0], r += d[1]) {
				Piece piece = board[Squares.of(f, r)];
				if (piece == null) continue;
				if (piece.side() == by && (piece.type() == slider || piece.type() == PieceType.QUEEN)) return true;
				break;
			}
		}
		return false;
	}

	public List<Move> legalMoves() {
		List<Move> moves = new ArrayList<>(48);
		for (int from = 0; from < 64; from++) {
			Piece piece = board[from];
			if (piece == null || piece.side() != sideToMove) continue;
			switch (piece.type()) {
				case PAWN -> pawnMoves(from, moves);
				case KNIGHT -> stepMoves(from, KNIGHT, moves);
				case BISHOP -> slideMoves(from, DIAGONAL, moves);
				case ROOK -> slideMoves(from, STRAIGHT, moves);
				case QUEEN -> slideMoves(from, ALL, moves);
				case KING -> {
					stepMoves(from, ALL, moves);
					castlingMoves(from, moves);
				}
			}
		}
		// нельзя оставить своего короля под шахом
		moves.removeIf(move -> apply(move).isKingAttacked(sideToMove));
		return moves;
	}

	private void pawnMoves(int from, List<Move> moves) {
		int file = Squares.file(from);
		int rank = Squares.rank(from);
		int next = rank + sideToMove.forward();
		if (!inside(file, next)) return;
		if (board[Squares.of(file, next)] == null) {
			addPawnMove(from, Squares.of(file, next), moves);
			int startRank = sideToMove.homeRank() + sideToMove.forward();
			int jump = next + sideToMove.forward();
			if (rank == startRank && board[Squares.of(file, jump)] == null) {
				moves.add(new Move(from, Squares.of(file, jump)));
			}
		}
		for (int df : new int[] {-1, 1}) {
			if (!inside(file + df, next)) continue;
			int to = Squares.of(file + df, next);
			Piece target = board[to];
			boolean capture = target != null && target.side() != sideToMove && target.type() != PieceType.KING;
			// en passant: битое поле на 6-й (для белых) или 3-й (для чёрных) и пешка соперника рядом
			boolean passing = to == enPassant && target == null
					&& next == (sideToMove == Side.WHITE ? 5 : 2)
					&& is(Squares.of(file + df, rank), sideToMove.opposite(), PieceType.PAWN);
			if (capture || passing) addPawnMove(from, to, moves);
		}
	}

	private void addPawnMove(int from, int to, List<Move> moves) {
		if (Squares.rank(to) == sideToMove.opposite().homeRank()) {
			for (PieceType type : PROMOTIONS) moves.add(new Move(from, to, type));
		} else {
			moves.add(new Move(from, to));
		}
	}

	private void stepMoves(int from, int[][] offsets, List<Move> moves) {
		for (int[] d : offsets) {
			int f = Squares.file(from) + d[0];
			int r = Squares.rank(from) + d[1];
			if (!inside(f, r)) continue;
			Piece target = board[Squares.of(f, r)];
			if (target == null || (target.side() != sideToMove && target.type() != PieceType.KING)) {
				moves.add(new Move(from, Squares.of(f, r)));
			}
		}
	}

	private void slideMoves(int from, int[][] directions, List<Move> moves) {
		for (int[] d : directions) {
			for (int f = Squares.file(from) + d[0], r = Squares.rank(from) + d[1]; inside(f, r); f += d[0], r += d[1]) {
				Piece target = board[Squares.of(f, r)];
				if (target == null) {
					moves.add(new Move(from, Squares.of(f, r)));
					continue;
				}
				if (target.side() != sideToMove && target.type() != PieceType.KING) {
					moves.add(new Move(from, Squares.of(f, r)));
				}
				break;
			}
		}
	}

	private void castlingMoves(int from, List<Move> moves) {
		int rank = sideToMove.homeRank();
		Side enemy = sideToMove.opposite();
		if (from != Squares.of(4, rank) || isAttacked(from, enemy)) return;
		int shortRight = sideToMove == Side.WHITE ? WK : BK;
		int longRight = sideToMove == Side.WHITE ? WQ : BQ;
		// короткая: f и g пусты и не биты
		if ((castling & shortRight) != 0 && is(Squares.of(7, rank), sideToMove, PieceType.ROOK)
				&& empty(rank, 5, 6)
				&& !isAttacked(Squares.of(5, rank), enemy) && !isAttacked(Squares.of(6, rank), enemy)) {
			moves.add(new Move(from, Squares.of(6, rank)));
		}
		// длинная: b, c, d пусты; биты не должны быть только c и d
		if ((castling & longRight) != 0 && is(Squares.of(0, rank), sideToMove, PieceType.ROOK)
				&& empty(rank, 1, 2, 3)
				&& !isAttacked(Squares.of(3, rank), enemy) && !isAttacked(Squares.of(2, rank), enemy)) {
			moves.add(new Move(from, Squares.of(2, rank)));
		}
	}

	private boolean empty(int rank, int... files) {
		for (int file : files) {
			if (board[Squares.of(file, rank)] != null) return false;
		}
		return true;
	}

	/**
	 * Применяет ход без проверки легальности, поэтому доступен только внутри движка.
	 * Снаружи ходы делаются через {@link Game#play(Move)}.
	 */
	Position apply(Move move) {
		Piece[] next = board.clone();
		Piece piece = next[move.from()];
		boolean pawn = piece.type() == PieceType.PAWN;
		boolean capture = next[move.to()] != null;
		next[move.from()] = null;

		if (pawn && move.to() == enPassant && !capture) {
			next[Squares.of(Squares.file(move.to()), Squares.rank(move.from()))] = null;
			capture = true;
		}
		next[move.to()] = move.promotion() == null ? piece : new Piece(piece.side(), move.promotion());

		if (piece.type() == PieceType.KING && Math.abs(move.to() - move.from()) == 2) {
			int rank = Squares.rank(move.from());
			boolean isShort = move.to() > move.from();
			int rookFrom = Squares.of(isShort ? 7 : 0, rank);
			next[Squares.of(isShort ? 5 : 3, rank)] = next[rookFrom];
			next[rookFrom] = null;
		}

		int rights = castling & rightsKept(move.from()) & rightsKept(move.to());
		int passed = pawn && Math.abs(move.to() - move.from()) == 16
				? (move.from() + move.to()) / 2
				: Squares.NONE;
		return new Position(next, sideToMove.opposite(), rights, passed,
				pawn || capture ? 0 : halfmoveClock + 1,
				sideToMove == Side.BLACK ? fullmoveNumber + 1 : fullmoveNumber);
	}

	/** Ход с клетки короля или ладьи (или взятие на ней) снимает права на рокировку. */
	private static int rightsKept(int square) {
		return switch (square) {
			case 0 -> ~WQ;
			case 4 -> ~(WK | WQ);
			case 7 -> ~WK;
			case 56 -> ~BQ;
			case 60 -> ~(BK | BQ);
			case 63 -> ~BK;
			default -> ~0;
		};
	}

	/** Недостаточный материал: мат невозможен ни при какой игре. */
	public boolean hasInsufficientMaterial() {
		int knights = 0, lightBishops = 0, darkBishops = 0;
		for (int s = 0; s < 64; s++) {
			if (board[s] == null) continue;
			switch (board[s].type()) {
				case KING -> { }
				case KNIGHT -> knights++;
				case BISHOP -> {
					if (Squares.isLight(s)) lightBishops++;
					else darkBishops++;
				}
				default -> {
					return false;
				}
			}
		}
		if (knights == 0) return lightBishops == 0 || darkBishops == 0;
		return knights == 1 && lightBishops + darkBishops == 0;
	}

	boolean hasLoneKing(Side side) {
		for (Piece piece : board) {
			if (piece != null && piece.side() == side && piece.type() != PieceType.KING) return false;
		}
		return true;
	}

	private boolean is(int square, Side side, PieceType type) {
		Piece piece = board[square];
		return piece != null && piece.side() == side && piece.type() == type;
	}

	private boolean at(int file, int rank, Side side, PieceType type) {
		return inside(file, rank) && is(Squares.of(file, rank), side, type);
	}

	private static boolean inside(int file, int rank) {
		return file >= 0 && file < 8 && rank >= 0 && rank < 8;
	}
}
