package dev.kestrel.menu.feature.gameplay;

import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.Setting;

/** Raises brightness past the normal maximum. A mixin reads {@link #gamma()} where the game reads its brightness option. */
public final class Fullbright extends Feature {
	private final Setting.Slider level = add(new Setting.Slider("level", "Brightness", 100, 20, 100, 5, "%"));

	public Fullbright() {
		super("fullbright", "Fullbright", "See clearly in caves and at night without torches.", Category.VISUAL, "fullbright", false);
	}

	/** The brightness to use instead of the option; 1 is the normal maximum. */
	public double gamma() {
		return 1 + get(level) / 100.0 * 14;
	}
}
