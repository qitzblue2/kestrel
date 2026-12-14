package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;

/** How long you have been in this world or on this server. */
public final class SessionHud extends HudFeature {
	private final Setting.Toggle seconds = add(new Setting.Toggle("seconds", "Show seconds", false));

	public SessionHud() {
		super("session", "Session Time", "Shows how long you have been playing in this world or on this server.", "session", false, 0.99f, 0.69f);
	}

	/** Formats a length of time like 1h 05m, or 4m 09s with seconds on. */
	public static String format(long millis, boolean withSeconds) {
		long total = Math.max(0, millis / 1000);
		long h = total / 3600;
		long m = total / 60 % 60;
		long s = total % 60;
		if (withSeconds) return h > 0 ? String.format(java.util.Locale.ROOT, "%dh %02dm %02ds", h, m, s) : String.format(java.util.Locale.ROOT, "%dm %02ds", m, s);
		return h > 0 ? String.format(java.util.Locale.ROOT, "%dh %02dm", h, m) : m + "m";
	}

	private String text() {
		return perTick(() -> "Played " + format(System.currentTimeMillis() - dev.kestrel.menu.KestrelMenu.get().joinedAt(), get(seconds)));
	}

	@Override
	public int width(Canvas c) {
		return textBoxWidth(c, get(seconds) ? "Played 0h 00m 00s" : "Played 0h 00m");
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
