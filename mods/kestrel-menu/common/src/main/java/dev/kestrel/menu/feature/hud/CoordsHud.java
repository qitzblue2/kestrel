package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.ui.Draw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;

public final class CoordsHud extends HudFeature {
	private final Setting.Toggle showFacing = add(new Setting.Toggle("show_facing", "Show direction", true));

	public CoordsHud() {
		super("coords", "Coordinates", "Shows where you are in the world and which way you face.", "coords", false, 0.01f, 0.14f);
	}

	private String[] lines;
	private long linesTick = -1;

	private String[] lines() {
		long now = dev.kestrel.menu.KestrelMenu.ticks();
		if (lines == null || now != linesTick) {
			lines = makeLines();
			linesTick = now;
		}
		return lines;
	}

	private String[] makeLines() {
		LocalPlayer player = mc().player;
		if (player == null) return new String[] {"X 120  Y 64  Z -42", "Facing North"};
		String position = "X " + player.getBlockX() + "  Y " + player.getBlockY() + "  Z " + player.getBlockZ();
		Direction facing = player.getDirection();
		String name = switch (facing) {
			case NORTH -> "North (-Z)";
			case SOUTH -> "South (+Z)";
			case EAST -> "East (+X)";
			case WEST -> "West (-X)";
			default -> facing.getName();
		};
		return new String[] {position, "Facing " + name};
	}

	@Override
	public int width(Canvas c) {
		return Math.max(c.textWidth("X -29999999  Y 320  Z -29999999"), c.textWidth("Facing South (+Z)")) + 10;
	}

	@Override
	public int height(Canvas c) {
		return get(showFacing) ? 26 : 16;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		String[] lines = lines();
		int rows = get(showFacing) ? 2 : 1;
		int w = 0;
		for (int i = 0; i < rows; i++) w = Math.max(w, c.textWidth(lines[i]));
		box(c, 0, 0, w + 10, rows == 2 ? 26 : 16);
		for (int i = 0; i < rows; i++) c.text(lines[i], 5, 4 + i * 10, textColor(i * 0.1f), get(shadow));
	}
}
