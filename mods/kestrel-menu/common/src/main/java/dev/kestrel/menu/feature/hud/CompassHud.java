package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.ui.Draw;

/** A strip that shows which way you are facing, like a compass in a flight game. */
public final class CompassHud extends HudFeature {
	private static final String[] MARKS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
	private final Setting.Toggle degrees = add(new Setting.Toggle("degrees", "Show degrees", true));
	private final Setting.Slider span = add(new Setting.Slider("span", "Width", 140, 90, 240, 10, "px"));
	private final Setting.Color northColor = add(new Setting.Color("north_color", "North colour", 0xFFF2555A));

	public CompassHud() {
		super("compass", "Compass", "A strip at the top that shows which way you are facing.", "compass", false, 0.5f, 0.02f);
	}

	/** Facing in degrees: 0 is south, 90 west, 180 north, 270 east, as Minecraft counts. */
	private float yaw() {
		var player = mc().player;
		if (player == null) return 180;
		float yaw = player.getYRot() % 360;
		return yaw < 0 ? yaw + 360 : yaw;
	}

	@Override
	public int width(Canvas c) {
		return get(span).intValue();
	}

	@Override
	public int height(Canvas c) {
		return get(degrees) ? 26 : 16;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		int w = width(c);
		box(c, 0, 0, w, height(c));
		float yaw = yaw();
		// 90 degrees of view across the strip.
		float pixelsPerDegree = w / 90f;
		int mid = w / 2;
		c.scissor(0, 0, w, 16);
		for (int i = 0; i < MARKS.length; i++) {
			float at = i * 45f;
			float delta = ((at - yaw + 540) % 360) - 180;
			float x = mid + delta * pixelsPerDegree;
			if (x < -10 || x > w + 10) continue;
			String mark = MARKS[i];
			int color = mark.equals("N") ? get(northColor) : (mark.length() == 1 ? textColor() : Draw.alpha(textColor(), 0.6f));
			float fade = 1f - Math.min(1f, Math.abs(x - mid) / (w / 2f)) * 0.7f;
			c.text(mark, Math.round(x - c.textWidth(mark) / 2f), 4, Draw.alpha(color, fade), get(shadow));
		}
		for (int tick = 0; tick < 360; tick += 15) {
			if (tick % 45 == 0) continue;
			float delta = ((tick - yaw + 540) % 360) - 180;
			int x = Math.round(mid + delta * pixelsPerDegree);
			if (x >= 2 && x <= w - 2) c.fill(x, 6, x + 1, 10, Draw.alpha(textColor(), 0.35f));
		}
		c.endScissor();
		c.fill(mid, 13, mid + 1, 16, textColor());
		if (get(degrees)) {
			// Degrees as a compass reads them: 0 north, 90 east.
			int bearing = Math.round((yaw + 180) % 360);
			String text = bearing + "°";
			c.text(text, mid - c.textWidth(text) / 2, 16, Draw.alpha(textColor(), 0.8f), get(shadow));
		}
	}
}
