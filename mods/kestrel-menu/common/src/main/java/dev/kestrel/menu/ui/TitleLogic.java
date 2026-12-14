package dev.kestrel.menu.ui;

import dev.kestrel.menu.content.RemoteContent;
import dev.kestrel.menu.feature.gameplay.TitleScreenFeature;
import dev.kestrel.menu.platform.Canvas;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;

/** Kestrel's start screen: big buttons over the moving background, the time and your name. */
public final class TitleLogic extends ScreenKit {
	private static final String[] TIPS = {
		"Press Right Shift in a world to open the Kestrel Menu.",
		"Hold C to zoom. Scroll while zooming to zoom further.",
		"Edit HUD lets you drag your FPS, keystrokes and armour anywhere.",
		"Give any feature its own key in its options, like Fullbright.",
		"Draw your own crosshair: Crosshair, then Shape: Custom.",
		"Profiles keep different setups. Make one for building and one for PvP.",
		"FPS Saver turns off clouds and extra particles for more frames.",
	};

	private final int tipStart = (int) (Math.random() * 1000);

	private static String version() {
		return FabricLoader.getInstance()
			.getModContainer("minecraft")
			.map(mod -> mod.getMetadata().getVersion().getFriendlyString())
			.orElse("");
	}

	private Screen self() {
		return menu.platform().currentScreen();
	}

	@Override
	protected void draw(Canvas c) {
		TitleScreenFeature f = screens();
		RemoteContent content = RemoteContent.get();
		String side = f.get(f.side);
		int w = 236;
		int left = switch (side) {
			case "Middle" -> (vw - w) / 2;
			case "Right" -> vw - w - 36;
			default -> 36;
		};

		// A soft dark band behind the buttons so they read well over any background.
		int band = Math.min(vw, 330);
		float bandIn = fade(0, 0.6f);
		if (!side.equals("Middle")) {
			for (int i = 0; i < 22; i++) {
				float k = 0.72f * (1 - i / 22f) * bandIn;
				int x0 = band * i / 22;
				int x1 = band * (i + 1) / 22;
				if (side.equals("Right")) {
					c.fill(vw - x1, 0, vw - x0, vh, Draw.alpha(0xFF0B0B0F, k));
				} else {
					c.fill(x0, 0, x1, vh, Draw.alpha(0xFF0B0B0F, k));
				}
			}
		}

		int logoY = Math.max(24, vh / 2 - 150);
		float logoIn = fade(0, 0.7f);
		String titleChoice = f.get(f.title);
		String big = !content.title.isEmpty() && titleChoice.equals("Minecraft") ? content.title : switch (titleChoice) {
			case "Kestrel" -> "KESTREL";
			case "Your name" -> Minecraft.getInstance().getUser().getName().toUpperCase(Locale.ROOT);
			case "Hidden" -> "";
			default -> "MINECRAFT";
		};
		String small = !content.subtitle.isEmpty() ? content.subtitle : "with Kestrel";
		if (f.get(f.version)) small += "  ·  " + version();
		c.pose().pushMatrix();
		c.pose().translate((1 - logoIn) * -20, 0);
		int y = logoY;
		if (!big.isEmpty()) {
			int tw = Math.round(c.textWidth(big) * 2.5f) + 36;
			int tx = side.equals("Middle") ? (vw - tw) / 2 : side.equals("Right") ? left + w - tw : left;
			c.icon("kestrel", tx, logoY, 28, Draw.alpha(0xFFFFFFFF, logoIn));
			Draw.scaledText(c, big, tx + 36, logoY + 2, 2.5f, Draw.alpha(0xFFFFFFFF, logoIn), true);
			c.text(small, tx + 37, logoY + 25, Draw.alpha(MenuLogic.MUTED, logoIn), false);
			y += 52;
		} else {
			y += 8;
		}
		c.pose().popMatrix();

		boolean descriptions = f.get(f.descriptions);
		y = bigButton(c, 0, left, y, w, "singleplayer", "Singleplayer", "Play on your own worlds", descriptions,
			() -> menu.platform().setScreen(new SelectWorldScreen(self())));
		y = bigButton(c, 1, left, y, w, "multiplayer", "Multiplayer", "Join a server with friends", descriptions,
			() -> menu.platform().setScreen(new JoinMultiplayerScreen(self())));
		y = bigButton(c, 2, left, y, w, "kestrel", "Kestrel Menu", "HUD, zoom, crosshair and more", descriptions,
			menu::openMenu);
		y = bigButton(c, 3, left, y, w, "settings", "Options", "Video, sound and controls", descriptions,
			() -> menu.platform().setScreen(new OptionsScreen(self(), Minecraft.getInstance().options)));
		int half = (w - 8) / 2;
		button(c, "classic", left, y, half, 24, "classic", "Minecraft's screen", false, fade(0.34f, 0.55f), menu::useClassicStart);
		button(c, "quit", left + half + 8, y, half, 24, "quit", "Quit game", false, fade(0.4f, 0.55f), () -> Minecraft.getInstance().stop());
		y += 34;

		// The sponsor card sits under the buttons, clearly marked.
		RemoteContent.Sponsor sponsor = content.sponsorFor("start");
		if (sponsor != null) {
			sponsorCard(c, sponsor, left, y, w, vh - 40 - y);
			dev.kestrel.menu.content.SponsorStats.view(content, sponsor);
		}

		// Top corner: the time and who is playing.
		float cornerIn = fade(0.15f, 0.7f);
		boolean rightCorner = !side.equals("Right");
		int edge = rightCorner ? vw - 28 : 28;
		int ty = 24;
		if (f.get(f.clock) || f.get(f.date)) {
			LocalDateTime time = LocalDateTime.now();
			if (f.get(f.clock)) {
				String clock = time.format(DateTimeFormatter.ofPattern("HH:mm"));
				float cw = c.textWidth(clock) * 2.5f;
				Draw.scaledText(c, clock, rightCorner ? edge - cw : edge, ty, 2.5f, Draw.alpha(0xFFFFFFFF, cornerIn), true);
				ty += 26;
			}
			if (f.get(f.date)) {
				String date = time.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH));
				c.text(date, rightCorner ? edge - c.textWidth(date) : edge, ty, Draw.alpha(MenuLogic.MUTED, cornerIn), true);
				ty += 18;
			}
		}
		if (f.get(f.name)) {
			String name = Minecraft.getInstance().getUser().getName();
			int nw = c.textWidth(name) + 34;
			int nx = rightCorner ? edge - nw : edge;
			Draw.round(c, nx, ty, nx + nw, ty + 22, 11, Draw.alpha(0xC0141418, cornerIn));
			Draw.round(c, nx + 4, ty + 4, nx + 18, ty + 18, 7, Draw.alpha(MenuLogic.ACCENT, cornerIn));
			String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
			Draw.centered(c, initial, nx + 11, ty + 7, Draw.alpha(0xFFFFFFFF, cornerIn));
			c.text(name, nx + 24, ty + 7, Draw.alpha(0xFFFFFFFF, cornerIn), false);
		}

		// Top middle: the newest announcement from the admin app, if one is meant for this screen.
		if (!content.announcements.isEmpty()) announcement(c, content.announcements.get(0));

		// Bottom: a tip that changes every few seconds, gently cross-fading.
		if (f.get(f.tips)) {
			List<String> tips = new ArrayList<>(content.tips);
			if (tips.isEmpty()) tips.addAll(List.of(TIPS));
			float cycle = elapsed / 7f;
			String tip = tips.get((tipStart + (int) cycle) % tips.size());
			float within = cycle - (int) cycle;
			float tipAlpha = Math.min(1, Math.min(within * 7f, (1 - within) * 7f)) * fade(0.4f, 0.6f);
			int tipY = vh - 26;
			int tx = side.equals("Middle") ? (vw - c.textWidth(tip) - 15) / 2 : 36;
			c.icon("bell", tx, tipY - 1, 10, Draw.alpha(MenuLogic.ACCENT, tipAlpha));
			c.text(tip, tx + 15, tipY, Draw.alpha(0xFFE6E6EC, tipAlpha), true);
		}
		String brand = "Kestrel Menu";
		c.text(brand, vw - 12 - c.textWidth(brand), vh - 14, 0x80FFFFFF, false);
	}

	private void announcement(Canvas c, RemoteContent.Announcement note) {
		float in = fade(0.3f, 0.6f);
		boolean link = !note.url().isEmpty();
		int buttonW = link ? Math.min(90, c.textWidth(note.button()) + 20) : 0;
		int w = Math.min(Math.max(200, vw - 320), 440);
		int x = (vw - w) / 2;
		int y = 10;
		int h = note.text().isEmpty() ? 22 : 32;
		Draw.round(c, x, y, x + w, y + h, 8, Draw.alpha(0xD0141418, in));
		Draw.round(c, x, y + 4, x + 3, y + h - 4, 1, Draw.alpha(note.color(), in));
		c.icon("bell", x + 9, y + 6, 10, Draw.alpha(note.color(), in));
		int textW = w - 32 - (link ? buttonW + 8 : 0);
		c.text(Draw.ellipsize(c, note.title(), textW), x + 24, y + 7, Draw.alpha(0xFFFFFFFF, in), false);
		if (!note.text().isEmpty()) {
			c.text(Draw.ellipsize(c, note.text(), textW), x + 24, y + 19, Draw.alpha(0xFFB0B0BA, in), false);
		}
		if (link) {
			button(c, "announcement-link", x + w - buttonW - 6, y + (h - 18) / 2, buttonW, 18, null, Draw.ellipsize(c, note.button(), buttonW - 10), false, in, () -> {
				try {
					ConfirmLinkScreen.confirmLinkNow(self(), java.net.URI.create(note.url()));
				} catch (IllegalArgumentException ignored) {
					// A broken link is simply not opened.
				}
			});
		}
	}

	private void sponsorCard(Canvas c, RemoteContent.Sponsor sponsor, int x, int y, int w, int room) {
		float in = fade(0.5f, 0.6f);
		boolean hasButtons = !sponsor.url().isEmpty() || !sponsor.server().isEmpty();
		int fixed = 22 + (sponsor.text().isEmpty() ? 0 : 12) + (hasButtons ? 30 : 0);
		// The description gets the lines that fit on screen, up to four.
		List<String> lines = new ArrayList<>();
		for (String paragraph : sponsor.description().split("\n")) {
			if (!paragraph.isBlank()) lines.addAll(Draw.wrap(c, paragraph.trim(), w - 24));
		}
		int maxLines = Math.max(0, Math.min(4, (room - fixed) / 10));
		if (lines.size() > maxLines) {
			lines = new ArrayList<>(lines.subList(0, maxLines));
			if (!lines.isEmpty()) {
				int last = lines.size() - 1;
				lines.set(last, Draw.ellipsize(c, lines.get(last) + "…", w - 24));
			}
		}
		int h = fixed + lines.size() * 10 + (lines.isEmpty() ? 0 : 4);
		Draw.round(c, x, y, x + w, y + h, radius(7), Draw.alpha(0xC8141418, in));
		Draw.round(c, x, y + 6, x + 3, y + h - 6, 1, Draw.alpha(sponsor.color(), in));
		String tag = "Sponsored";
		int tagW = c.textWidth(tag) + 8;
		Draw.round(c, x + w - tagW - 6, y + 6, x + w - 6, y + 17, 3, Draw.alpha(Draw.mix(0x40FFFFFF, sponsor.color(), 0.45f), in));
		c.text(tag, x + w - tagW - 2, y + 8, Draw.alpha(0xFFFFFFFF, in), false);
		c.text(Draw.ellipsize(c, sponsor.name(), w - tagW - 30), x + 12, y + 8, Draw.alpha(0xFFFFFFFF, in), false);
		int ty = y + 22;
		if (!sponsor.text().isEmpty()) {
			c.text(Draw.ellipsize(c, sponsor.text(), w - 24), x + 12, ty, Draw.alpha(0xFFD8D8E0, in), false);
			ty += 12;
		}
		if (!lines.isEmpty()) ty += 2;
		for (String line : lines) {
			c.text(line, x + 12, ty, Draw.alpha(MenuLogic.MUTED, in), false);
			ty += 10;
		}
		if (!hasButtons) return;
		int by = y + h - 28;
		boolean both = !sponsor.url().isEmpty() && !sponsor.server().isEmpty();
		int bw = both ? (w - 32) / 2 : w - 24;
		int bx = x + 12;
		if (!sponsor.url().isEmpty()) {
			button(c, "sponsor-link", bx, by, bw, 20, null, Draw.ellipsize(c, sponsor.button(), bw - 12), false, in, () -> {
				dev.kestrel.menu.content.SponsorStats.click(RemoteContent.get(), sponsor);
				try {
					ConfirmLinkScreen.confirmLinkNow(self(), java.net.URI.create(sponsor.url()));
				} catch (IllegalArgumentException e) {
					menu.say("That link doesn't work", false);
				}
			});
			bx += bw + 8;
		}
		if (!sponsor.server().isEmpty()) {
			button(c, "sponsor-join", bx, by, bw, 20, "multiplayer", "Join server", true, in, () -> join(sponsor));
		}
	}

	private void join(RemoteContent.Sponsor sponsor) {
		dev.kestrel.menu.content.SponsorStats.join(RemoteContent.get(), sponsor);
		if (!net.minecraft.client.multiplayer.resolver.ServerAddress.isValidAddress(sponsor.server())) {
			menu.say("That address doesn't look right", false);
			return;
		}
		net.minecraft.client.multiplayer.ServerData data = new net.minecraft.client.multiplayer.ServerData(sponsor.name(), sponsor.server(), net.minecraft.client.multiplayer.ServerData.Type.OTHER);
		net.minecraft.client.gui.screens.ConnectScreen.startConnecting(self(), Minecraft.getInstance(), net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(sponsor.server()), data, false, null);
	}

	private int bigButton(Canvas c, int index, int x, int y, int w, String icon, String label, String sub, boolean showSub, Runnable action) {
		int h = showSub ? 36 : 26;
		float in = fade(0.1f + index * 0.06f, 0.55f);
		boolean hv = in > 0.9f && hover(x, y, x + w, y + h);
		float t = motion.to("big" + index, hv);
		c.pose().pushMatrix();
		c.pose().translate((1 - in) * -28 + t * 4, 0);
		int bg = Draw.mix(panel(0.82f), Draw.mix(panel(0.95f), 0xFF3A3A48, 0.45f), t);
		Draw.round(c, x, y, x + w, y + h, Math.min(h / 2, radius(8)), Draw.alpha(bg, in));
		if (!screens().get(screens().buttons).equals("Round")) {
			Draw.round(c, x, y + 8 - Math.round(t * 4), x + 3, y + h - 8 + Math.round(t * 4), 1, Draw.alpha(MenuLogic.ACCENT, in * (0.35f + 0.65f * t)));
		}
		c.icon(icon, x + 13, y + (h - 16) / 2, 16, Draw.alpha(Draw.mix(0xFFE6E6EC, MenuLogic.ACCENT, t), in));
		c.text(label, x + 40, showSub ? y + 8 : y + 9, Draw.alpha(0xFFFFFFFF, in), false);
		if (showSub) c.text(sub, x + 40, y + 20, Draw.alpha(MenuLogic.MUTED, in), false);
		c.pose().popMatrix();
		if (in > 0.5f) hit(x, y, x + w, y + h, () -> {
			menu.click();
			action.run();
		});
		return y + h + 6;
	}

	@Override
	public boolean closeOnEscape() {
		return false;
	}
}
