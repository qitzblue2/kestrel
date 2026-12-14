package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;

/** Hits in a row without being hit back. */
public final class ComboHud extends HudFeature {
	private final Setting.Toggle hideZero = add(new Setting.Toggle("hide_zero", "Hide with no combo", true));
	private int combo;
	private long lastHit;
	private int lastHurt;

	public ComboHud() {
		super("combo", "Combo", "Counts your hits in a row. Resets when you are hit or stop hitting for a few seconds.", "combo", false, 0.99f, 0.45f);
	}

	/** Called when you hit another living thing. */
	public void hit() {
		long now = System.currentTimeMillis();
		combo = now - lastHit > 3000 ? 1 : combo + 1;
		lastHit = now;
	}

	@Override
	public void tick() {
		var player = mc().player;
		if (player == null) return;
		if (player.hurtTime > lastHurt) combo = 0;
		lastHurt = player.hurtTime;
		if (System.currentTimeMillis() - lastHit > 3000) combo = 0;
	}

	private String text(boolean preview) {
		if (preview) return "Combo 3";
		return combo == 0 && get(hideZero) ? "" : "Combo " + combo;
	}

	@Override
	public int width(Canvas c) {
		return textBoxWidth(c, "Combo 00");
	}

	@Override
	public int height(Canvas c) {
		return 16;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		String text = text(preview || mc().player == null || dev.kestrel.menu.KestrelMenu.get().editingHud());
		if (!text.isEmpty()) drawTextBox(c, text);
	}
}
