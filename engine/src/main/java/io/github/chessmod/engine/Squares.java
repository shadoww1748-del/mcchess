package io.github.chessmod.engine;

/** Клетка — число 0..63: a1 = 0, h1 = 7, a8 = 56. */
public final class Squares {
	public static final int NONE = -1;

	private Squares() {
	}

	public static int of(int file, int rank) {
		return rank * 8 + file;
	}

	public static int file(int square) {
		return square & 7;
	}

	public static int rank(int square) {
		return square >> 3;
	}

	public static int parse(String name) {
		if (name.length() != 2 || name.charAt(0) < 'a' || name.charAt(0) > 'h'
				|| name.charAt(1) < '1' || name.charAt(1) > '8') {
			throw new IllegalArgumentException("Bad square: " + name);
		}
		return of(name.charAt(0) - 'a', name.charAt(1) - '1');
	}

	public static String name(int square) {
		return "" + (char) ('a' + file(square)) + (char) ('1' + rank(square));
	}

	static boolean isLight(int square) {
		return (file(square) + rank(square)) % 2 == 1;
	}
}
