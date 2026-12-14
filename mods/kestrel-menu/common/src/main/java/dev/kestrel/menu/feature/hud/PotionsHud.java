package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;

/** Lists active potion effects with how long each has left. */
public final class PotionsHud extends HudFeature {
	private record Line(String name, String time, int color) {}

	private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
	private final Setting.Toggle dots = add(new Setting.Toggle("dots", "Coloured dots", true));
	private final Setting.Toggle hideBeacon = add(new Setting.Toggle("hide_beacon", "Hide beacon effects", false));
	private final Setting.Toggle effectColours = add(new Setting.Toggle("effect_colours", "Names in the effect's colour", false));

	public PotionsHud() {
		super("potions", "Potion Effects", "Shows your potion effects and how long they last.", "potions", false, 0.99f, 0.2f);
	}

	private static String time(MobEffectInstance effect) {
		if (effect.isInfiniteDuration()) return "**:**";
		int seconds = effect.getDuration() / 20;
		return seconds / 60 + ":" + String.format("%02d", seconds % 60);
	}

	private List<Line> lines() {
		return perTick(this::collect);
	}

	private List<Line> collect() {
		List<Line> lines = new ArrayList<>();
		LocalPlayer player = mc().player;
		if (player != null) {
			for (MobEffectInstance effect : player.getActiveEffects()) {
				if (get(hideBeacon) && effect.isAmbient()) continue;
				int level = effect.getAmplifier() + 1;
				String name = effect.getEffect().value().getDisplayName().getString();
				if (level > 1) name += " " + (level < ROMAN.length ? ROMAN[level] : String.valueOf(level));
				lines.add(new Line(name, time(effect), 0xFF000000 | effect.getEffect().value().getColor()));
			}
		}
		if (lines.isEmpty() && (player == null || KestrelMenu.get().editingHud())) {
			lines.add(new Line("Speed II", "1:30", 0xFF33EBFF));
			lines.add(new Line("Night Vision", "4:59", 0xFFC2FF66));
		}
		return lines;
	}

	@Override
	public int width(Canvas c) {
		int widest = 40;
		for (Line line : lines()) widest = Math.max(widest, c.textWidth(line.name + "  " + line.time));
		return widest + 10 + (get(dots) ? 8 : 0);
	}

	@Override
	public int height(Canvas c) {
		return Math.max(1, lines().size()) * 11 + 5;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		List<Line> lines = lines();
		if (lines.isEmpty()) return;
		int w = width(c);
		box(c, 0, 0, w, height(c));
		for (int i = 0; i < lines.size(); i++) {
			Line line = lines.get(i);
			int y = 4 + i * 11;
			int x = 5;
			if (get(dots)) {
				c.fill(x, y + 1, x + 5, y + 6, line.color);
				x += 8;
			}
			c.text(line.name, x, y, get(effectColours) ? line.color : textColor(i * 0.1f), get(shadow));
			c.text(line.time, w - 5 - c.textWidth(line.time), y, textColor(i * 0.1f + 0.05f), get(shadow));
		}
	}
}
