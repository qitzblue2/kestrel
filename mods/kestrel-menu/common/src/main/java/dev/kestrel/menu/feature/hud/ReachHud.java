package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import java.util.Locale;
import net.minecraft.world.phys.Vec3;

/** How far away your last hit landed, in blocks. */
public final class ReachHud extends HudFeature {
	private final Setting.Slider keep = add(new Setting.Slider("keep", "Hide after (seconds)", 3, 1, 10, 1, "s"));
	private double last = -1;
	private long lastAt;

	public ReachHud() {
		super("reach", "Reach", "Shows how far away your last hit landed, in blocks.", "reach", false, 0.99f, 0.40f);
	}

	/** Called when you hit something, with where the hit landed. */
	public void hit(Vec3 eye, Vec3 at) {
		last = eye.distanceTo(at);
		lastAt = System.currentTimeMillis();
	}

	private String text(boolean preview) {
		boolean fresh = last >= 0 && System.currentTimeMillis() - lastAt < get(keep) * 1000L;
		if (!fresh) return preview || mc().player == null ? "2.87 blocks" : "";
		return String.format(Locale.ROOT, "%.2f blocks", last);
	}

	@Override
	public int width(Canvas c) {
		return textBoxWidth(c, "0.00 blocks");
	}

	@Override
	public int height(Canvas c) {
		return 16;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		String text = text(preview || dev.kestrel.menu.KestrelMenu.get().editingHud());
		if (!text.isEmpty()) drawTextBox(c, text);
	}
}
