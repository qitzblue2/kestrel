package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.platform.Canvas;

/** How many players are on the server. */
public final class PlayersHud extends HudFeature {
	public PlayersHud() {
		super("players", "Players Online", "Shows how many players are on the server or in the world.", "players", false, 0.5f, 0.15f);
	}

	private String text() {
		return perTick(() -> {
			var connection = mc().getConnection();
			int count = connection == null ? 4 : connection.getOnlinePlayers().size();
			return count + (count == 1 ? " player" : " players");
		});
	}

	@Override
	public int width(Canvas c) {
		return textBoxWidth(c, "000 players");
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
