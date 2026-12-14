package dev.kestrel.menu.ui;

import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.gameplay.TitleScreenFeature;
import dev.kestrel.menu.feature.hud.SessionHud;
import dev.kestrel.menu.platform.Canvas;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;

/**
 * Kestrel's game menu, shown when you press Escape in a world: big buttons on one side, and on the
 * other a card about this session with quick switches for your Kestrel features.
 */
public final class PauseLogic extends ScreenKit {
	private static final int SIDE_W = 214;
	private static final int PANEL_W = 206;

	private Screen self() {
		return menu.platform().currentScreen();
	}

	private static Minecraft mc() {
		return Minecraft.getInstance();
	}

	private void open(Screen screen) {
		menu.platform().setScreen(screen);
	}

	@Override
	protected void draw(Canvas c) {
		Minecraft mc = mc();
		if (mc.player == null) {
			menu.platform().setScreen(null);
			return;
		}
		TitleScreenFeature f = screens();
		boolean wide = vw >= 36 + SIDE_W + 24 + PANEL_W + 36;
		String side = f.get(f.side);
		int left = !wide || side.equals("Middle") ? (wide ? 36 : (vw - SIDE_W) / 2) : side.equals("Right") ? vw - 36 - SIDE_W : 36;
		int panelX = left == 36 ? vw - 36 - PANEL_W : 36;

		// Heading: what is paused.
		float headIn = fade(0, 0.5f);
		int y = Math.max(20, vh / 2 - 128);
		c.text("Game paused", left, y, Draw.alpha(MenuLogic.MUTED, headIn), false);
		Draw.scaledText(c, Draw.ellipsize(c, place(), Math.round(SIDE_W / 1.6f)), left, y + 12, 1.6f, Draw.alpha(0xFFFFFFFF, headIn), true);
		y += 38;

		y = wideButton(c, 0, left, y, "play", "Back to game", true, () -> menu.platform().setScreen(null));
		int half = (SIDE_W - 6) / 2;
		int i = 1;
		y = pair(c, i++, left, y, half,
			"settings", "Options", () -> open(new OptionsScreen(self(), mc.options)),
			"kestrel", "Kestrel Menu", menu::openMenu);
		y = pair(c, i++, left, y, half,
			"hud", "Edit HUD", () -> menu.openHudEditor(self(), null),
			"advancements", "Advancements", () -> open(new AdvancementsScreen(mc.player.connection.getAdvancements(), self())));
		Screen world = menu.platform().worldScreen(self());
		boolean online = !mc.isLocalServer();
		if (online) {
			y = pair(c, i++, left, y, half,
				"stats", "Statistics", () -> open(new StatsScreen(self(), mc.player.getStats())),
				"social", "Players", () -> open(new SocialInteractionsScreen(self())));
		} else if (world != null) {
			y = pair(c, i++, left, y, half,
				"stats", "Statistics", () -> open(new StatsScreen(self(), mc.player.getStats())),
				"lan", menu.platform().worldScreenLabel(), () -> open(menu.platform().worldScreen(self())));
		} else {
			y = wideButton(c, i++, left, y, "stats", "Statistics", false, () -> open(new StatsScreen(self(), mc.player.getStats())));
		}
		y += 6;
		y = pair(c, i++, left, y, half,
			"classic", "Classic menu", menu::useClassicPause,
			"disconnect", mc.isLocalServer() ? "Save and quit" : "Disconnect", this::leave);

		if (wide) infoPanel(c, panelX, Math.max(20, vh / 2 - 128));

		String brand = "Kestrel Menu";
		c.text(brand, vw - 12 - c.textWidth(brand), vh - 14, 0x80FFFFFF, false);
		String hint = "Esc: back to game";
		c.text(hint, (vw - c.textWidth(hint)) / 2, vh - 14, Draw.alpha(MenuLogic.MUTED, fade(0.4f, 0.6f)), false);
	}

	private void leave() {
		menu.platform().leaveWorld();
	}

	/** Where you are playing: the server's address, or the world's name. */
	private String place() {
		Minecraft mc = mc();
		var server = mc.getCurrentServer();
		if (!mc.isLocalServer() && server != null) return server.ip;
		var local = mc.getSingleplayerServer();
		if (local != null) return local.getWorldData().getLevelName();
		return "Minecraft";
	}

	private int wideButton(Canvas c, int index, int x, int y, String icon, String label, boolean primary, Runnable action) {
		float in = fade(0.06f + index * 0.05f, 0.45f);
		c.pose().pushMatrix();
		c.pose().translate((1 - in) * -20, 0);
		button(c, "w" + index, x, y, SIDE_W, primary ? 28 : 24, icon, label, primary, in, action);
		c.pose().popMatrix();
		return y + (primary ? 28 : 24) + 6;
	}

	private int pair(Canvas c, int index, int x, int y, int half, String iconA, String labelA, Runnable a, String iconB, String labelB, Runnable b) {
		float in = fade(0.06f + index * 0.05f, 0.45f);
		c.pose().pushMatrix();
		c.pose().translate((1 - in) * -20, 0);
		button(c, "a" + index, x, y, half, 24, iconA, Draw.ellipsize(c, labelA, half - 24), false, in, a);
		button(c, "b" + index, x + half + 6, y, half, 24, iconB, Draw.ellipsize(c, labelB, half - 24), false, in, b);
		c.pose().popMatrix();
		return y + 30;
	}

	/** The right-hand card: a few facts about this session, then quick switches. */
	private void infoPanel(Canvas c, int x, int top) {
		float in = fade(0.15f, 0.55f);
		Minecraft mc = mc();
		List<String[]> rows = new ArrayList<>();
		rows.add(new String[] {"session", "Playing for", SessionHud.format(System.currentTimeMillis() - menu.joinedAt(), false)});
		var connection = mc.getConnection();
		if (!mc.isLocalServer() && connection != null) {
			rows.add(new String[] {"players", "Players online", String.valueOf(connection.getOnlinePlayers().size())});
			var info = connection.getPlayerInfo(mc.player.getUUID());
			if (info != null) rows.add(new String[] {"ping", "Ping", info.getLatency() + " ms"});
		}
		var pos = mc.player.blockPosition();
		rows.add(new String[] {"coords", "Position", pos.getX() + ", " + pos.getY() + ", " + pos.getZ()});
		if (mc.level != null) {
			long day = menu.platform().dayTime(mc.level) / 24000L + 1;
			rows.add(new String[] {"day", "Day", String.format(Locale.ROOT, "%d", day)});
		}

		int infoH = 26 + rows.size() * 14;
		c.pose().pushMatrix();
		c.pose().translate((1 - in) * 20, 0);
		Draw.round(c, x, top, x + PANEL_W, top + infoH, radius(8), panel(0.82f * in));
		c.text("This session", x + 12, top + 9, Draw.alpha(0xFFFFFFFF, in), false);
		int ry = top + 24;
		for (String[] row : rows) {
			c.icon(row[0], x + 12, ry - 1, 10, Draw.alpha(MenuLogic.ACCENT, in));
			c.text(row[1], x + 27, ry, Draw.alpha(MenuLogic.MUTED, in), false);
			c.text(row[2], x + PANEL_W - 12 - c.textWidth(row[2]), ry, Draw.alpha(0xFFFFFFFF, in), false);
			ry += 14;
		}

		// Quick switches for every feature that can be switched.
		int sy = top + infoH + 8;
		int bottom = vh - 30;
		if (bottom - sy < 60) {
			c.pose().popMatrix();
			return;
		}
		Draw.round(c, x, sy, x + PANEL_W, bottom, radius(8), panel(0.82f * in));
		c.text("Quick switches", x + 12, sy + 9, Draw.alpha(0xFFFFFFFF, in), false);
		List<Feature> list = new ArrayList<>();
		for (Feature feature : menu.features()) {
			if (feature.alwaysOn() || feature.hidden() || feature instanceof TitleScreenFeature) continue;
			list.add(feature);
		}
		int chipW = (PANEL_W - 24 - 6) / 2;
		int listTop = sy + 24;
		int listBottom = bottom - 8;
		int rowsNeeded = (list.size() + 1) / 2;
		maxScroll = Math.max(0, rowsNeeded * 22 - (listBottom - listTop));
		scrollTarget = Math.min(scrollTarget, maxScroll);
		clip(c, x, listTop, x + PANEL_W, listBottom);
		for (int k = 0; k < list.size(); k++) {
			Feature feature = list.get(k);
			int cx = x + 12 + (k % 2) * (chipW + 6);
			int cy = listTop + (k / 2) * 22 - Math.round(scroll);
			if (cy + 18 < listTop || cy > listBottom) continue;
			chip(c, feature, cx, cy, chipW, in);
		}
		unclip(c);
		scrollbar(c, x + PANEL_W - 6, listTop, listBottom);
		c.pose().popMatrix();
	}

	private void chip(Canvas c, Feature feature, int x, int y, int w, float in) {
		boolean on = feature.enabled();
		boolean hv = hover(x, y, x + w, y + 18);
		float t = motion.to("chip" + feature.id, hv);
		float onT = motion.to("chipOn" + feature.id, on);
		int bg = Draw.mix(Draw.mix(0xFF1E1E25, 0xFF2A2A33, t), Draw.mix(MenuLogic.ACCENT, 0xFFFFFFFF, 0.1f * t), onT * 0.85f);
		Draw.round(c, x, y, x + w, y + 18, radius(5), Draw.alpha(bg, in));
		int text = Draw.mix(0xFFC8C8D0, 0xFFFFFFFF, Math.max(onT, t));
		c.icon(feature.icon, x + 5, y + 4, 10, Draw.alpha(text, in));
		c.text(Draw.ellipsize(c, feature.name, w - 22), x + 19, y + 5, Draw.alpha(text, in), false);
		hit(x, y, x + w, y + 18, () -> {
			menu.click();
			feature.setEnabled(!feature.enabled());
			menu.notice(feature.name + (feature.enabled() ? " on" : " off"), feature.enabled());
		});
	}

	@Override
	public boolean pausesGame() {
		return true;
	}
}
