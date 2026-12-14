package dev.kestrel.menu.ui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.gameplay.TitleScreenFeature;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.platform.ScreenLogic;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared parts of Kestrel's full-screen pages (start, worlds, servers): drawing at a steady scale,
 * click areas, entrance animation, buttons, text boxes and a scrolling list.
 */
public abstract class ScreenKit implements ScreenLogic {
	protected record Hit(int x0, int y0, int x1, int y1, Runnable action) {}

	/** A one-line text box. */
	protected static final class Field {
		public String text = "";
		public final String placeholder;
		public final int max;

		public Field(String placeholder, int max) {
			this.placeholder = placeholder;
			this.max = max;
		}
	}

	protected final KestrelMenu menu = KestrelMenu.get();
	protected final Motion motion = new Motion();
	protected final List<Hit> hits = new ArrayList<>();
	protected float elapsed;
	protected double factor = 1;
	protected int vw;
	protected int vh;
	protected int mx;
	protected int my;
	protected Field focus;
	protected float scroll;
	protected float scrollTarget;
	protected int maxScroll;
	private long lastFrame = System.nanoTime();
	private int clipY0 = Integer.MIN_VALUE;
	private int clipY1 = Integer.MAX_VALUE;

	protected TitleScreenFeature screens() {
		return menu.feature(TitleScreenFeature.class);
	}

	@Override
	public final void render(Canvas c, int mouseX, int mouseY, float delta) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - lastFrame) / 1_000_000_000f) * menu.look().motionScale();
		lastFrame = now;
		elapsed += dt;
		motion.frame(dt);
		scroll = Motion.approach(scroll, scrollTarget, dt, 14);
		MenuLogic.ACCENT = menu.look().get(menu.look().accent);
		factor = MenuLogic.factor(c);
		vw = (int) Math.floor(c.width() / factor);
		vh = (int) Math.floor(c.height() / factor);
		mx = (int) Math.floor(mouseX / factor);
		my = (int) Math.floor(mouseY / factor);
		hits.clear();
		c.pose().pushMatrix();
		c.pose().scale((float) factor, (float) factor);
		int dim = (int) Math.round(screens().get(screens().dim) * 2.2);
		if (dim > 0) c.fill(0, 0, vw, vh, Math.min(220, dim) << 24 | 0x0B0B0F);
		draw(c);
		c.pose().popMatrix();
		menu.drawNotice(c);
	}

	protected abstract void draw(Canvas c);

	@Override
	public boolean blurBackground() {
		return screens().get(screens().blur);
	}

	/** 0 to 1 as the screen opens, starting after {@code delay} seconds and lasting {@code length}. */
	protected float fade(float delay, float length) {
		return Motion.easeOut(Math.max(0, Math.min(1, (elapsed - delay) / length)));
	}

	protected boolean hover(int x0, int y0, int x1, int y1) {
		return Draw.inside(mx, my, x0, y0, x1, y1) && my >= clipY0 && my < clipY1;
	}

	protected void hit(int x0, int y0, int x1, int y1, Runnable action) {
		hits.add(new Hit(x0, Math.max(y0, clipY0), x1, Math.min(y1, clipY1), action));
	}

	protected void clip(Canvas c, int x0, int y0, int x1, int y1) {
		clipY0 = y0;
		clipY1 = y1;
		c.scissor(x0, y0, x1, y1);
	}

	protected void unclip(Canvas c) {
		c.endScissor();
		clipY0 = Integer.MIN_VALUE;
		clipY1 = Integer.MAX_VALUE;
	}

	/** The panel colour picked in Kestrel Screens, at the given strength. */
	protected int panel(float alpha) {
		return Draw.alpha(screens().get(screens().panel) | 0xFF000000, alpha);
	}

	protected int radius(int normal) {
		return switch (screens().get(screens().buttons)) {
			case "Simple" -> 2;
			case "Round" -> normal * 3;
			default -> normal;
		};
	}

	/** A button with an icon and label. Returns its right edge. */
	protected int button(Canvas c, String key, int x, int y, int w, int h, String icon, String label, boolean primary, float in, Runnable action) {
		boolean hv = in > 0.9f && hover(x, y, x + w, y + h);
		float t = motion.to("btn" + key, hv);
		int base = primary ? MenuLogic.ACCENT : panel(0.85f);
		int top = primary ? Draw.mix(MenuLogic.ACCENT, 0xFFFFFFFF, 0.18f) : panel(1f) == 0xFF000000 ? 0xFF2A2A33 : Draw.mix(panel(1f), 0xFFFFFFFF, 0.1f);
		Draw.round(c, x, y, x + w, y + h, Math.min(h / 2, radius(6)), Draw.alpha(Draw.mix(base, top, t), in));
		int lw = c.textWidth(label) + (icon == null ? 0 : 15);
		int lx = x + (w - lw) / 2;
		int col = Draw.alpha(primary ? 0xFFFFFFFF : Draw.mix(0xFFD8D8E0, 0xFFFFFFFF, t), in);
		if (icon != null) c.icon(icon, lx, y + (h - 10) / 2, 10, col);
		c.text(label, lx + (icon == null ? 0 : 15), y + (h - 8) / 2, col, false);
		if (in > 0.5f) hit(x, y, x + w, y + h, () -> {
			menu.click();
			action.run();
		});
		return x + w;
	}

	/** A one-line text box. */
	protected void field(Canvas c, Field field, int x, int y, int w) {
		boolean focused = focus == field;
		boolean hv = hover(x, y, x + w, y + 20);
		float t = motion.to("field" + System.identityHashCode(field), focused || hv);
		Draw.round(c, x, y, x + w, y + 20, radius(5), Draw.mix(0xFF101014, 0xFF1C1C22, t));
		if (focused) Draw.outline(c, x, y, x + w, y + 20, radius(5), MenuLogic.ACCENT);
		String shown = field.text.isEmpty() && !focused ? field.placeholder : field.text;
		String clipped = shown;
		while (c.textWidth(clipped) > w - 14 && clipped.length() > 1) clipped = clipped.substring(1);
		c.text(clipped, x + 7, y + 6, field.text.isEmpty() && !focused ? MenuLogic.MUTED : 0xFFFFFFFF, false);
		if (focused && (int) (elapsed * 2) % 2 == 0) c.fill(x + 7 + c.textWidth(clipped), y + 5, x + 8 + c.textWidth(clipped), y + 15, 0xFFFFFFFF);
		hit(x, y, x + w, y + 20, () -> focus = field);
	}

	protected void scrollbar(Canvas c, int x, int y0, int y1) {
		if (maxScroll <= 0) return;
		int h = y1 - y0;
		int bar = Math.max(20, h * h / (h + maxScroll));
		int by = y0 + Math.round((h - bar) * (scroll / maxScroll));
		Draw.round(c, x, by, x + 3, by + bar, 1, 0x60FFFFFF);
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		if (button != 0) return false;
		int vx = (int) Math.floor(x / factor);
		int vy = (int) Math.floor(y / factor);
		Field before = focus;
		focus = null;
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (Draw.inside(vx, vy, hit.x0, hit.y0, hit.x1, hit.y1)) {
				hit.action.run();
				return true;
			}
		}
		if (before != null && focus == null) return true;
		return false;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double amount) {
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget - (float) amount * 30));
		return true;
	}

	@Override
	public boolean keyPressed(int key, int modifiers) {
		if (focus == null) return false;
		if (key == InputConstants.KEY_BACKSPACE && !focus.text.isEmpty()) {
			focus.text = focus.text.substring(0, focus.text.length() - 1);
			return true;
		}
		if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_TAB) {
			focus = null;
			return true;
		}
		if (key == InputConstants.KEY_RETURN) {
			submit(focus);
			return true;
		}
		return key != InputConstants.KEY_ESCAPE;
	}

	/** Enter was pressed in a text box. */
	protected void submit(Field field) {
		focus = null;
	}

	@Override
	public boolean charTyped(int codepoint) {
		if (focus == null || codepoint < 32 || codepoint == 167) return false;
		if (focus.text.length() < focus.max) focus.text += new String(Character.toChars(codepoint));
		return true;
	}
}
