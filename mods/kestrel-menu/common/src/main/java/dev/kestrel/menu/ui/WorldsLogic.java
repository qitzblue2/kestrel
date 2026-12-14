package dev.kestrel.menu.ui;

import dev.kestrel.menu.platform.Canvas;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;

/** Kestrel's list of single-player worlds: big rows with Play, Edit and Delete. */
public final class WorldsLogic extends ScreenKit {
	private static final int ROW_H = 40;
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);

	private final Screen parent;
	private final Field search = new Field("Search worlds", 40);
	private List<LevelSummary> worlds;
	private String error;
	private String selected;
	private String confirmDelete;

	public WorldsLogic(Screen parent) {
		this.parent = parent;
		load();
	}

	private void load() {
		Minecraft mc = Minecraft.getInstance();
		try {
			LevelStorageSource source = mc.getLevelSource();
			source.loadLevelSummaries(source.findLevelCandidates()).whenComplete((list, problem) -> mc.execute(() -> {
				if (problem != null) {
					error = "Could not read your worlds.";
					worlds = List.of();
				} else {
					List<LevelSummary> sorted = new ArrayList<>(list);
					sorted.sort((a, b) -> Long.compare(b.getLastPlayed(), a.getLastPlayed()));
					worlds = sorted;
				}
			}));
		} catch (Exception e) {
			error = "Could not read your worlds.";
			worlds = List.of();
		}
	}

	private Screen self() {
		return menu.platform().currentScreen();
	}

	@Override
	protected void draw(Canvas c) {
		int w = Math.min(520, vw - 40);
		int x0 = (vw - w) / 2;
		int x1 = x0 + w;
		float in = fade(0, 0.5f);
		c.pose().pushMatrix();
		c.pose().translate(0, (1 - in) * 12);

		// Header: back, title, search.
		int y = 18;
		button(c, "back", x0, y, 70, 22, "back", "Back", false, in, () -> menu.platform().setScreen(parent));
		Draw.scaledText(c, "Your worlds", x0 + 82, y + 3, 1.6f, Draw.alpha(0xFFFFFFFF, in), true);
		field(c, search, x1 - 150, y + 1, 150);
		y += 34;

		// The list.
		int listBottom = vh - 48;
		List<LevelSummary> shown = new ArrayList<>();
		if (worlds != null) {
			String q = search.text.trim().toLowerCase(Locale.ROOT);
			for (LevelSummary world : worlds) {
				if (q.isEmpty() || world.getLevelName().toLowerCase(Locale.ROOT).contains(q) || world.getLevelId().toLowerCase(Locale.ROOT).contains(q)) shown.add(world);
			}
		}
		maxScroll = Math.max(0, shown.size() * (ROW_H + 6) - (listBottom - y));
		scrollTarget = Math.min(scrollTarget, maxScroll);
		clip(c, x0 - 4, y, x1 + 8, listBottom);
		int ry = y - Math.round(scroll);
		for (int i = 0; i < shown.size(); i++) {
			if (ry + ROW_H >= y && ry <= listBottom) row(c, shown.get(i), i, x0, ry, x1);
			ry += ROW_H + 6;
		}
		unclip(c);
		scrollbar(c, x1 + 4, y, listBottom);
		if (worlds == null) {
			Draw.centered(c, "Loading your worlds...", vw / 2, y + 30, MenuLogic.MUTED);
		} else if (error != null) {
			Draw.centered(c, error, vw / 2, y + 30, 0xFFFF8080);
		} else if (shown.isEmpty()) {
			Draw.centered(c, worlds.isEmpty() ? "No worlds yet. Make your first one below!" : "No world has that name.", vw / 2, y + 30, MenuLogic.MUTED);
		}

		// Footer.
		int fy = vh - 36;
		int bw = (w - 16) / 3;
		button(c, "create", x0, fy, bw, 24, "plus", "New world", true, in, () -> CreateWorldScreen.openFresh(Minecraft.getInstance(), () -> menu.platform().setScreen(self())));
		LevelSummary chosen = find(selected);
		boolean canPlay = chosen != null && !chosen.isDisabled();
		button(c, "play", x0 + bw + 8, fy, bw, 24, "singleplayer", canPlay ? "Play " + Draw.ellipsize(c, chosen.getLevelName(), bw - 60) : "Pick a world", canPlay, canPlay ? in : in * 0.5f, () -> {
			if (canPlay) play(chosen);
		});
		button(c, "classic", x0 + 2 * (bw + 8), fy, bw, 24, "classic", "Minecraft's list", false, in, () -> menu.useClassicWorlds(parent));
		c.pose().popMatrix();
	}

	private LevelSummary find(String id) {
		if (id == null || worlds == null) return null;
		for (LevelSummary world : worlds) if (world.getLevelId().equals(id)) return world;
		return null;
	}

	private void row(Canvas c, LevelSummary world, int index, int x0, int y, int x1) {
		float in = fade(0.05f + Math.min(index, 8) * 0.04f, 0.45f);
		boolean isSelected = world.getLevelId().equals(selected);
		boolean hv = hover(x0, y, x1, y + ROW_H);
		float t = motion.to("world" + world.getLevelId(), hv || isSelected);
		c.pose().pushMatrix();
		c.pose().translate((1 - in) * 20, 0);
		Draw.round(c, x0, y, x1, y + ROW_H, radius(7), Draw.alpha(Draw.mix(panel(0.78f), Draw.mix(panel(0.95f), 0xFF3A3A48, 0.5f), t), in));
		if (isSelected) Draw.outline(c, x0, y, x1, y + ROW_H, radius(7), MenuLogic.ACCENT);
		// A coloured tile with the world's first letter instead of the world picture.
		int hue = Math.abs(world.getLevelId().hashCode());
		int tile = java.awt.Color.HSBtoRGB((hue % 360) / 360f, 0.45f, 0.65f) | 0xFF000000;
		Draw.round(c, x0 + 6, y + 6, x0 + 34, y + 34, radius(5), Draw.alpha(tile, in));
		String name = world.getLevelName().isEmpty() ? world.getLevelId() : world.getLevelName();
		Draw.scaledText(c, name.substring(0, 1).toUpperCase(Locale.ROOT), x0 + 15, y + 12, 2f, Draw.alpha(0xFFFFFFFF, in), true);
		int textX = x0 + 44;
		int buttonsW = 150;
		c.text(Draw.ellipsize(c, name, x1 - textX - buttonsW - 10), textX, y + 8, Draw.alpha(0xFFFFFFFF, in), false);
		String mode = world.isHardcore() ? "Hardcore" : world.getGameMode().getName();
		mode = mode.substring(0, 1).toUpperCase(Locale.ROOT) + mode.substring(1);
		String played = world.getLastPlayed() > 0 ? DATE.format(Instant.ofEpochMilli(world.getLastPlayed()).atZone(ZoneId.systemDefault())) : "Never played";
		String info = mode + (world.hasCommands() ? " · Cheats" : "") + " · " + played;
		c.text(Draw.ellipsize(c, info, x1 - textX - buttonsW - 10), textX, y + 22, Draw.alpha(world.isDisabled() ? 0xFFFF8080 : MenuLogic.MUTED, in), false);
		c.pose().popMatrix();

		hit(x0, y, x1 - buttonsW, y + ROW_H, () -> {
			if (world.getLevelId().equals(selected) && !world.isDisabled()) {
				play(world);
			} else {
				selected = world.getLevelId();
				confirmDelete = null;
			}
		});
		int bx = x1 - buttonsW;
		button(c, "play" + world.getLevelId(), bx, y + 9, 46, 22, null, "Play", true, in, () -> play(world));
		button(c, "edit" + world.getLevelId(), bx + 50, y + 9, 46, 22, null, "Edit", false, in, () -> edit(world));
		boolean confirming = world.getLevelId().equals(confirmDelete);
		button(c, "del" + world.getLevelId(), bx + 100, y + 9, 46, 22, null, confirming ? "Sure?" : "Delete", false, in, () -> {
			if (confirming) delete(world);
			else confirmDelete = world.getLevelId();
		});
	}

	private void play(LevelSummary world) {
		if (world.isDisabled()) return;
		if (world.requiresManualConversion() || !world.isCompatible() || world.isLocked()) {
			// Minecraft's own list knows how to explain upgrades, backups and locked worlds.
			menu.platform().setScreen(new SelectWorldScreen(parent));
			return;
		}
		Screen back = self();
		Minecraft.getInstance().createWorldOpenFlows().openWorld(world.getLevelId(), () -> menu.platform().setScreen(back));
	}

	private void edit(LevelSummary world) {
		Minecraft mc = Minecraft.getInstance();
		Screen back = self();
		try {
			LevelStorageSource.LevelStorageAccess access = mc.getLevelSource().validateAndCreateAccess(world.getLevelId());
			menu.platform().setScreen(EditWorldScreen.create(mc, access, saved -> {
				access.safeClose();
				menu.platform().setScreen(menu.platform().createScreen(new WorldsLogic(parent)));
			}));
		} catch (Exception e) {
			menu.say("Could not open " + world.getLevelName(), false);
			menu.platform().setScreen(back);
		}
	}

	private void delete(LevelSummary world) {
		try (LevelStorageSource.LevelStorageAccess access = Minecraft.getInstance().getLevelSource().createAccess(world.getLevelId())) {
			access.deleteLevel();
			menu.say("Deleted " + world.getLevelName(), false);
		} catch (Exception e) {
			menu.say("Could not delete " + world.getLevelName(), false);
		}
		confirmDelete = null;
		selected = null;
		worlds = null;
		load();
	}

	@Override
	public boolean keyPressed(int key, int modifiers) {
		if (super.keyPressed(key, modifiers)) return true;
		if (key == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
			menu.platform().setScreen(parent);
			return true;
		}
		return false;
	}

	@Override
	public boolean closeOnEscape() {
		return false;
	}
}
