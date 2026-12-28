package io.github.chessmod.client.gui;

/** Цвета доски (ARGB). Остальные темы добавятся на этапе 4. */
public record BoardTheme(int light, int dark, int frame, int lastMove, int selected, int panel, int text, int accent) {
	public static final BoardTheme WOOD = new BoardTheme(
			0xFFECD6AC, 0xFFA46F48, 0xFF4A2F1D, 0x78F5CD3C, 0x8C50A05A, 0xF02B1D14, 0xFFF3E6CC, 0xFFF5CD3C);
}
