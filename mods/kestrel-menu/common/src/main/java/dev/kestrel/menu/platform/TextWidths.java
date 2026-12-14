package dev.kestrel.menu.platform;

import java.util.HashMap;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * Remembers how wide strings are, so the HUD does not measure the same text again every frame. Forgotten
 * every second, so a resource pack that changes the font is picked up straight away.
 */
public final class TextWidths {
	private static final Map<String, Integer> WIDTHS = new HashMap<>();
	private static long clearAt;

	private TextWidths() {}

	public static int get(String text, ToIntFunction<String> measure) {
		long now = System.nanoTime();
		if (now - clearAt > 1_000_000_000L || WIDTHS.size() > 512) {
			WIDTHS.clear();
			clearAt = now;
		}
		Integer width = WIDTHS.get(text);
		if (width == null) {
			width = measure.applyAsInt(text);
			WIDTHS.put(text, width);
		}
		return width;
	}
}
