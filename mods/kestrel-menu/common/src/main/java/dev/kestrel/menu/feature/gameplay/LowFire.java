package dev.kestrel.menu.feature.gameplay;

import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.Setting;

public final class LowFire extends Feature {
	private final Setting.Slider height = add(new Setting.Slider("height", "How much lower", 30, 10, 50, 5, "%"));

	public LowFire() {
		super("low_fire", "Low Fire", "Moves the fire on your screen down so you can see while burning.", Category.VISUAL, "low_fire", false);
	}

	/** How far to move the fire overlay down, in the overlay's own units. */
	public float offset() {
		return (float) (get(height) / 100.0);
	}
}
