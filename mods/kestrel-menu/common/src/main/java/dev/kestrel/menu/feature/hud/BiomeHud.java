package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.platform.Canvas;
import java.util.Locale;

/** The name of the biome you are standing in. */
public final class BiomeHud extends HudFeature {
	public BiomeHud() {
		super("biome", "Biome", "Shows the name of the biome you are in.", "biome", false, 0.01f, 0.43f);
	}

	private String text() {
		return perTick(this::lookUp);
	}

	private String lookUp() {
		var player = mc().player;
		var level = mc().level;
		if (player == null || level == null) return "Plains";
		return level.getBiome(player.blockPosition()).unwrapKey().map(key -> pretty(key.identifier().getPath())).orElse("Unknown");
	}

	private static String pretty(String path) {
		StringBuilder out = new StringBuilder();
		for (String word : path.split("_")) {
			if (word.isEmpty()) continue;
			if (!out.isEmpty()) out.append(' ');
			out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
		}
		return out.toString();
	}

	@Override
	public int width(Canvas c) {
		return textBoxWidth(c, text());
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
