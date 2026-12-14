package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.ui.Draw;
import java.util.List;
import net.minecraft.world.level.LightLayer;

/** The light level where you stand, so you can see where monsters can spawn. */
public final class LightHud extends HudFeature {
	private final Setting.Choice show = add(new Setting.Choice("show", "Show", "Block light", List.of("Block light", "Block and sky")));
	private final Setting.Toggle warn = add(new Setting.Toggle("warn", "Red where monsters can spawn", true));

	public LightHud() {
		super("light", "Light Level", "Shows the light level where you stand. Monsters can spawn where block light is 0.", "light", false, 0.99f, 0.61f);
	}

	private record Light(int block, int sky) {}

	private Light light() {
		return perTick(() -> {
			var player = mc().player;
			var level = mc().level;
			if (player == null || level == null) return new Light(7, 15);
			var pos = player.blockPosition();
			return new Light(level.getBrightness(LightLayer.BLOCK, pos), level.getBrightness(LightLayer.SKY, pos));
		});
	}

	private String text(Light light) {
		return get(show).equals("Block and sky") ? "Light " + light.block() + " · Sky " + light.sky() : "Light " + light.block();
	}

	@Override
	public int width(Canvas c) {
		return textBoxWidth(c, get(show).equals("Block and sky") ? "Light 00 · Sky 00" : "Light 00");
	}

	@Override
	public int height(Canvas c) {
		return 16;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		Light light = light();
		String shown = wrap(text(light));
		box(c, 0, 0, c.textWidth(shown) + 10, 16);
		int color = get(warn) && light.block() == 0 ? Draw.mix(0xFFF2555A, textColor(), 0.15f) : textColor();
		c.text(shown, 5, 4, color, get(shadow));
	}
}
