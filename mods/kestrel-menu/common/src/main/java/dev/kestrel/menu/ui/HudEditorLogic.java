package dev.kestrel.menu.ui;

import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.hud.HudFeature;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.platform.ScreenLogic;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;

/** Drag HUD items around the real game screen, scroll to resize them. */
public final class HudEditorLogic implements ScreenLogic {
	private static final int SNAP = 5;
	private static final int MARGIN = 2;

	private record Button(int x0, int y0, int x1, int y1, Runnable action) {}

	private final KestrelMenu menu = KestrelMenu.get();
	private final @Nullable Screen returnTo;
	private final @Nullable HudFeature focus;
	private final Motion motion = new Motion();
	private final List<Button> buttons = new ArrayList<>();
	private long lastFrame = System.nanoTime();
	private float open;
	private long started = System.currentTimeMillis();

	private HudFeature dragging;
	private double offsetX;
	private double offsetY;
	private Integer guideX;
	private Integer guideY;
	private int width;
	private int height;
	private int mouseX;
	private int mouseY;

	public HudEditorLogic(@Nullable Screen returnTo, @Nullable HudFeature focus) {
		this.returnTo = returnTo;
		this.focus = focus;
		if (focus != null && !focus.enabled()) focus.setEnabled(true);
	}

	private List<HudFeature> huds() {
		List<HudFeature> list = new ArrayList<>();
		for (Feature feature : menu.features()) {
			if (feature instanceof HudFeature hud && hud.enabled()) list.add(hud);
		}
		return list;
	}

	private int w(Canvas c, HudFeature hud) {
		return Math.round(hud.width(c) * hud.scale());
	}

	private int h(Canvas c, HudFeature hud) {
		return Math.round(hud.height(c) * hud.scale());
	}

	private HudFeature under(Canvas c, double x, double y) {
		List<HudFeature> list = huds();
		for (int i = list.size() - 1; i >= 0; i--) {
			HudFeature hud = list.get(i);
			int hx = hud.screenX(c);
			int hy = hud.screenY(c);
			if (Draw.inside(x, y, hx - 2, hy - 2, hx + w(c, hud) + 2, hy + h(c, hud) + 2)) return hud;
		}
		return null;
	}

	private Canvas last;
	private float tipFade = 1;
	private float lastDt;
	private boolean moved;

	@Override
	public void render(Canvas c, int mx, int my, float delta) {
		last = c;
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - lastFrame) / 1_000_000_000f) * menu.look().motionScale();
		MenuLogic.ACCENT = menu.look().get(menu.look().accent);
		lastFrame = now;
		lastDt = dt;
		motion.frame(dt);
		open = Motion.approach(open, 1, dt, 9);
		float a = Motion.easeOut(open);
		width = c.width();
		height = c.height();
		mouseX = mx;
		mouseY = my;
		buttons.clear();

		c.fill(0, 0, width, height, Draw.alpha(0x60000000, a));
		c.fill(width / 2, 0, width / 2 + 1, height, Draw.alpha(0x18FFFFFF, a));
		c.fill(0, height / 2, width, height / 2 + 1, Draw.alpha(0x18FFFFFF, a));

		HudFeature hovered = dragging != null ? dragging : under(c, mx, my);
		boolean pulse = focus != null && System.currentTimeMillis() - started < 2400;
		for (HudFeature hud : huds()) {
			int x = hud.screenX(c);
			int y = hud.screenY(c);
			int hw = w(c, hud);
			int hh = h(c, hud);
			boolean lit = hud == hovered || (pulse && hud == focus && (System.currentTimeMillis() / 400) % 2 == 0);
			float t = motion.to(hud.id, lit);
			Draw.round(c, x - 2, y - 2, x + hw + 2, y + hh + 2, 3, Draw.alpha(0x20FFFFFF, (0.4f + 0.6f * t) * a));
			Draw.outline(c, x - 2, y - 2, x + hw + 2, y + hh + 2, 3, Draw.alpha(Draw.mix(0x60FFFFFF, MenuLogic.ACCENT, t), a));
			hud.render(c, true);
			if (hud == hovered) {
				String label = hud.name + "  " + Math.round(hud.scale() * 100) + "%";
				int lw = c.textWidth(label) + 8;
				int ly = y - 16 >= 0 ? y - 16 : y + hh + 4;
				int lx = Math.max(0, Math.min(width - lw, x));
				Draw.round(c, lx, ly, lx + lw, ly + 12, 3, MenuLogic.ACCENT);
				c.text(label, lx + 4, ly + 2, 0xFFFFFFFF, false);
			}
		}
		if (dragging != null) {
			if (guideX != null) c.fill(guideX, 0, guideX + 1, height, MenuLogic.ACCENT);
			if (guideY != null) c.fill(0, guideY, width, guideY + 1, MenuLogic.ACCENT);
		}

		toolbar(c, a);
		if (huds().isEmpty()) {
			String line1 = "Nothing to move yet!";
			String line2 = "Go back and switch on a HUD feature, like FPS.";
			Draw.round(c, width / 2 - 130, height / 2 - 22, width / 2 + 130, height / 2 + 22, 8, Draw.alpha(MenuLogic.PANEL, a));
			Draw.centered(c, line1, width / 2, height / 2 - 12, Draw.alpha(MenuLogic.TEXT, a));
			Draw.centered(c, line2, width / 2, height / 2 + 4, Draw.alpha(MenuLogic.MUTED, a));
		}
	}

	private void toolbar(Canvas c, float a) {
		int doneW = c.textWidth("Done") + 20;
		int resetW = c.textWidth("Reset all") + 20;
		int total = resetW + doneW + 12;
		int x = (width - total) / 2;
		// Sit at the top unless a HUD item is there; then just above the crosshair.
		int y = 6;
		for (HudFeature hud : huds()) {
			int hx = hud.screenX(c);
			int hy = hud.screenY(c);
			if (hx < x + total + 4 && hx + w(c, hud) > x - 4 && hy < y + 26 && hy + h(c, hud) > y - 4) {
				y = height / 2 - 44;
				break;
			}
		}
		Draw.round(c, x, y, x + total, y + 24, 8, Draw.alpha(MenuLogic.PANEL, a));
		Draw.outline(c, x, y, x + total, y + 24, 8, Draw.alpha(MenuLogic.LINE, a));
		button(c, x + 4, y + 4, resetW, "Reset all", false, a, () -> {
			for (HudFeature hud : huds()) hud.resetPosition();
			menu.saveSoon();
			menu.click();
		});
		button(c, x + 8 + resetW, y + 4, doneW, "Done", true, a, this::done);

		// A short how-to under the crosshair that fades away once the player has the idea.
		tipFade = Motion.approach(tipFade, moved || System.currentTimeMillis() - started > 6000 ? 0 : 1, lastDt, 4);
		if (tipFade > 0.01f && !huds().isEmpty()) {
			String tip = "Drag to move  -  Scroll to resize  -  Right-click to reset";
			int tw = c.textWidth(tip) + 16;
			int tx = (width - tw) / 2;
			int ty = height / 2 + 18;
			Draw.round(c, tx, ty, tx + tw, ty + 16, 8, Draw.alpha(MenuLogic.PANEL, a * tipFade));
			c.text(tip, tx + 8, ty + 4, Draw.alpha(MenuLogic.TEXT, a * tipFade), false);
		}
	}

	private void button(Canvas c, int x, int y, int w, String label, boolean primary, float a, Runnable action) {
		boolean h = dragging == null && Draw.inside(mouseX, mouseY, x, y, x + w, y + 16);
		float t = motion.to("btn" + label, h);
		int base = primary ? MenuLogic.ACCENT : MenuLogic.SURFACE_HI;
		Draw.round(c, x, y, x + w, y + 16, 5, Draw.alpha(Draw.mix(base, 0xFFFFFFFF, 0.12f * t), a));
		Draw.centered(c, label, x + w / 2, y + 4, Draw.alpha(0xFFFFFFFF, a));
		buttons.add(new Button(x, y, x + w, y + 16, action));
	}

	private void done() {
		menu.click();
		menu.save();
		menu.platform().setScreen(returnTo);
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		for (Button b : buttons) {
			if (Draw.inside(x, y, b.x0, b.y0, b.x1, b.y1)) {
				if (button == 0) b.action.run();
				return true;
			}
		}
		if (last == null) return true;
		HudFeature hud = under(last, x, y);
		if (hud == null) return true;
		if (button == 0) {
			moved = true;
			dragging = hud;
			offsetX = x - hud.screenX(last);
			offsetY = y - hud.screenY(last);
		} else if (button == 1) {
			hud.resetPosition();
			menu.saveSoon();
			menu.click();
		}
		return true;
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
		if (dragging == null || last == null) return true;
		int hw = w(last, dragging);
		int hh = h(last, dragging);
		double nx = x - offsetX;
		double ny = y - offsetY;
		guideX = null;
		guideY = null;
		if (Math.abs(nx - MARGIN) < SNAP) {
			nx = MARGIN;
			guideX = MARGIN - 1;
		} else if (Math.abs(nx + hw - (width - MARGIN)) < SNAP) {
			nx = width - MARGIN - hw;
			guideX = width - MARGIN;
		} else if (Math.abs(nx + hw / 2.0 - width / 2.0) < SNAP) {
			nx = width / 2.0 - hw / 2.0;
			guideX = width / 2;
		}
		if (Math.abs(ny - MARGIN) < SNAP) {
			ny = MARGIN;
			guideY = MARGIN - 1;
		} else if (Math.abs(ny + hh - (height - MARGIN)) < SNAP) {
			ny = height - MARGIN - hh;
			guideY = height - MARGIN;
		} else if (Math.abs(ny + hh / 2.0 - height / 2.0) < SNAP) {
			ny = height / 2.0 - hh / 2.0;
			guideY = height / 2;
		}
		float fx = width - hw <= 0 ? 0 : (float) (nx / (width - hw));
		float fy = height - hh <= 0 ? 0 : (float) (ny / (height - hh));
		dragging.setFraction(fx, fy);
		return true;
	}

	@Override
	public boolean mouseReleased(double x, double y, int button) {
		if (dragging != null) menu.saveSoon();
		dragging = null;
		guideX = null;
		guideY = null;
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double amount) {
		if (last == null) return true;
		HudFeature hud = dragging != null ? dragging : under(last, x, y);
		if (hud == null) return true;
		// Keep the item's centre where it is while it grows or shrinks.
		double cx = hud.screenX(last) + w(last, hud) / 2.0;
		double cy = hud.screenY(last) + h(last, hud) / 2.0;
		float next = Math.round((hud.scale() + (amount > 0 ? 0.1f : -0.1f)) * 20) / 20f;
		hud.setScale(next);
		int hw = w(last, hud);
		int hh = h(last, hud);
		float fx = width - hw <= 0 ? 0 : (float) ((cx - hw / 2.0) / (width - hw));
		float fy = height - hh <= 0 ? 0 : (float) ((cy - hh / 2.0) / (height - hh));
		hud.setFraction(fx, fy);
		menu.saveSoon();
		return true;
	}

	@Override
	public boolean keyPressed(int key, int modifiers) {
		if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_RETURN) {
			done();
			return true;
		}
		return false;
	}

	@Override
	public boolean openKeyPressed() {
		done();
		return true;
	}

	@Override
	public void removed() {
		menu.save();
	}

	@Override
	public boolean blurBackground() {
		return false;
	}
}
