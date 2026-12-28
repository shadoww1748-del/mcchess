package io.github.chessmod.client.gui;

import io.github.chessmod.ChessMod;
import io.github.chessmod.client.ClientMatchState;
import io.github.chessmod.engine.Move;
import io.github.chessmod.engine.Piece;
import io.github.chessmod.engine.PieceType;
import io.github.chessmod.engine.Position;
import io.github.chessmod.engine.Side;
import io.github.chessmod.engine.Squares;
import io.github.chessmod.network.ActionPayload;
import io.github.chessmod.network.SnapshotPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Locale;

/** Доска и управление партией. Правил не решает: только показывает снимок и шлёт намерения. */
public class ChessScreen extends Screen {
	private static final int TEXTURE = 128;
	private static final int PANEL = 112;
	private static final long ANIMATION_MILLIS = 180;
	private static final PieceType[] PROMOTIONS = {PieceType.QUEEN, PieceType.KNIGHT, PieceType.ROOK, PieceType.BISHOP};

	private final BoardTheme theme = BoardTheme.WOOD;
	private SnapshotPayload snapshot;
	private Position position;

	private int cell, boardX, boardY;
	private int selected = Squares.NONE;
	private Move pendingPromotion; // ход без выбранной фигуры
	private Move animating;
	private long animationStart;
	private boolean confirmResign;
	private Button drawButton, takebackButton, resignButton;

	public ChessScreen(SnapshotPayload snapshot) {
		super(Component.literal("Шахматы"));
		this.snapshot = snapshot;
		this.position = Position.fromFen(snapshot.fen());
	}

	public void onSnapshot(SnapshotPayload next) {
		boolean sameMatch = next.matchId().equals(snapshot.matchId());
		int added = next.sanMoves().size() - snapshot.sanMoves().size();
		animating = sameMatch && added == 1 && !next.lastMove().isEmpty() ? Move.parse(next.lastMove()) : null;
		animationStart = System.nanoTime();
		if (!sameMatch || added != 0 || next.paused()) {
			selected = Squares.NONE;
			pendingPromotion = null;
		}
		confirmResign = false;
		snapshot = next;
		position = Position.fromFen(next.fen());
		updateButtons();
	}

	@Override
	protected void init() {
		cell = Math.max(16, Math.min((height - 16) / 8, (width - PANEL - 24) / 8));
		boardX = (width - cell * 8 - PANEL - 8) / 2;
		boardY = (height - cell * 8) / 2;

		int x = panelX() + 6;
		int bottom = boardY + cell * 8 - 24;
		drawButton = addRenderableWidget(Button.builder(Component.empty(), b -> send(ActionPayload.Kind.DRAW, ""))
				.bounds(x, bottom - 62, PANEL - 12, 18).build());
		takebackButton = addRenderableWidget(Button.builder(Component.empty(), b -> send(ActionPayload.Kind.TAKEBACK, ""))
				.bounds(x, bottom - 42, PANEL - 12, 18).build());
		resignButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			// сдача только со второго нажатия
			if (confirmResign) send(ActionPayload.Kind.RESIGN, "");
			confirmResign = !confirmResign;
			updateButtons();
		}).bounds(x, bottom - 22, PANEL - 12, 18).build());
		updateButtons();
	}

	private void updateButtons() {
		if (drawButton == null) return;
		boolean playing = snapshot.reason().isEmpty();
		boolean active = playing && !snapshot.paused();
		drawButton.setMessage(Component.literal(offeredToMe(snapshot.drawOffer()) ? "Принять ничью" : "Ничья"));
		takebackButton.setMessage(Component.literal(offeredToMe(snapshot.takebackOffer()) ? "Разрешить отмену" : "Отменить ход"));
		resignButton.setMessage(Component.literal(confirmResign ? "Точно сдаться?" : "Сдаться"));
		drawButton.active = active;
		takebackButton.active = active && snapshot.takebackAllowed() && !snapshot.sanMoves().isEmpty();
		resignButton.active = playing;
	}

	private boolean offeredToMe(int offer) {
		return offer >= 0 && snapshot.yourSide() < 2 && offer != snapshot.yourSide();
	}

	private void send(ActionPayload.Kind kind, String move) {
		ClientPlayNetworking.send(new ActionPayload(snapshot.matchId(), kind, move, snapshot.sanMoves().size()));
	}

	@Override
	public boolean isPauseScreen() {
		return false; // иначе в одиночном мире и на LAN-хосте встанет сервер
	}

	// ---------- ввод ----------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0) {
			int square = squareAt(event.x(), event.y());
			if (pendingPromotion != null) {
				choosePromotion(square);
				return true;
			}
			if (square != Squares.NONE) {
				clickSquare(square);
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	private boolean myTurn() {
		return snapshot.reason().isEmpty() && !snapshot.paused()
				&& (snapshot.yourSide() == 2 || snapshot.yourSide() == position.sideToMove().ordinal());
	}

	private void clickSquare(int square) {
		if (!myTurn()) return;
		Piece piece = position.pieceAt(square);
		if (piece != null && piece.side() == position.sideToMove()) {
			selected = selected == square ? Squares.NONE : square;
			return;
		}
		if (selected == Squares.NONE) return;
		if (isTarget(square)) {
			boolean promotion = position.pieceAt(selected).type() == PieceType.PAWN
					&& (Squares.rank(square) == 0 || Squares.rank(square) == 7);
			if (promotion) {
				pendingPromotion = new Move(selected, square);
				return;
			}
			send(ActionPayload.Kind.MOVE, new Move(selected, square).toString());
		}
		selected = Squares.NONE;
	}

	// без подсказок сервер не присылает ходы и сам проверит любой выбор
	private boolean isTarget(int square) {
		List<String> legal = snapshot.legalMoves();
		return legal.isEmpty() || legal.stream().map(Move::parse)
				.anyMatch(m -> m.from() == selected && m.to() == square);
	}

	/** Клетки меню идут от поля превращения к центру доски. */
	private int promotionSquare(int index) {
		int to = pendingPromotion.to();
		int step = Squares.rank(to) == 7 ? -8 : 8;
		return to + step * index;
	}

	private void choosePromotion(int square) {
		for (int i = 0; i < PROMOTIONS.length; i++) {
			if (square == promotionSquare(i)) {
				send(ActionPayload.Kind.MOVE,
						new Move(pendingPromotion.from(), pendingPromotion.to(), PROMOTIONS[i]).toString());
			}
		}
		pendingPromotion = null;
		selected = Squares.NONE;
	}

	// ---------- координаты ----------

	private boolean flipped() {
		return snapshot.yourSide() == 1;
	}

	private int screenX(int square) {
		int file = Squares.file(square);
		return boardX + (flipped() ? 7 - file : file) * cell;
	}

	private int screenY(int square) {
		int rank = Squares.rank(square);
		return boardY + (flipped() ? rank : 7 - rank) * cell;
	}

	private int squareAt(double x, double y) {
		int column = (int) Math.floor((x - boardX) / cell);
		int row = (int) Math.floor((y - boardY) / cell);
		if (column < 0 || column > 7 || row < 0 || row > 7) return Squares.NONE;
		return flipped() ? Squares.of(7 - column, row) : Squares.of(column, 7 - row);
	}

	private int panelX() {
		return boardX + cell * 8 + 8;
	}

	// ---------- отрисовка ----------

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		drawBoard(graphics);
		drawPanel(graphics);
		super.render(graphics, mouseX, mouseY, delta); // кнопки поверх панели
		if (pendingPromotion != null) drawPromotion(graphics, mouseX, mouseY);
	}

	private void drawBoard(GuiGraphics graphics) {
		graphics.fill(boardX - 4, boardY - 4, boardX + cell * 8 + 4, boardY + cell * 8 + 4, theme.frame());
		Move last = snapshot.lastMove().isEmpty() ? null : Move.parse(snapshot.lastMove());
		int checked = position.inCheck() ? position.kingSquare(position.sideToMove()) : Squares.NONE;

		for (int square = 0; square < 64; square++) {
			int x = screenX(square), y = screenY(square);
			boolean light = (Squares.file(square) + Squares.rank(square)) % 2 == 1;
			graphics.fill(x, y, x + cell, y + cell, light ? theme.light() : theme.dark());
			if (last != null && (square == last.from() || square == last.to())) {
				graphics.fill(x, y, x + cell, y + cell, theme.lastMove());
			}
			if (square == selected) graphics.fill(x, y, x + cell, y + cell, theme.selected());
			if (square == checked) texture(graphics, "check", x, y);

			// подписи a–h и 1–8 по краям
			int ink = light ? theme.dark() : theme.light();
			if (y == boardY + cell * 7) {
				graphics.drawString(font, Squares.name(square).substring(0, 1), x + cell - 7, y + cell - 9, ink, false);
			}
			if (x == boardX) graphics.drawString(font, Squares.name(square).substring(1), x + 2, y + 2, ink, false);
		}

		if (selected != Squares.NONE) {
			for (String uci : snapshot.legalMoves()) {
				Move move = Move.parse(uci);
				if (move.from() != selected) continue;
				boolean capture = position.pieceAt(move.to()) != null
						|| (position.pieceAt(selected).type() == PieceType.PAWN
						&& Squares.file(move.from()) != Squares.file(move.to()));
				texture(graphics, capture ? "ring" : "dot", screenX(move.to()), screenY(move.to()));
			}
		}
		drawPieces(graphics);
	}

	private void drawPieces(GuiGraphics graphics) {
		float progress = Math.min(1f, (System.nanoTime() - animationStart) / 1_000_000f / ANIMATION_MILLIS);
		if (progress >= 1f) animating = null;
		int rookFrom = Squares.NONE, rookTo = Squares.NONE;
		if (animating != null) {
			Piece moved = position.pieceAt(animating.to());
			// при рокировке вместе с королём едет ладья
			if (moved != null && moved.type() == PieceType.KING
					&& Math.abs(animating.to() - animating.from()) == 2) {
				boolean isShort = animating.to() > animating.from();
				rookFrom = isShort ? animating.to() + 1 : animating.to() - 2;
				rookTo = isShort ? animating.to() - 1 : animating.to() + 1;
			}
		}
		for (int square = 0; square < 64; square++) {
			boolean moving = animating != null && (square == animating.to() || square == rookTo);
			if (!moving && position.pieceAt(square) != null) {
				piece(graphics, position.pieceAt(square), screenX(square), screenY(square));
			}
		}
		// движущиеся фигуры рисуются последними, поверх остальных
		if (animating != null) {
			float eased = 1f - (1f - progress) * (1f - progress) * (1f - progress);
			slide(graphics, animating.from(), animating.to(), eased);
			if (rookTo != Squares.NONE) slide(graphics, rookFrom, rookTo, eased);
		}
	}

	private void slide(GuiGraphics graphics, int from, int to, float t) {
		Piece piece = position.pieceAt(to);
		if (piece == null) return;
		int x = Math.round(screenX(from) + (screenX(to) - screenX(from)) * t);
		int y = Math.round(screenY(from) + (screenY(to) - screenY(from)) * t);
		piece(graphics, piece, x, y);
	}

	private void piece(GuiGraphics graphics, Piece piece, int x, int y) {
		texture(graphics, "pieces/" + (piece.side() == Side.WHITE ? "w" : "b")
				+ Character.toLowerCase(piece.type().letter()), x, y);
	}

	private void texture(GuiGraphics graphics, String name, int x, int y) {
		Identifier id = ChessMod.id("textures/gui/" + name + ".png");
		graphics.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0f, 0f, cell, cell,
				TEXTURE, TEXTURE, TEXTURE, TEXTURE);
	}

	private void drawPromotion(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.fill(boardX, boardY, boardX + cell * 8, boardY + cell * 8, 0x90000000);
		int hovered = squareAt(mouseX, mouseY);
		for (int i = 0; i < PROMOTIONS.length; i++) {
			int square = promotionSquare(i);
			int x = screenX(square), y = screenY(square);
			graphics.fill(x, y, x + cell, y + cell, square == hovered ? theme.accent() : theme.light());
			piece(graphics, new Piece(position.sideToMove(), PROMOTIONS[i]), x, y);
		}
	}

	private void drawPanel(GuiGraphics graphics) {
		int x = panelX(), top = boardY - 4, bottom = boardY + cell * 8 + 4;
		graphics.fill(x, top, x + PANEL, bottom, theme.panel());
		Side upper = flipped() ? Side.WHITE : Side.BLACK;
		drawPlayer(graphics, upper, x, top + 4);
		drawPlayer(graphics, upper.opposite(), x, bottom - 26);

		graphics.drawString(font, status(), x + 6, top + 30, theme.accent(), false);
		drawMoves(graphics, x + 6, top + 44, bottom - 118);
	}

	private void drawPlayer(GuiGraphics graphics, Side side, int x, int y) {
		boolean toMove = snapshot.reason().isEmpty() && position.sideToMove() == side;
		String name = side == Side.WHITE ? snapshot.whiteName() : snapshot.blackName();
		graphics.drawString(font, font.plainSubstrByWidth(name, PANEL - 12), x + 6, y,
				toMove ? theme.accent() : theme.text(), false);
		if (!snapshot.timed()) return;
		long millis = side == Side.WHITE ? snapshot.whiteMillis() : snapshot.blackMillis();
		if (snapshot.running() == side.ordinal()) millis = Math.max(0, millis - ClientMatchState.age());
		graphics.drawString(font, clock(millis), x + 6, y + 11, millis < 20_000 ? 0xFFFF6B5E : theme.text(), false);
	}

	// последние 20 секунд показываются с десятыми
	private static String clock(long millis) {
		if (millis < 20_000) return String.format(Locale.ROOT, "%.1f", millis / 1000.0);
		long seconds = (millis + 999) / 1000;
		return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
	}

	private void drawMoves(GuiGraphics graphics, int x, int top, int bottom) {
		List<String> moves = snapshot.sanMoves();
		int rows = Math.max(0, (bottom - top) / 10);
		int total = (moves.size() + 1) / 2;
		for (int row = Math.max(0, total - rows), line = 0; row < total; row++, line++) {
			int y = top + line * 10;
			graphics.drawString(font, (row + 1) + ".", x, y, 0xFF9C8B72, false);
			graphics.drawString(font, moves.get(row * 2), x + 20, y, theme.text(), false);
			if (row * 2 + 1 < moves.size()) {
				graphics.drawString(font, moves.get(row * 2 + 1), x + 62, y, theme.text(), false);
			}
		}
	}

	private String status() {
		if (!snapshot.reason().isEmpty()) {
			return snapshot.winner() < 0 ? "Ничья" : snapshot.winner() == 0 ? "Победа белых" : "Победа чёрных";
		}
		if (snapshot.paused()) return "Пауза";
		if (offeredToMe(snapshot.drawOffer())) return "Предлагают ничью";
		if (offeredToMe(snapshot.takebackOffer())) return "Просят отмену";
		if (snapshot.yourSide() < 2) return myTurn() ? "Ваш ход" : "Ход соперника";
		return position.sideToMove() == Side.WHITE ? "Ход белых" : "Ход чёрных";
	}
}
