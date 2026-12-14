package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import java.util.List;
import java.util.Locale;

/** How fast you are moving across the ground. */
public final class SpeedHud extends HudFeature {
	private final Setting.Choice unit = add(new Setting.Choice("unit", "Unit", "Blocks per second", List.of("Blocks per second", "km/h")));
	private double speed;

	public SpeedHud() {
		super("speed", "Speed", "Shows how fast you are moving.", "speed", false, 0.01f, 0.25f);
	}

	@Override
	public void tick() {
		var player = mc().player;
		if (player == null) return;
		double now = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo) * 20;
		speed = speed * 0.5 + now * 0.5;
	}

	private String text() {
		return perTick(this::format);
	}

	private String format() {
		boolean kmh = get(unit).equals("km/h");
		return String.format(Locale.ROOT, kmh ? "%.1f km/h" : "%.2f b/s", kmh ? speed * 3.6 : speed);
	}

	@Override
	public int width(Canvas c) {
		return textBoxWidth(c, get(unit).equals("km/h") ? "00.0 km/h" : "00.00 b/s");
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
