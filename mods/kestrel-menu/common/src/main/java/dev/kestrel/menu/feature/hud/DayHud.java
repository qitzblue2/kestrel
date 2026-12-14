package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;

/** Which in-game day it is, and optionally the in-game time. */
public final class DayHud extends HudFeature {
	private final Setting.Toggle time = add(new Setting.Toggle("time", "Show the in-game time", true));

	public DayHud() {
		super("day", "Day Counter", "Shows which day it is in your world, and the time of day.", "day", false, 0.01f, 0.49f);
	}

	private String text() {
		return wrap(perTick(this::make));
	}

	private String make() {
		var level = mc().level;
		long ticks = level == null ? 6000 : dev.kestrel.menu.KestrelMenu.get().platform().dayTime(level);
		long day = ticks / 24000 + 1;
		if (!get(time)) return "Day " + day;
		// Day 0 starts at 6:00 in the morning.
		long inDay = (ticks + 6000) % 24000;
		int hours = (int) (inDay / 1000);
		int minutes = (int) (inDay % 1000 * 60 / 1000);
		return String.format("Day %d · %02d:%02d", day, hours, minutes);
	}

	@Override
	public int width(Canvas c) {
		return c.textWidth(text()) + 10;
	}

	@Override
	public int height(Canvas c) {
		return 16;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		String shown = text();
		box(c, 0, 0, c.textWidth(shown) + 10, 16);
		c.text(shown, 5, 4, textColor(), get(shadow));
	}
}
