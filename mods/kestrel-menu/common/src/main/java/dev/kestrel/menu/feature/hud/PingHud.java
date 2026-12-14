package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.ui.Draw;

/** Your connection delay to the server. */
public final class PingHud extends HudFeature {
	private final Setting.Toggle colourByPing = add(new Setting.Toggle("colour_by_ping", "Green, yellow or red by ping", true));

	public PingHud() {
		super("ping", "Ping", "Shows your connection delay to the server, in milliseconds.", "ping", false, 0.01f, 0.31f);
	}

	private int ms;
	private long pingTick = -1;

	/** Read once per tick: the server only sends it every few seconds anyway. */
	private int ping() {
		long now = dev.kestrel.menu.KestrelMenu.ticks();
		if (now != pingTick) {
			ms = readPing();
			pingTick = now;
		}
		return ms;
	}

	private int readPing() {
		var player = mc().player;
		var connection = mc().getConnection();
		if (player == null || connection == null) return 0;
		var info = connection.getPlayerInfo(player.getUUID());
		return info == null ? 0 : info.getLatency();
	}

	@Override
	public int width(Canvas c) {
		return textBoxWidth(c, "000 ms");
	}

	@Override
	public int height(Canvas c) {
		return 16;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		int ms = ping();
		String shown = wrap(perTick(() -> ms + " ms"));
		box(c, 0, 0, c.textWidth(shown) + 10, 16);
		int color = get(colourByPing) ? (ms < 80 ? 0xFF46C37B : ms < 160 ? 0xFFF2B84B : 0xFFF2555A) : textColor();
		if (get(colourByPing) && get(rainbow)) color = Draw.mix(color, textColor(), 0.5f);
		c.text(shown, 5, 4, color, get(shadow));
	}
}
