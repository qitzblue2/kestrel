package dev.kestrel.menu.ui;

import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.config.MenuConfig;
import dev.kestrel.menu.config.Profile;
import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.feature.hud.HudFeature;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.platform.ScreenLogic;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import dev.kestrel.menu.feature.gameplay.Crosshair;
import dev.kestrel.menu.feature.gameplay.MenuLook;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;

/**
 * The menu opened with Right Shift: big cards with one ON/OFF button each, an options page per card,
 * and profiles on the left. Drawn at a whole-number scale of its own so text stays sharp at any GUI scale.
 */
public final class MenuLogic implements ScreenLogic {
	static final int PANEL = 0xF2121217;
	static final int SURFACE = 0xFF1B1B22;
	static final int SURFACE_HI = 0xFF262631;
	static final int LINE = 0x24FFFFFF;
	static final int TEXT = 0xFFF2F2F5;
	static final int MUTED = 0xFF9C9CAD;
	/** Follows the accent colour picked in Menu Look. */
	static int ACCENT = 0xFFF07B2A;
	static final int ON = 0xFF36B86C;
	static final int OFF = 0xFF3A3A46;

	private static final int SIDEBAR = 124;
	private static final int GAP = 6;
	private static final int CARD_MIN = 108;
	private static final int CARD_H = 90;
	private static final int ROW_H = 26;
	private static final int MAX_PROFILES = 8;

	private record Hit(int x0, int y0, int x1, int y1, Runnable action) {}

	private final KestrelMenu menu = KestrelMenu.get();
	private final Motion motion = new Motion();
	private final List<Hit> hits = new ArrayList<>();
	private long lastFrame = System.nanoTime();
	private float open;
	private boolean closing;
	private float alpha = 1;

	private Category filter;
	private String search = "";
	private boolean searchFocus;
	private int renaming = -1;
	private String renameText = "";
	private boolean keepRename;
	/** The whole old name is "selected": the first key typed replaces it. */
	private boolean renameFresh;
	private Feature page;
	private float pageIn = 1;
	private float scroll;
	private float scrollTarget;
	private float maxScroll;

	private Setting.Slider dragging;
	private Feature dragFeature;
	private int dragX0;
	private int dragX1;
	private String hint = "";
	/** Seconds since the menu or the current page opened; drives the cards drifting in one by one. */
	private float elapsed;
	/** 1 when the last page change went deeper (to options), -1 when it went back. */
	private int pageDir = 1;
	private float pillX = -1;
	private float pillW;
	/** The key being set, waiting for the player to press one. */
	private KeyMapping capturing;

	private double factor = 1;
	private int mx;
	private int my;
	private int clipX0 = Integer.MIN_VALUE;
	private int clipY0 = Integer.MIN_VALUE;
	private int clipX1 = Integer.MAX_VALUE;
	private int clipY1 = Integer.MAX_VALUE;

	/** The scale the menu draws at, relative to Minecraft's GUI scale. */
	static double factor(Canvas c) {
		var window = Minecraft.getInstance().getWindow();
		int guiScale = Math.max(1, (int) window.getGuiScale());
		int fit = Math.max(1, Math.min(window.getWidth() / 560, window.getHeight() / 340));
		MenuLook look = KestrelMenu.get().look();
		int scale = switch (look.get(look.size)) {
			case "Big" -> fit;
			case "Small" -> Math.max(1, Math.min(guiScale, fit) - 1);
			default -> Math.min(guiScale, fit);
		};
		return scale / (double) guiScale;
	}

	// ---------------------------------------------------------------- drawing

	@Override
	public void render(Canvas c, int mouseX, int mouseY, float delta) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - lastFrame) / 1_000_000_000f);
		lastFrame = now;
		dt *= menu.look().motionScale();
		elapsed += dt;
		ACCENT = menu.look().get(menu.look().accent);
		motion.frame(dt);
		open = Motion.approach(open, closing ? 0 : 1, dt, closing ? 14 : 7);
		if (closing && open == 0) {
			menu.platform().setScreen(null);
			return;
		}
		pageIn = Motion.approach(pageIn, 1, dt, 7);
		scroll = Motion.approach(scroll, scrollTarget, dt, 12);

		factor = factor(c);
		int vw = (int) Math.floor(c.width() / factor);
		int vh = (int) Math.floor(c.height() / factor);
		mx = (int) Math.floor(mouseX / factor);
		my = (int) Math.floor(mouseY / factor);
		hits.clear();
		hint = "";
		alpha = Motion.easeOut(open);

		int pw = Math.max(420, Math.min(vw - 16, 560));
		int ph = Math.max(280, Math.min(vh - 16, 340));
		int px = (vw - pw) / 2;
		int py = (vh - ph) / 2;

		c.pose().pushMatrix();
		c.pose().scale((float) factor, (float) factor);
		float grow = 0.96f + 0.04f * alpha;
		c.pose().translate(vw / 2f, vh / 2f + (1 - alpha) * 6);
		c.pose().scale(grow, grow);
		c.pose().translate(-vw / 2f, -vh / 2f);

		round(c, px - 3, py - 3, px + pw + 3, py + ph + 3, 13, 0x40000000);
		MenuLook look = menu.look();
		int panelColor = Draw.alpha(look.get(look.panelColor) | 0xFF000000, 1 - look.get(look.seeThrough).floatValue() / 100f);
		round(c, px, py, px + pw, py + ph, 10, panelColor);
		Draw.outline(c, px, py, px + pw, py + ph, 10, a(LINE));

		header(c, px, py, pw);
		profiles(c, px + 8, py + 32, px + 8 + SIDEBAR, py + ph - 22);

		float base = alpha;
		alpha = base * Motion.easeOut(pageIn);
		c.pose().pushMatrix();
		c.pose().translate((1 - Motion.easeOut(pageIn)) * 16 * pageDir, 0);
		int x0 = px + 8 + SIDEBAR + 8;
		int x1 = px + pw - 8;
		if (page == null) grid(c, x0, py + 32, x1, py + ph - 22);
		else options(c, page, x0, py + 32, x1, py + ph - 22);
		c.pose().popMatrix();
		alpha = base;

		String footer = hint.isEmpty()
			? (page == null ? "Press ON / OFF to switch a feature on. The gear opens its options." : "Changes are saved straight away.")
			: hint;
		text(c, Draw.ellipsize(c, footer, pw - 24), px + 12, py + ph - 15, MUTED);
		c.pose().popMatrix();
	}

	private void header(Canvas c, int px, int py, int pw) {
		icon(c, "kestrel", px + 10, py + 7, 18, 0xFFFFFFFF);
		text(c, "Kestrel", px + 33, py + 12, TEXT);
		text(c, "Menu", px + 33 + c.textWidth("Kestrel "), py + 12, MUTED);
		String profile = "Profile: " + menu.config().activeProfile().name;
		text(c, Draw.ellipsize(c, profile, 150), px + pw - 64 - Math.min(150, c.textWidth(profile)), py + 12, MUTED);

		int bx0 = px + pw - 28;
		int by0 = py + 6;
		boolean h = hover(bx0, by0, bx0 + 20, by0 + 20);
		float t = motion.to("close", h);
		round(c, bx0, by0, bx0 + 20, by0 + 20, 6, Draw.mix(0x00F2555A, 0xFFF2555A, t));
		icon(c, "close", bx0 + 4, by0 + 4, 12, Draw.mix(MUTED, 0xFFFFFFFF, t));
		if (h) hint = "Close the menu (or press Esc)";
		hit(bx0, by0, bx0 + 20, by0 + 20, this::close);

		int lx0 = bx0 - 24;
		boolean lh = hover(lx0, by0, lx0 + 20, by0 + 20);
		float lt = motion.to("look", lh || page == menu.look());
		round(c, lx0, by0, lx0 + 20, by0 + 20, 6, Draw.alpha(ACCENT, 0.85f * lt));
		icon(c, "palette", lx0 + 4, by0 + 4, 12, Draw.mix(MUTED, 0xFFFFFFFF, lt));
		if (lh) hint = "Change how this menu looks: colour, size, animations";
		hit(lx0, by0, lx0 + 20, by0 + 20, () -> openPage(page == menu.look() ? null : menu.look()));
	}

	private void profiles(Canvas c, int x0, int y0, int x1, int y1) {
		round(c, x0, y0, x1, y1, 8, SURFACE);
		text(c, "PROFILES", x0 + 10, y0 + 9, MUTED);
		MenuConfig config = menu.config();
		int y = y0 + 23;
		int listBottom = y1 - 40;
		for (int i = 0; i < config.profiles.size() && y + 20 <= listBottom; i++) {
			final int index = i;
			Profile profile = config.profiles.get(i);
			boolean active = i == config.active;
			boolean h = hover(x0 + 4, y, x1 - 4, y + 20);
			float t = motion.to("profile" + i, h);
			int bg = active ? Draw.alpha(ACCENT, 0.2f + 0.08f * t) : Draw.alpha(SURFACE_HI, t);
			round(c, x0 + 4, y, x1 - 4, y + 20, 5, bg);
			if (active) round(c, x0 + 4, y + 4, x0 + 6, y + 16, 1, ACCENT);
			icon(c, active ? "check" : "profile", x0 + 10, y + 4, 12, active ? ACCENT : MUTED);
			boolean canDelete = config.profiles.size() > 1 && renaming != i;
			int textRight = x1 - (h && canDelete ? 26 : 10);
			if (renaming == i) {
				round(c, x0 + 26, y + 3, x1 - 8, y + 17, 3, 0xFF0E0E12);
				String shown = Draw.ellipsize(c, renameText, x1 - x0 - 44);
				if (renameFresh) round(c, x0 + 29, y + 5, x0 + 31 + c.textWidth(shown), y + 15, 1, Draw.alpha(ACCENT, 0.55f));
				text(c, shown, x0 + 30, y + 6, TEXT);
				if (!renameFresh && (System.currentTimeMillis() / 500) % 2 == 0) {
					fill(c, x0 + 30 + c.textWidth(shown) + 1, y + 5, x0 + 31 + c.textWidth(shown) + 1, y + 15, TEXT);
				}
			} else {
				text(c, Draw.ellipsize(c, profile.name, textRight - x0 - 28), x0 + 28, y + 6, active ? TEXT : Draw.mix(MUTED, TEXT, t));
			}
			if (h) hint = renaming == i ? "Type a name, then press Enter" : active ? "Click to rename this profile" : "Click to use this profile";
			hit(x0 + 4, y, x1 - 4, y + 20, () -> {
				if (renaming == index) {
					keepRename = true;
				} else if (index == config.active) {
					renaming = index;
					renameText = profile.name;
					renameFresh = true;
					keepRename = true;
				} else {
					menu.switchProfile(index);
					menu.click();
				}
			});
			if (h && canDelete) {
				int tx = x1 - 22;
				boolean th = hover(tx, y + 2, tx + 16, y + 18);
				round(c, tx, y + 2, tx + 16, y + 18, 4, th ? 0xFFF2555A : 0x00000000);
				icon(c, "trash", tx + 3, y + 5, 10, th ? 0xFFFFFFFF : MUTED);
				if (th) hint = "Delete the profile \"" + profile.name + "\"";
				hit(tx, y + 2, tx + 16, y + 18, () -> {
					menu.deleteProfile(index);
					menu.click();
				});
			}
			y += 22;
		}
		if (config.profiles.size() < MAX_PROFILES && y + 20 <= listBottom) {
			boolean h = hover(x0 + 4, y, x1 - 4, y + 20);
			float t = motion.to("profile_new", h);
			round(c, x0 + 4, y, x1 - 4, y + 20, 5, Draw.alpha(SURFACE_HI, t));
			icon(c, "plus", x0 + 10, y + 4, 12, Draw.mix(MUTED, TEXT, t));
			text(c, "New profile", x0 + 28, y + 6, Draw.mix(MUTED, TEXT, t));
			if (h) hint = "Make a copy of this profile to try different settings";
			hit(x0 + 4, y, x1 - 4, y + 20, () -> {
				menu.addProfile();
				menu.click();
			});
		}

		int by0 = y1 - 32;
		boolean h = hover(x0 + 6, by0, x1 - 6, y1 - 6);
		float t = motion.to("edit_hud", h);
		round(c, x0 + 6, by0, x1 - 6, y1 - 6, 6, Draw.mix(ACCENT, 0xFFFF9A52, t));
		int labelW = 14 + c.textWidth("Edit HUD");
		int lx = (x0 + x1 - labelW) / 2;
		icon(c, "move", lx, by0 + 7, 12, 0xFFFFFFFF);
		text(c, "Edit HUD", lx + 15, by0 + 9, 0xFFFFFFFF);
		if (h) hint = "Move and resize the things on your screen";
		hit(x0 + 6, by0, x1 - 6, y1 - 6, () -> {
			menu.click();
			menu.openHudEditor(menu.platform().currentScreen(), null);
		});
	}

	private void grid(Canvas c, int x0, int y0, int x1, int y1) {
		// Work out where the chosen chip is first, so its highlight can slide there before the chips are drawn.
		int px = x0;
		float targetX = x0;
		float targetW = chipWidth(c, "All", null, "all");
		for (int i = -1; i < Category.values().length; i++) {
			Category category = i < 0 ? null : Category.values()[i];
			int w = i < 0 ? chipWidth(c, "All", null, "all") : chipWidth(c, category.label, category, null);
			if (category == filter) {
				targetX = px;
				targetW = w;
			}
			px += w + 4;
		}
		if (pillX < 0) {
			pillX = targetX;
			pillW = targetW;
		}
		pillX = motion.to("pill_x", targetX, 11);
		pillW = motion.to("pill_w", targetW, 11);
		round(c, Math.round(pillX), y0, Math.round(pillX + pillW), y0 + 18, 9, ACCENT);

		int cx = x0;
		cx = chip(c, cx, y0, "All", null, "all") + 4;
		for (Category category : Category.values()) cx = chip(c, cx, y0, category.label, category, null) + 4;
		searchBox(c, Math.max(cx + 4, x1 - 110), y0, x1, y0 + 18);

		List<Feature> shown = new ArrayList<>();
		String needle = search.trim().toLowerCase(Locale.ROOT);
		for (Feature feature : menu.features()) {
			if (feature.hidden()) continue;
			if (filter != null && feature.category != filter) continue;
			if (!needle.isEmpty() && !(feature.name.toLowerCase(Locale.ROOT).contains(needle)
				|| feature.description.toLowerCase(Locale.ROOT).contains(needle)
				|| feature.category.label.toLowerCase(Locale.ROOT).contains(needle))) continue;
			shown.add(feature);
		}

		int top = y0 + 26;
		int width = x1 - x0;
		int fit = Math.max(1, (width + GAP) / (CARD_MIN + GAP));
		String wanted = menu.look().get(menu.look().columns);
		int cols = wanted.matches("\\d") ? Math.max(1, Math.min(fit + 1, Integer.parseInt(wanted))) : fit;
		int cw = (width - GAP * (cols - 1)) / cols;
		int rows = (shown.size() + cols - 1) / cols;
		maxScroll = Math.max(0, rows * (CARD_H + GAP) - GAP - (y1 - top));
		clampScroll();

		if (shown.isEmpty()) {
			Draw.centered(c, "Nothing matches \"" + search + "\"", (x0 + x1) / 2, top + 40, a(TEXT));
			Draw.centered(c, "Try a shorter word, or press All.", (x0 + x1) / 2, top + 54, a(MUTED));
			return;
		}

		clip(c, x0, top, x1, y1);
		for (int i = 0; i < shown.size(); i++) {
			int cx0 = x0 + (i % cols) * (cw + GAP);
			int cy0 = top + (i / cols) * (CARD_H + GAP) - Math.round(scroll);
			if (cy0 > y1 || cy0 + CARD_H < top) continue;
			card(c, shown.get(i), cx0, cy0, cx0 + cw, cy0 + CARD_H, i);
		}
		unclip(c);
		scrollbar(c, x1 + 3, top, y1);
	}

	private static int chipWidth(Canvas c, String label, Category category, String iconName) {
		return c.textWidth(label) + (category != null || iconName != null ? 24 : 16);
	}

	private int chip(Canvas c, int x, int y, String label, Category category, String iconName) {
		boolean selected = filter == category;
		int w = chipWidth(c, label, category, iconName);
		boolean h = hover(x, y, x + w, y + 18);
		float t = motion.to("chip" + label, h);
		float s = motion.to("chip_on" + label, selected ? 1 : 0, 12);
		// The selected chip's colour comes from the sliding highlight drawn underneath.
		round(c, x, y, x + w, y + 18, 9, Draw.alpha(Draw.mix(SURFACE, SURFACE_HI, t), 1 - s));
		int tx = x + 8;
		if (category != null) {
			round(c, x + 8, y + 6, x + 14, y + 12, 3, Draw.mix(category.color, 0xFFFFFFFF, s));
			tx = x + 17;
		} else if (iconName != null) {
			icon(c, iconName, x + 6, y + 4, 10, Draw.mix(MUTED, 0xFFFFFFFF, Math.max(s, t)));
			tx = x + 18;
		}
		text(c, label, tx, y + 5, Draw.mix(Draw.mix(MUTED, TEXT, t), 0xFFFFFFFF, s));
		if (h) hint = category == null ? "Show everything" : "Show only " + label + " features";
		hit(x, y, x + w, y + 18, () -> {
			if (filter != category) menu.click();
			filter = category;
			scrollTarget = 0;
			pageIn = 0.4f;
			elapsed = 0;
		});
		return x + w;
	}

	private void searchBox(Canvas c, int x0, int y0, int x1, int y1) {
		boolean h = hover(x0, y0, x1, y1);
		float t = motion.to("search", h || searchFocus);
		round(c, x0, y0, x1, y1, 9, Draw.mix(SURFACE, SURFACE_HI, t));
		if (searchFocus) Draw.outline(c, x0, y0, x1, y1, 9, a(ACCENT));
		icon(c, "search", x0 + 7, y0 + 4, 10, searchFocus ? ACCENT : MUTED);
		int textX = x0 + 21;
		int maxW = x1 - textX - (search.isEmpty() ? 6 : 18);
		if (search.isEmpty() && !searchFocus) {
			text(c, "Search...", textX, y0 + 5, MUTED);
		} else {
			String shown = search;
			while (!shown.isEmpty() && c.textWidth(shown) > maxW) shown = shown.substring(1);
			text(c, shown, textX, y0 + 5, TEXT);
			if (searchFocus && (System.currentTimeMillis() / 500) % 2 == 0) {
				int caret = textX + c.textWidth(shown) + 1;
				fill(c, caret, y0 + 4, caret + 1, y1 - 4, TEXT);
			}
		}
		if (h) hint = "Type to find a feature";
		hit(x0, y0, x1, y1, () -> searchFocus = true);
		if (!search.isEmpty()) {
			boolean xh = hover(x1 - 16, y0 + 2, x1 - 2, y1 - 2);
			icon(c, "close", x1 - 14, y0 + 4, 10, xh ? TEXT : MUTED);
			hit(x1 - 16, y0 + 2, x1 - 2, y1 - 2, () -> {
				search = "";
				scrollTarget = 0;
			});
		}
	}

	private void card(Canvas c, Feature feature, int x0, int y0, int x1, int y1, int index) {
		// Cards drift up and fade in one after another when the page opens.
		float in = Motion.easeOut(Math.max(0, Math.min(1, (elapsed - index * 0.035f) / 0.45f)));
		float base = alpha;
		alpha = base * in;
		c.pose().pushMatrix();
		c.pose().translate(0, (1 - in) * 10);
		cardBody(c, feature, x0, y0, x1, y1);
		c.pose().popMatrix();
		alpha = base;
	}

	private void cardBody(Canvas c, Feature feature, int x0, int y0, int x1, int y1) {
		boolean h = hover(x0, y0, x1, y1);
		float t = motion.to("card" + feature.id, h);
		float on = motion.to("on" + feature.id, feature.enabled() ? 1 : 0, 10);
		c.pose().pushMatrix();
		c.pose().translate(0, -1.5f * t);
		round(c, x0, y0, x1, y1, 8, Draw.mix(SURFACE, SURFACE_HI, t));
		Draw.outline(c, x0, y0, x1, y1, 8, a(Draw.mix(LINE, Draw.alpha(feature.category.color, 0.7f), Math.max(t, on * 0.45f))));

		if (menu.look().get(menu.look().categories)) {
			text(c, feature.category.label, x0 + 8, y0 + 7, Draw.mix(MUTED, feature.category.color, 0.6f + 0.4f * t));
		}
		if (feature.toggleKey != null && !feature.toggleKey.isUnbound()) {
			String key = Draw.ellipsize(c, feature.toggleKey.getTranslatedKeyMessage().getString(), 40);
			text(c, key, x1 - 24 - c.textWidth(key), y0 + 7, MUTED);
		}
		boolean hasOptions = !feature.settings.isEmpty();
		if (hasOptions) {
			boolean gh = hover(x1 - 20, y0 + 3, x1 - 4, y0 + 19);
			float gt = motion.to("gear" + feature.id, gh);
			round(c, x1 - 20, y0 + 3, x1 - 4, y0 + 19, 4, Draw.alpha(0xFFFFFFFF, 0.1f * gt));
			icon(c, "settings", x1 - 17, y0 + 6, 10, Draw.mix(MUTED, TEXT, Math.max(gt, t * 0.5f)));
		}

		int iconColor = Draw.mix(0xFF7E7E8E, 0xFFFFFFFF, on);
		int size = 24;
		icon(c, feature.icon, (x0 + x1 - size) / 2, y0 + 18, size, iconColor);
		String name = Draw.ellipsize(c, feature.name, x1 - x0 - 12);
		Draw.centered(c, name, (x0 + x1) / 2, y0 + 47, a(TEXT));

		int bx0 = x0 + 8;
		int by0 = y1 - 26;
		int bx1 = x1 - 8;
		int by1 = y1 - 8;
		boolean bh = hover(bx0, by0, bx1, by1);
		float bt = motion.to("button" + feature.id, bh);
		int bg = Draw.mix(Draw.mix(OFF, ON, on), 0xFFFFFFFF, 0.1f * bt);
		round(c, bx0, by0, bx1, by1, 5, bg);
		Draw.centered(c, feature.enabled() ? "ON" : "OFF", (bx0 + bx1) / 2, by0 + 5, a(Draw.mix(0xFFC8C8D2, 0xFFFFFFFF, on)));
		c.pose().popMatrix();

		Runnable toggle = () -> {
			feature.setEnabled(!feature.enabled());
			menu.click();
		};
		Runnable openOptions = () -> openPage(feature);
		if (h) hint = feature.description;
		hit(x0, y0, x1, y1, hasOptions ? openOptions : toggle);
		if (hasOptions) hit(x1 - 20, y0 + 3, x1 - 4, y0 + 19, openOptions);
		hit(bx0, by0, bx1, by1, toggle);
		if (bh) hint = (feature.enabled() ? "Click to switch " : "Click to switch on ") + feature.name + (feature.enabled() ? " off" : "");
	}

	private void options(Canvas c, Feature feature, int x0, int y0, int x1, int y1) {
		boolean bh = hover(x0, y0, x0 + 60, y0 + 18);
		float bt = motion.to("back", bh);
		round(c, x0, y0, x0 + 60, y0 + 18, 9, Draw.mix(SURFACE, SURFACE_HI, bt));
		icon(c, "back", x0 + 7, y0 + 4, 10, Draw.mix(MUTED, TEXT, bt));
		text(c, "Back", x0 + 22, y0 + 5, Draw.mix(MUTED, TEXT, bt));
		if (bh) hint = "Go back to all features (or press Esc)";
		hit(x0, y0, x0 + 60, y0 + 18, () -> openPage(null));

		int hy = y0 + 26;
		icon(c, feature.icon, x0, hy, 24, TEXT);
		text(c, feature.name, x0 + 32, hy + 3, TEXT);
		text(c, feature.alwaysOn() ? "Menu" : feature.category.label, x0 + 32, hy + 15, feature.alwaysOn() ? ACCENT : feature.category.color);

		if (!feature.alwaysOn()) bigSwitch(c, feature, x1, hy);

		int dy = hy + 32;
		for (String line : Draw.wrap(c, feature.description, x1 - x0)) {
			text(c, line, x0, dy, MUTED);
			dy += 11;
		}

		List<KeyRow> keys = keyRows(feature);
		int top = dy + 6;
		int rows = feature.settings.size() + keys.size();
		int contentH = rows * (ROW_H + 4) + 24 + extraHeight(feature);
		maxScroll = Math.max(0, contentH - (y1 - top));
		clampScroll();

		clip(c, x0, top, x1, y1);
		int ry = top - Math.round(scroll);
		for (KeyRow key : keys) {
			if (ry + ROW_H >= top && ry <= y1) keyRow(c, key, x0, ry, x1);
			ry += ROW_H + 4;
		}
		optionsRest(c, feature, x0, x1, y1, top, ry);
	}

	private record KeyRow(String label, KeyMapping mapping) {}

	private List<KeyRow> keyRows(Feature feature) {
		List<KeyRow> rows = new ArrayList<>();
		if (feature == menu.look()) rows.add(new KeyRow("Key to open this menu", menu.openKey()));
		if (feature instanceof dev.kestrel.menu.feature.gameplay.Zoom) rows.add(new KeyRow("Key to hold for zoom", menu.zoomKey()));
		var options = Minecraft.getInstance().options;
		if (feature instanceof dev.kestrel.menu.feature.gameplay.ToggleSneak) rows.add(new KeyRow("Sneak key (press once to sneak)", options.keyShift));
		if (feature instanceof dev.kestrel.menu.feature.gameplay.ToggleSprint) rows.add(new KeyRow("Sprint key (press once to sprint)", options.keySprint));
		if (feature.toggleKey != null) rows.add(new KeyRow("Key to switch " + feature.name + " on and off", feature.toggleKey));
		return rows;
	}

	private static String keyName(KeyMapping mapping) {
		return mapping.isUnbound() ? "Not set" : mapping.getTranslatedKeyMessage().getString();
	}

	private void keyRow(Canvas c, KeyRow row, int x0, int y, int x1) {
		boolean h = hover(x0, y, x1, y + ROW_H);
		float t = motion.to("keyrow" + row.label, h);
		round(c, x0, y, x1, y + ROW_H, 6, Draw.mix(SURFACE, SURFACE_HI, t));
		icon(c, "keybind", x0 + 8, y + 7, 12, MUTED);
		text(c, row.label, x0 + 26, y + 9, TEXT);
		boolean waiting = capturing == row.mapping;
		String label = waiting ? "Press a key..." : keyName(row.mapping);
		int bw = Math.max(70, c.textWidth(label) + 16);
		int bx1 = x1 - 8;
		int bx0 = bx1 - bw;
		boolean bh = hover(bx0, y + 4, bx1, y + ROW_H - 4);
		float pulse = waiting ? 0.6f + 0.4f * (float) Math.sin(elapsed * 6) : 0;
		float bt = motion.to("keybtn" + row.label, bh);
		int bg = waiting ? Draw.alpha(ACCENT, 0.5f + 0.5f * pulse) : Draw.mix(OFF, Draw.mix(OFF, ACCENT, 0.6f), bt);
		round(c, bx0, y + 4, bx1, y + ROW_H - 4, 5, bg);
		Draw.centered(c, label, (bx0 + bx1) / 2, y + 9, a(row.mapping.isUnbound() && !waiting ? MUTED : 0xFFFFFFFF));
		if (h) hint = waiting
			? "Press any key or a side mouse button. Backspace clears it, Esc keeps the old one."
			: "Click the button, then press the key you want";
		hit(bx0, y + 4, bx1, y + ROW_H - 4, () -> {
			capturing = row.mapping;
			menu.click();
		});
	}

	private void bindCapturing(com.mojang.blaze3d.platform.InputConstants.Key key) {
		if (capturing == null) return;
		capturing.setKey(key);
		KeyMapping.resetMapping();
		Minecraft.getInstance().options.save();
		capturing = null;
		menu.click();
	}

	private void bigSwitch(Canvas c, Feature feature, int x1, int hy) {
		float on = motion.to("on" + feature.id, feature.enabled() ? 1 : 0, 10);
		int sx0 = x1 - 70;
		boolean sh = hover(sx0, hy + 2, x1, hy + 22);
		float st = motion.to("big_switch", sh);
		round(c, sx0, hy + 2, x1, hy + 22, 6, Draw.mix(Draw.mix(OFF, ON, on), 0xFFFFFFFF, 0.1f * st));
		Draw.centered(c, feature.enabled() ? "ON" : "OFF", (sx0 + x1) / 2, hy + 8, a(0xFFFFFFFF));
		if (sh) hint = "Switch " + feature.name + (feature.enabled() ? " off" : " on");
		hit(sx0, hy + 2, x1, hy + 22, () -> {
			feature.setEnabled(!feature.enabled());
			menu.click();
		});
	}

	private void optionsRest(Canvas c, Feature feature, int x0, int x1, int y1, int top, int ry) {
		// The crosshair preview and drawing grid come first, so they are seen without scrolling.
		if (feature instanceof Crosshair crosshair) ry = crosshairEditor(c, crosshair, x0, ry, x1, top, y1);
		for (Setting<?> setting : feature.settings) {
			if (ry + ROW_H >= top && ry <= y1) settingRow(c, feature, setting, x0, ry, x1);
			ry += ROW_H + 4;
		}
		ry += 2;
		int bx = x0;
		bx = actionButton(c, bx, ry, "reset", "Reset options", "Put every option back to how it started", () -> {
			feature.resetSettings();
			menu.click();
		}) + 6;
		if (feature instanceof HudFeature hud) {
			bx = actionButton(c, bx, ry, "move", "Move on screen", "Drag " + feature.name + " to where you want it", () -> {
				menu.click();
				menu.openHudEditor(menu.platform().currentScreen(), hud);
			}) + 6;
			actionButton(c, bx, ry, "palette", "Use this look for all", "Give every HUD item these colours and this background", () -> {
				for (Feature other : menu.features()) {
					if (other instanceof HudFeature target && target != hud) hud.copyStyleTo(target);
				}
				menu.click();
				menu.say("Every HUD item now looks like " + hud.name, true);
			});
		}
		unclip(c);
		scrollbar(c, x1 + 3, top, y1);
	}

	@Override
	public boolean blurBackground() {
		return menu.look().get(menu.look().blur);
	}

	// ---------------------------------------------------------------- crosshair drawing

	private static final int CELL = 9;
	private int gridX0;
	private int gridY0;
	private Boolean paintValue;
	private Crosshair painting;

	private int extraHeight(Feature feature) {
		if (!(feature instanceof Crosshair crosshair)) return 0;
		return crosshair.custom() ? Crosshair.GRID * CELL + 44 : 76;
	}

	private int crosshairEditor(Canvas c, Crosshair crosshair, int x0, int y, int x1, int top, int y1) {
		int h = extraHeight(crosshair) - 8;
		round(c, x0, y, x1, y + h, 6, SURFACE);
		// Preview on a sky-and-grass backdrop, so light and dark colours both show.
		int pw = 96;
		int px0 = x1 - pw - 8;
		int py0 = y + 8;
		int py1 = y + h - 8;
		round(c, px0, py0, x1 - 8, py1, 5, 0xFF7FA7E0);
		c.fill(px0, (py0 + py1) / 2 + 10, x1 - 8, py1 - 2, 0xFF5E8F3A);
		crosshair.drawAt(c, px0 + pw / 2, (py0 + py1) / 2, 2);
		text(c, "Preview", px0 + 6, py1 - 11, 0xFFFFFFFF);
		if (!crosshair.custom()) {
			text(c, "Want your own shape?", x0 + 10, y + 12, TEXT);
			text(c, "Draw it pixel by pixel.", x0 + 10, y + 24, MUTED);
			actionButton(c, x0 + 10, y + 40, "crosshair", "Draw my own", "Switch to the Custom shape and draw it", () -> {
				crosshair.useCustom();
				menu.click();
			});
			return y + h + 8;
		}
		gridX0 = x0 + 10;
		gridY0 = y + 10;
		int size = Crosshair.GRID * CELL;
		Draw.round(c, gridX0 - 2, gridY0 - 2, gridX0 + size + 2, gridY0 + size + 2, 3, 0xFF0E0E12);
		int hx = -1;
		int hy = -1;
		if (hover(gridX0, gridY0, gridX0 + size, gridY0 + size)) {
			hx = (mx - gridX0) / CELL;
			hy = (my - gridY0) / CELL;
			hint = "Click or drag to draw. Click a filled square to rub it out.";
		}
		int mid = Crosshair.GRID / 2;
		for (int gy = 0; gy < Crosshair.GRID; gy++) {
			for (int gx = 0; gx < Crosshair.GRID; gx++) {
				int cx = gridX0 + gx * CELL;
				int cy = gridY0 + gy * CELL;
				int bg = (gx == mid || gy == mid) ? 0xFF24242C : 0xFF1A1A20;
				if (crosshair.pixel(gx, gy)) bg = ACCENT;
				if (gx == hx && gy == hy) bg = Draw.mix(bg, 0xFFFFFFFF, 0.35f);
				c.fill(cx + 1, cy + 1, cx + CELL, cy + CELL, bg);
			}
		}
		hit(gridX0, gridY0, gridX0 + size, gridY0 + size, () -> {
			int gx = (mx - gridX0) / CELL;
			int gy = (my - gridY0) / CELL;
			painting = crosshair;
			paintValue = !crosshair.pixel(gx, gy);
			crosshair.paint(gx, gy, paintValue);
		});
		int bx = gridX0 + size + 12;
		int by = gridY0;
		actionButton(c, bx, by, "reset", "Start again", "Go back to the plus shape", () -> {
			crosshair.resetDrawing();
			menu.click();
		});
		actionButton(c, bx, by + 26, "close", "Clear all", "Rub out every square", () -> {
			crosshair.clearDrawing();
			menu.click();
		});
		text(c, "Size of each square:", bx, by + 58, MUTED);
		text(c, "use Thickness above.", bx, by + 70, MUTED);
		return y + h + 8;
	}

	private void paintAtMouse() {
		if (painting == null || paintValue == null) return;
		int gx = Math.floorDiv(mx - gridX0, CELL);
		int gy = Math.floorDiv(my - gridY0, CELL);
		if (gx < 0 || gy < 0 || gx >= Crosshair.GRID || gy >= Crosshair.GRID) return;
		if (painting.pixel(gx, gy) != paintValue) painting.paint(gx, gy, paintValue);
	}

	private int actionButton(Canvas c, int x, int y, String iconName, String label, String hintText, Runnable action) {
		int w = c.textWidth(label) + 28;
		boolean h = hover(x, y, x + w, y + 20);
		float t = motion.to("action" + label, h);
		round(c, x, y, x + w, y + 20, 6, Draw.mix(SURFACE, SURFACE_HI, t));
		Draw.outline(c, x, y, x + w, y + 20, 6, a(LINE));
		icon(c, iconName, x + 8, y + 5, 10, Draw.mix(MUTED, TEXT, t));
		text(c, label, x + 22, y + 6, Draw.mix(MUTED, TEXT, t));
		if (h) hint = hintText;
		hit(x, y, x + w, y + 20, action);
		return x + w;
	}

	private void settingRow(Canvas c, Feature feature, Setting<?> setting, int x0, int y, int x1) {
		String key = feature.id + "." + setting.id;
		boolean h = hover(x0, y, x1, y + ROW_H);
		float t = motion.to("row" + key, h);
		round(c, x0, y, x1, y + ROW_H, 6, Draw.mix(SURFACE, SURFACE_HI, t));
		text(c, setting.label, x0 + 10, y + 9, TEXT);
		int right = x1 - 10;
		switch (setting) {
			case Setting.Toggle toggle -> {
				boolean value = feature.get(toggle);
				float k = motion.to("toggle" + key, value ? 1 : 0, 12);
				int sx = right - 26;
				round(c, sx, y + 6, right, y + 20, 7, Draw.mix(OFF, ON, k));
				int knob = sx + 2 + Math.round(12 * k);
				round(c, knob, y + 8, knob + 10, y + 18, 5, 0xFFFFFFFF);
				if (h) hint = "Click to switch " + (value ? "off" : "on");
				hit(x0, y, x1, y + ROW_H, () -> {
					feature.set(toggle, !feature.get(toggle));
					menu.click();
				});
			}
			case Setting.Slider slider -> {
				double value = feature.get(slider);
				String label = slider.format(value);
				int tx1 = right - 44;
				int tx0 = tx1 - 110;
				float k = (float) ((value - slider.min) / (slider.max - slider.min));
				float shown = motion.to("slider" + key, k, 18);
				int knob = tx0 + Math.round((tx1 - tx0) * shown);
				round(c, tx0, y + 11, tx1, y + 15, 2, OFF);
				round(c, tx0, y + 11, knob, y + 15, 2, ACCENT);
				boolean active = dragging == slider && dragFeature == feature;
				int r = active || h ? 5 : 4;
				round(c, knob - r, y + 13 - r, knob + r, y + 13 + r, r, 0xFFFFFFFF);
				text(c, label, right - c.textWidth(label), y + 9, TEXT);
				if (h) hint = "Drag the dot to change it";
				hit(tx0 - 6, y, tx1 + 6, y + ROW_H, () -> {
					dragging = slider;
					dragFeature = feature;
					dragX0 = tx0;
					dragX1 = tx1;
					dragSlider();
				});
			}
			case Setting.Choice choice -> {
				String value = feature.get(choice);
				int ax1 = right;
				int ax0 = right - 96;
				arrow(c, key + "l", ax0, y + 5, "<", () -> feature.set(choice, choice.next(feature.get(choice), -1)));
				arrow(c, key + "r", ax1 - 16, y + 5, ">", () -> feature.set(choice, choice.next(feature.get(choice), 1)));
				Draw.centered(c, Draw.ellipsize(c, value, 60), (ax0 + ax1) / 2, y + 9, a(TEXT));
				if (h) hint = "Use the arrows to pick: " + String.join(", ", choice.options);
				hit(ax0 + 16, y, ax1 - 16, y + ROW_H, () -> {
					feature.set(choice, choice.next(feature.get(choice), 1));
					menu.click();
				});
			}
			case Setting.Color color -> {
				int value = feature.get(color);
				int n = Setting.Color.PALETTE.size();
				int sx = right - (n * 12 - 2);
				for (int i = 0; i < n; i++) {
					int swatch = Setting.Color.PALETTE.get(i);
					int x = sx + i * 12;
					boolean picked = (swatch | 0xFF000000) == value;
					boolean sh = hover(x - 1, y + 6, x + 11, y + 20);
					if (picked || sh) Draw.outline(c, x - 2, y + 6, x + 12, y + 20, 3, a(picked ? 0xFFFFFFFF : 0x80FFFFFF));
					round(c, x, y + 8, x + 10, y + 18, 2, swatch);
					hit(x - 1, y + 6, x + 11, y + 20, () -> {
						feature.set(color, swatch);
						menu.click();
					});
				}
				if (h) hint = "Click a colour";
			}
		}
	}

	private void arrow(Canvas c, String key, int x, int y, String label, Runnable action) {
		boolean h = hover(x, y, x + 16, y + 16);
		float t = motion.to("arrow" + key, h);
		round(c, x, y, x + 16, y + 16, 5, Draw.mix(OFF, ACCENT, t));
		Draw.centered(c, label, x + 8, y + 4, a(0xFFFFFFFF));
		hit(x, y, x + 16, y + 16, () -> {
			action.run();
			menu.click();
		});
	}

	private void scrollbar(Canvas c, int x, int top, int bottom) {
		if (maxScroll <= 0) return;
		int track = bottom - top;
		int thumb = Math.max(16, Math.round(track * track / (track + maxScroll)));
		int ty = top + Math.round((track - thumb) * (scroll / maxScroll));
		round(c, x, ty, x + 3, ty + thumb, 1, 0x60FFFFFF);
	}

	// ---------------------------------------------------------------- helpers

	private int a(int argb) {
		return Draw.alpha(argb, alpha);
	}

	private void round(Canvas c, int x0, int y0, int x1, int y1, int r, int argb) {
		int scaled = Math.round(r * menu.look().cornerScale());
		Draw.round(c, x0, y0, x1, y1, Math.min(scaled, Math.min(x1 - x0, y1 - y0) / 2), a(argb));
	}

	private void fill(Canvas c, int x0, int y0, int x1, int y1, int argb) {
		c.fill(x0, y0, x1, y1, a(argb));
	}

	private void text(Canvas c, String text, int x, int y, int argb) {
		c.text(text, x, y, a(argb), false);
	}

	private void icon(Canvas c, String name, int x, int y, int size, int argb) {
		c.icon(name, x, y, size, a(argb));
	}

	private void clip(Canvas c, int x0, int y0, int x1, int y1) {
		c.scissor(x0, y0, x1, y1);
		clipX0 = x0;
		clipY0 = y0;
		clipX1 = x1;
		clipY1 = y1;
	}

	private void unclip(Canvas c) {
		c.endScissor();
		clipX0 = Integer.MIN_VALUE;
		clipY0 = Integer.MIN_VALUE;
		clipX1 = Integer.MAX_VALUE;
		clipY1 = Integer.MAX_VALUE;
	}

	private boolean hover(int x0, int y0, int x1, int y1) {
		return !closing && Draw.inside(mx, my, x0, y0, x1, y1) && Draw.inside(mx, my, clipX0, clipY0, clipX1, clipY1);
	}

	private void hit(int x0, int y0, int x1, int y1, Runnable action) {
		hits.add(new Hit(Math.max(x0, clipX0), Math.max(y0, clipY0), Math.min(x1, clipX1), Math.min(y1, clipY1), action));
	}

	private void clampScroll() {
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
		scroll = Math.max(0, Math.min(maxScroll, scroll));
	}

	public void openPage(Feature feature) {
		menu.click();
		commitRename();
		capturing = null;
		pageDir = feature == null ? -1 : 1;
		elapsed = 0;
		page = feature;
		pageIn = 0;
		scroll = 0;
		scrollTarget = 0;
		searchFocus = false;
	}

	private void dragSlider() {
		if (dragging == null || dragX1 <= dragX0) return;
		double k = Math.max(0, Math.min(1, (mx - dragX0) / (double) (dragX1 - dragX0)));
		dragFeature.set(dragging, dragging.min + (dragging.max - dragging.min) * k);
	}

	private void commitRename() {
		if (renaming < 0) return;
		String name = renameText.trim();
		if (!name.isEmpty() && renaming < menu.config().profiles.size()) {
			menu.config().profiles.get(renaming).name = name;
			menu.saveSoon();
		}
		renaming = -1;
	}

	private void close() {
		if (closing) return;
		commitRename();
		closing = true;
		searchFocus = false;
		dragging = null;
	}

	// ---------------------------------------------------------------- input

	private void toVirtual(double x, double y) {
		mx = (int) Math.floor(x / factor);
		my = (int) Math.floor(y / factor);
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		if (closing) return true;
		toVirtual(x, y);
		if (capturing != null) {
			// Middle and side mouse buttons can be keys too; a normal click just stops waiting.
			if (button >= 2) bindCapturing(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(button));
			else capturing = null;
			return true;
		}
		if (button != 0) return true;
		keepRename = false;
		int renamingBefore = renaming;
		searchFocus = false;
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (Draw.inside(mx, my, hit.x0, hit.y0, hit.x1, hit.y1)) {
				hit.action.run();
				break;
			}
		}
		if (renamingBefore >= 0 && renaming == renamingBefore && !keepRename) commitRename();
		return true;
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
		toVirtual(x, y);
		if (dragging != null) dragSlider();
		paintAtMouse();
		return true;
	}

	@Override
	public boolean mouseReleased(double x, double y, int button) {
		dragging = null;
		dragFeature = null;
		painting = null;
		paintValue = null;
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double amount) {
		toVirtual(x, y);
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget - (float) amount * 32));
		return true;
	}

	@Override
	public boolean keyPressed(int key, int modifiers) {
		if (closing) return true;
		if (capturing != null) {
			if (key == InputConstants.KEY_ESCAPE) capturing = null;
			else if (key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE) bindCapturing(InputConstants.UNKNOWN);
			else bindCapturing(InputConstants.UNKNOWN.getType().getOrCreate(key));
			return true;
		}
		if (renaming >= 0) {
			switch (key) {
				case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> commitRename();
				case InputConstants.KEY_ESCAPE -> renaming = -1;
				case InputConstants.KEY_BACKSPACE -> {
					if (renameFresh) renameText = "";
					else if (!renameText.isEmpty()) renameText = renameText.substring(0, renameText.length() - 1);
					renameFresh = false;
				}
				default -> {}
			}
			return true;
		}
		if (searchFocus) {
			switch (key) {
				case InputConstants.KEY_ESCAPE, InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> searchFocus = false;
				case InputConstants.KEY_BACKSPACE -> {
					if (!search.isEmpty()) search = search.substring(0, search.length() - 1);
					scrollTarget = 0;
				}
				default -> {}
			}
			return true;
		}
		if (key == InputConstants.KEY_ESCAPE) {
			if (page != null) openPage(null);
			else close();
			return true;
		}
		if (key == InputConstants.KEY_BACKSPACE) {
			if (page != null) {
				openPage(null);
			} else if (!search.isEmpty()) {
				searchFocus = true;
				search = search.substring(0, search.length() - 1);
				scrollTarget = 0;
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean charTyped(int codepoint) {
		if (closing || !Character.isValidCodePoint(codepoint) || Character.isISOControl(codepoint)) return true;
		String ch = new String(Character.toChars(codepoint));
		if (renaming >= 0) {
			if (renameFresh) renameText = "";
			renameFresh = false;
			if (renameText.length() < 24) renameText += ch;
		} else if (searchFocus) {
			if (search.length() < 32) search += ch;
			scrollTarget = 0;
		} else if (page == null && Character.isLetterOrDigit(codepoint)) {
			searchFocus = true;
			search += ch;
			scrollTarget = 0;
		}
		return true;
	}

	@Override
	public boolean openKeyPressed() {
		if (capturing != null) return false;
		if (renaming >= 0 || searchFocus) return false;
		close();
		return true;
	}

	@Override
	public void removed() {
		commitRename();
		menu.save();
	}
}
