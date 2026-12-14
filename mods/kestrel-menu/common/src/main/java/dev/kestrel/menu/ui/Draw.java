package dev.kestrel.menu.ui;

import dev.kestrel.menu.platform.Canvas;

/** Shapes built from plain rectangles, so they look the same in every version. */
public final class Draw {
	private Draw() {}

	public static int alpha(int argb, float alpha) {
		int a = Math.round(((argb >>> 24) & 0xFF) * Math.max(0, Math.min(1, alpha)));
		return (a << 24) | (argb & 0x00FFFFFF);
	}

	public static int mix(int from, int to, float t) {
		t = Math.max(0, Math.min(1, t));
		int a = (int) (((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
		int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
		int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
		int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	/** How far row {@code i} of a corner with radius {@code r} is pushed in. */
	private static int inset(int r, int i) {
		double dy = r - i - 0.5;
		return (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
	}

	private static final int[][] INSETS = new int[33][];

	/** Row insets for a corner of radius {@code r}, worked out once. */
	private static int[] insets(int r) {
		if (r >= INSETS.length) {
			int[] rows = new int[r];
			for (int i = 0; i < r; i++) rows[i] = inset(r, i);
			return rows;
		}
		int[] rows = INSETS[r];
		if (rows == null) {
			rows = new int[r];
			for (int i = 0; i < r; i++) rows[i] = inset(r, i);
			INSETS[r] = rows;
		}
		return rows;
	}

	/**
	 * A filled rectangle with rounded corners. Rows that are pushed in by the same amount are drawn as one
	 * rectangle, so it covers exactly the same pixels with as few draws as possible.
	 */
	public static void round(Canvas c, int x0, int y0, int x1, int y1, int radius, int argb) {
		if ((argb >>> 24) == 0 || x1 <= x0 || y1 <= y0) return;
		int r = Math.min(radius, Math.min((x1 - x0) / 2, (y1 - y0) / 2));
		if (r <= 0) {
			c.fill(x0, y0, x1, y1, argb);
			return;
		}
		int[] rows = insets(r);
		// Rows that are not pushed in at all join the middle block.
		int straight = r;
		while (straight > 0 && rows[straight - 1] == 0) straight--;
		c.fill(x0, y0 + straight, x1, y1 - straight, argb);
		int i = 0;
		while (i < straight) {
			int in = rows[i];
			int j = i + 1;
			while (j < straight && rows[j] == in) j++;
			c.fill(x0 + in, y0 + i, x1 - in, y0 + j, argb);
			c.fill(x0 + in, y1 - j, x1 - in, y1 - i, argb);
			i = j;
		}
	}

	/** A one-pixel rounded outline. */
	public static void outline(Canvas c, int x0, int y0, int x1, int y1, int radius, int argb) {
		if ((argb >>> 24) == 0) return;
		int r = Math.min(radius, Math.min((x1 - x0) / 2, (y1 - y0) / 2));
		c.fill(x0 + r, y0, x1 - r, y0 + 1, argb);
		c.fill(x0 + r, y1 - 1, x1 - r, y1, argb);
		c.fill(x0, y0 + r, x0 + 1, y1 - r, argb);
		c.fill(x1 - 1, y0 + r, x1, y1 - r, argb);
		int[] rows = insets(Math.max(0, r));
		for (int i = 0; i < r; i++) {
			int in = rows[i];
			int next = i + 1 < r ? rows[i + 1] : 0;
			int w = Math.max(1, in - next);
			c.fill(x0 + next, y0 + i, x0 + next + w, y0 + i + 1, argb);
			c.fill(x1 - next - w, y0 + i, x1 - next, y0 + i + 1, argb);
			c.fill(x0 + next, y1 - i - 1, x0 + next + w, y1 - i, argb);
			c.fill(x1 - next - w, y1 - i - 1, x1 - next, y1 - i, argb);
		}
	}

	public static void centered(Canvas c, String text, int centerX, int y, int argb) {
		c.text(text, centerX - c.textWidth(text) / 2, y, argb, false);
	}

	/** Text scaled around its top-left corner. */
	public static void scaledText(Canvas c, String text, float x, float y, float scale, int argb, boolean shadow) {
		c.pose().pushMatrix();
		c.pose().translate(x, y);
		c.pose().scale(scale, scale);
		c.text(text, 0, 0, argb, shadow);
		c.pose().popMatrix();
	}

	public static String ellipsize(Canvas c, String text, int maxWidth) {
		if (c.textWidth(text) <= maxWidth) return text;
		String dots = "…";
		int end = text.length();
		while (end > 0 && c.textWidth(text.substring(0, end) + dots) > maxWidth) end--;
		return text.substring(0, end) + dots;
	}

	/** Breaks text into lines no wider than {@code maxWidth}. */
	public static java.util.List<String> wrap(Canvas c, String text, int maxWidth) {
		java.util.List<String> lines = new java.util.ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			String candidate = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && c.textWidth(candidate) > maxWidth) {
				lines.add(line.toString());
				line = new StringBuilder(word);
			} else {
				line = new StringBuilder(candidate);
			}
		}
		if (!line.isEmpty()) lines.add(line.toString());
		return lines;
	}

	public static boolean inside(double x, double y, int x0, int y0, int x1, int y1) {
		return x >= x0 && x < x1 && y >= y0 && y < y1;
	}
}
