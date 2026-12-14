package dev.kestrel.menu.feature.gameplay;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.ui.Draw;
import java.util.List;

/** Draws your own crosshair instead of the normal one. */
public final class Crosshair extends Feature {
	private final Setting.Choice style = add(new Setting.Choice("style", "Shape", "Cross", List.of("Cross", "Cross + dot", "Dot", "Circle", "Circle + dot", "T shape", "Square", "Custom")));
	private final Setting.Color color = add(new Setting.Color("color", "Colour", 0xFFFFFFFF));
	private final Setting.Slider size = add(new Setting.Slider("size", "Size", 5, 2, 12, 1, ""));
	private final Setting.Slider thickness = add(new Setting.Slider("thickness", "Thickness", 1, 1, 3, 1, ""));
	private final Setting.Slider gap = add(new Setting.Slider("gap", "Gap in the middle", 2, 0, 6, 1, ""));
	private final Setting.Toggle outline = add(new Setting.Toggle("outline", "Dark outline", true));
	private final Setting.Slider opacity = add(new Setting.Slider("opacity", "See-through", 0, 0, 80, 10, "%"));
	private final Setting.Toggle thirdPerson = add(new Setting.Toggle("third_person", "Show in third person", false));
	private final Setting.Toggle mirror = add(new Setting.Toggle("mirror", "Mirror when drawing (Custom)", true));

	/** Width and height of the Custom drawing grid. */
	public static final int GRID = 15;
	private static final String PIXELS = "pixels";

	public Crosshair() {
		super("crosshair", "Crosshair", "Pick your own crosshair shape, size and colour.", Category.VISUAL, "crosshair", false);
	}

	/** Draws the crosshair at the centre of the screen. Returns false when the normal one should show. */
	public boolean draw(Canvas c) {
		if (!enabled()) return false;
		if (!mc().options.getCameraType().isFirstPerson() && !get(thirdPerson)) return true;
		drawAt(c, c.width() / 2, c.height() / 2, 1);
		return true;
	}

	/** Draws the crosshair centred on {@code cx, cy}, {@code zoom} times bigger (for previews). */
	public void drawAt(Canvas c, int cx, int cy, int zoom) {
		int s = get(size).intValue();
		int t = get(thickness).intValue();
		int g = get(gap).intValue();
		float alpha = 1 - get(opacity).floatValue() / 100f;
		int col = Draw.alpha(get(color), alpha);
		String shape = get(style);
		c.pose().pushMatrix();
		c.pose().translate(cx, cy);
		c.pose().scale(zoom, zoom);
		if (shape.equals("Custom")) {
			if (get(outline)) custom(c, t, Draw.alpha(0xC0000000, alpha), 1);
			custom(c, t, col, 0);
		} else {
			if (get(outline)) shape(c, shape, 0, 0, s, t, g, Draw.alpha(0xC0000000, alpha), 1);
			shape(c, shape, 0, 0, s, t, g, col, 0);
		}
		c.pose().popMatrix();
	}

	private void custom(Canvas c, int cell, int col, int grow) {
		int half = GRID / 2;
		for (int y = 0; y < GRID; y++) {
			for (int x = 0; x < GRID; x++) {
				if (!pixel(x, y)) continue;
				int px = (x - half) * cell - cell / 2;
				int py = (y - half) * cell - cell / 2;
				c.fill(px - grow, py - grow, px + cell + grow, py + cell + grow, col);
			}
		}
	}

	// ---------------------------------------------------------------- the Custom drawing

	private String pixels() {
		JsonElement value = state().values.get(PIXELS);
		String text = value != null && value.isJsonPrimitive() ? value.getAsString() : "";
		if (text.length() != GRID * GRID) return defaultPixels();
		return text;
	}

	private static String defaultPixels() {
		StringBuilder out = new StringBuilder();
		int half = GRID / 2;
		for (int y = 0; y < GRID; y++) {
			for (int x = 0; x < GRID; x++) {
				boolean on = (x == half && Math.abs(y - half) >= 2 && Math.abs(y - half) <= 5)
					|| (y == half && Math.abs(x - half) >= 2 && Math.abs(x - half) <= 5);
				out.append(on ? '1' : '0');
			}
		}
		return out.toString();
	}

	public boolean pixel(int x, int y) {
		if (x < 0 || y < 0 || x >= GRID || y >= GRID) return false;
		return pixels().charAt(y * GRID + x) == '1';
	}

	/** Sets one cell, and its mirror images when mirroring is on. */
	public void paint(int x, int y, boolean on) {
		char[] cells = pixels().toCharArray();
		int last = GRID - 1;
		int[][] spots = get(mirror)
			? new int[][] {{x, y}, {last - x, y}, {x, last - y}, {last - x, last - y}}
			: new int[][] {{x, y}};
		for (int[] spot : spots) {
			if (spot[0] >= 0 && spot[1] >= 0 && spot[0] < GRID && spot[1] < GRID) cells[spot[1] * GRID + spot[0]] = on ? '1' : '0';
		}
		state().values.put(PIXELS, new JsonPrimitive(new String(cells)));
		dev.kestrel.menu.KestrelMenu.get().saveSoon();
	}

	public void clearDrawing() {
		state().values.put(PIXELS, new JsonPrimitive("0".repeat(GRID * GRID)));
		dev.kestrel.menu.KestrelMenu.get().saveSoon();
	}

	/** Fills the grid with the plus shape it starts with. */
	public void resetDrawing() {
		state().values.remove(PIXELS);
		dev.kestrel.menu.KestrelMenu.get().saveSoon();
	}

	public boolean custom() {
		return get(style).equals("Custom");
	}

	/** Switches to the Custom shape. */
	public void useCustom() {
		set(style, "Custom");
	}

	private static void shape(Canvas c, String shape, int cx, int cy, int s, int t, int g, int col, int grow) {
		int half = t / 2;
		if (shape.startsWith("Cross")) {
			c.fill(cx - g - s - grow, cy - half - grow, cx - g + grow, cy - half + t + grow, col);
			c.fill(cx + g + (t % 2) - grow, cy - half - grow, cx + g + (t % 2) + s + grow, cy - half + t + grow, col);
			c.fill(cx - half - grow, cy - g - s - grow, cx - half + t + grow, cy - g + grow, col);
			c.fill(cx - half - grow, cy + g + (t % 2) - grow, cx - half + t + grow, cy + g + (t % 2) + s + grow, col);
		}
		if (shape.startsWith("Circle")) {
			int r = s + g;
			for (int i = -grow; i < t + grow; i++) {
				int rr = r + i;
				if (rr > 0) Draw.outline(c, cx - rr, cy - rr, cx + rr + 1, cy + rr + 1, rr, col);
			}
		}
		if (shape.equals("T shape")) {
			c.fill(cx - g - s - grow, cy - half - grow, cx - g + grow, cy - half + t + grow, col);
			c.fill(cx + g + (t % 2) - grow, cy - half - grow, cx + g + (t % 2) + s + grow, cy - half + t + grow, col);
			c.fill(cx - half - grow, cy + g + (t % 2) - grow, cx - half + t + grow, cy + g + (t % 2) + s + grow, col);
		}
		if (shape.equals("Square")) {
			int r = s + g;
			for (int i = -grow; i < t + grow; i++) {
				int rr = r + i;
				c.fill(cx - rr, cy - rr, cx + rr + 1, cy - rr + 1, col);
				c.fill(cx - rr, cy + rr, cx + rr + 1, cy + rr + 1, col);
				c.fill(cx - rr, cy - rr, cx - rr + 1, cy + rr + 1, col);
				c.fill(cx + rr, cy - rr, cx + rr + 1, cy + rr + 1, col);
			}
		}
		if (shape.equals("Dot") || shape.endsWith("+ dot")) {
			int d = Math.max(1, t);
			c.fill(cx - d / 2 - grow, cy - d / 2 - grow, cx - d / 2 + d + grow, cy - d / 2 + d + grow, col);
		}
	}
}
