package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import java.util.List;

/** How much of its memory the game is using. */
public final class MemoryHud extends HudFeature {
	private final Setting.Choice display = add(new Setting.Choice("display", "Show as", "Percent", List.of("Percent", "Megabytes", "Both")));

	public MemoryHud() {
		super("memory", "Memory", "Shows how much memory (RAM) the game is using.", "memory", false, 0.01f, 0.37f);
	}

	private String text() {
		return perTick(this::measure);
	}

	private String measure() {
		Runtime runtime = Runtime.getRuntime();
		long used = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
		long max = runtime.maxMemory() / (1024 * 1024);
		long percent = max == 0 ? 0 : used * 100 / max;
		return switch (get(display)) {
			case "Megabytes" -> used + " / " + max + " MB";
			case "Both" -> percent + "% (" + used + " MB)";
			default -> "RAM " + percent + "%";
		};
	}

	@Override
	public int width(Canvas c) {
		return textBoxWidth(c, text());
	}

	@Override
	public int height(Canvas c) {
		return 16;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		drawTextBox(c, text());
	}
}
