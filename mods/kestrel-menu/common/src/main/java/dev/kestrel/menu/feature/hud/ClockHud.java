package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public final class ClockHud extends HudFeature {
	private static final DateTimeFormatter H24 = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
	private static final DateTimeFormatter H12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ROOT);
	private final Setting.Choice format = add(new Setting.Choice("format", "Clock style", "24 hour", List.of("24 hour", "12 hour")));

	public ClockHud() {
		super("clock", "Clock", "Shows the time on your computer.", "clock", false, 0.99f, 0.02f);
	}

	private String label() {
		return perTick(() -> LocalTime.now().format(get(format).equals("12 hour") ? H12 : H24));
	}

	@Override
	public int width(Canvas c) {
		return textBoxWidth(c, get(format).equals("12 hour") ? "12:59 PM" : "23:59");
	}

	@Override
	public int height(Canvas c) {
		return 16;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		drawTextBox(c, label());
	}
}
