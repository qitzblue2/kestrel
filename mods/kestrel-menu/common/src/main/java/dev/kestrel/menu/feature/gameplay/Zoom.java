package dev.kestrel.menu.feature.gameplay;

import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.Setting;

public final class Zoom extends Feature {
	private final Setting.Slider amount = add(new Setting.Slider("amount", "How far to zoom", 4, 2, 12, 0.5, "x"));
	private final Setting.Toggle smooth = add(new Setting.Toggle("smooth", "Smooth zoom", true));
	private final Setting.Toggle scroll = add(new Setting.Toggle("scroll", "Scroll to zoom further", true));
	private final Setting.Toggle cinematic = add(new Setting.Toggle("cinematic", "Smooth camera while zoomed", false));
	private double extra = 1;
	private double current = 1;
	private long lastFrame = System.nanoTime();
	private boolean wasCinematic;
	private boolean zooming;

	public Zoom() {
		super("zoom", "Zoom", "Hold C to look far away, like a spyglass. Change the key in Controls.", Category.GAMEPLAY, "zoom", true);
	}

	public boolean zooming() {
		return enabled() && zooming;
	}

	@Override
	public void tick() {
		boolean down = KestrelMenu.get().zoomKey().isDown() && KestrelMenu.get().platform().currentScreen() == null;
		if (down != zooming) {
			zooming = down;
			if (down) {
				extra = 1;
				wasCinematic = mc().options.smoothCamera;
				if (get(cinematic)) mc().options.smoothCamera = true;
			} else if (get(cinematic)) {
				mc().options.smoothCamera = wasCinematic;
			}
		}
	}

	@Override
	public void onDisable() {
		if (zooming && get(cinematic)) mc().options.smoothCamera = wasCinematic;
		zooming = false;
	}

	/** Called by the mouse mixin; returns true when the scroll was used for zooming. */
	public boolean onScroll(double amount) {
		if (!zooming() || !get(scroll) || amount == 0) return false;
		extra = Math.max(0.5, Math.min(4, extra * (amount > 0 ? 1.25 : 0.8)));
		return true;
	}

	/** What to multiply the field of view by this frame. */
	public double fovMultiplier() {
		double target = zooming() ? 1.0 / (get(amount) * extra) : 1.0;
		long now = System.nanoTime();
		double dt = Math.min(0.1, (now - lastFrame) / 1_000_000_000.0);
		lastFrame = now;
		current = get(smooth) ? current + (target - current) * Math.min(1, dt * 14) : target;
		if (Math.abs(current - target) < 0.0005) current = target;
		return current;
	}
}
