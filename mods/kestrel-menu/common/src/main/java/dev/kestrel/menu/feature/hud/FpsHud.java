package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.platform.Canvas;

public final class FpsHud extends HudFeature {
	public FpsHud() {
		super("fps", "FPS", "Shows how many frames per second the game draws.", "fps", true, 0.01f, 0.02f);
	}

	private int shownFps = -1;
	private String label;

	private String label() {
		int fps = mc().getFps();
		if (fps != shownFps || label == null) {
			shownFps = fps;
			label = fps + " FPS";
		}
		return label;
	}

	@Override
	public int width(Canvas c) {
		return textBoxWidth(c, "9999 FPS");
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
