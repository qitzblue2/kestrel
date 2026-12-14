package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;

/** The address of the server you are playing on. */
public final class ServerHud extends HudFeature {
	private final Setting.Toggle singleplayer = add(new Setting.Toggle("singleplayer", "Show in singleplayer", false));

	public ServerHud() {
		super("server", "Server Address", "Shows the address of the server you are playing on.", "server", false, 0.5f, 0.09f);
	}

	private String text() {
		return perTick(() -> {
			var server = mc().getCurrentServer();
			if (server != null && !mc().isLocalServer()) return server.ip;
			if (mc().player == null) return "play.example.com";
			return get(singleplayer) ? "Singleplayer" : "";
		});
	}

	@Override
	public int width(Canvas c) {
		String text = text();
		return textBoxWidth(c, text.isEmpty() ? "play.example.com" : text);
	}

	@Override
	public int height(Canvas c) {
		return 16;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		String text = text();
		if (text.isEmpty() && (preview || dev.kestrel.menu.KestrelMenu.get().editingHud())) text = "Singleplayer";
		if (!text.isEmpty()) drawTextBox(c, text);
	}
}
