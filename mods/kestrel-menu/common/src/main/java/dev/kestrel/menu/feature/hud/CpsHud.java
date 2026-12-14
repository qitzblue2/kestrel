package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;

public final class CpsHud extends HudFeature {
	private final Setting.Toggle showRight = add(new Setting.Toggle("show_right", "Show right clicks", true));

	public CpsHud() {
		super("cps", "CPS", "Shows how many times you click each second.", "cps", false, 0.01f, 0.08f);
	}

	private String label() {
		return get(showRight) ? Clicks.left() + " | " + Clicks.right() + " CPS" : Clicks.left() + " CPS";
	}

	@Override
	public int width(Canvas c) {
		return textBoxWidth(c, get(showRight) ? "20 | 20 CPS" : "20 CPS");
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
