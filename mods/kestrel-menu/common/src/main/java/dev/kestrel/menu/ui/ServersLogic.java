package dev.kestrel.menu.ui;

import dev.kestrel.menu.content.RemoteContent;
import dev.kestrel.menu.platform.Canvas;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.server.network.EventLoopGroupHolder;

/** Kestrel's server list: featured servers first, then yours, each with its ping and players. */
public final class ServersLogic extends ScreenKit {
	private static final int ROW_H = 40;
	private static final ExecutorService PINGS = Executors.newFixedThreadPool(4, runnable -> {
		Thread thread = new Thread(runnable, "Kestrel server ping");
		thread.setDaemon(true);
		return thread;
	});

	private record Entry(ServerData data, RemoteContent.Server featured, int savedIndex) {}

	private final Screen parent;
	private final ServerList saved;
	private final ServerStatusPinger pinger = new ServerStatusPinger();
	private final Map<ServerData, Boolean> pinged = new IdentityHashMap<>();
	private final List<ServerData> featured = new ArrayList<>();
	private final List<RemoteContent.Server> featuredInfo = new ArrayList<>();
	private final Field name = new Field("Server name", 40);
	private final Field address = new Field("Address, like play.example.com", 120);
	private boolean adding;
	private ServerData confirmDelete;

	public ServersLogic(Screen parent) {
		this.parent = parent;
		this.saved = new ServerList(Minecraft.getInstance());
		saved.load();
		for (RemoteContent.Server server : RemoteContent.get().servers) {
			featured.add(new ServerData(server.name(), server.address(), ServerData.Type.OTHER));
			featuredInfo.add(server);
		}
	}

	private Screen self() {
		return menu.platform().currentScreen();
	}

	private List<Entry> entries() {
		List<Entry> list = new ArrayList<>();
		for (int i = 0; i < featured.size(); i++) list.add(new Entry(featured.get(i), featuredInfo.get(i), -1));
		for (int i = 0; i < saved.size(); i++) list.add(new Entry(saved.get(i), null, i));
		return list;
	}

	private void ping(ServerData data) {
		if (pinged.containsKey(data)) return;
		pinged.put(data, true);
		data.ping = -2;
		data.motd = net.minecraft.network.chat.Component.literal("Checking...");
		PINGS.submit(() -> {
			try {
				pinger.pingServer(data, () -> {}, () -> {}, EventLoopGroupHolder.remote(false));
			} catch (Exception e) {
				data.ping = -1;
				data.motd = net.minecraft.network.chat.Component.literal("Can't reach this server");
			}
		});
	}

	@Override
	protected void draw(Canvas c) {
		pinger.tick();
		int w = Math.min(560, vw - 40);
		int x0 = (vw - w) / 2;
		int x1 = x0 + w;
		float in = fade(0, 0.5f);
		c.pose().pushMatrix();
		c.pose().translate(0, (1 - in) * 12);

		int y = 18;
		button(c, "back", x0, y, 70, 22, "back", "Back", false, in, () -> menu.platform().setScreen(parent));
		Draw.scaledText(c, "Servers", x0 + 82, y + 3, 1.6f, Draw.alpha(0xFFFFFFFF, in), true);
		button(c, "refresh", x1 - 90, y, 90, 22, "reset", "Refresh", false, in, () -> {
			pinged.clear();
			pinger.removeAll();
		});
		y += 34;

		int formH = adding ? 58 : 0;
		int listBottom = vh - 48 - formH;
		List<Entry> list = entries();
		maxScroll = Math.max(0, list.size() * (ROW_H + 6) - (listBottom - y));
		scrollTarget = Math.min(scrollTarget, maxScroll);
		clip(c, x0 - 4, y, x1 + 8, listBottom);
		int ry = y - Math.round(scroll);
		for (int i = 0; i < list.size(); i++) {
			if (ry + ROW_H >= y && ry <= listBottom) {
				ping(list.get(i).data());
				row(c, list.get(i), i, x0, ry, x1);
			}
			ry += ROW_H + 6;
		}
		unclip(c);
		scrollbar(c, x1 + 4, y, listBottom);
		if (list.isEmpty()) Draw.centered(c, "No servers yet. Add one below!", vw / 2, y + 30, MenuLogic.MUTED);

		if (adding) {
			int fy = listBottom + 6;
			Draw.round(c, x0, fy, x1, fy + formH - 8, radius(7), panel(0.9f));
			int half = (w - 30) / 2;
			field(c, name, x0 + 8, fy + 8, half - 40);
			field(c, address, x0 + half - 24, fy + 8, half + 40);
			String problem = address.text.isBlank() ? "Type the server's address." : !ServerAddress.isValidAddress(address.text.trim()) ? "That address doesn't look right." : null;
			c.text(problem == null ? "Save it to your list, or just join it once." : problem, x0 + 10, fy + 34, problem == null ? MenuLogic.MUTED : 0xFFFF9C80, false);
			if (problem == null) {
				button(c, "join-once", x1 - 172, fy + 30, 80, 18, null, "Join once", false, in, () -> join(new ServerData(name(), address.text.trim(), ServerData.Type.OTHER)));
				button(c, "save", x1 - 88, fy + 30, 80, 18, null, "Save", true, in, this::saveNew);
			}
		}

		int fy = vh - 36;
		int bw = (w - 16) / 3;
		button(c, "add", x0, fy, bw, 24, "plus", adding ? "Close" : "Add a server", !adding, in, () -> {
			adding = !adding;
			focus = adding ? address : null;
		});
		button(c, "menu", x0 + bw + 8, fy, bw, 24, "kestrel", "Kestrel Menu", false, in, menu::openMenu);
		button(c, "classic", x0 + 2 * (bw + 8), fy, bw, 24, "classic", "Minecraft's list", false, in, () -> menu.useClassicServers(parent));
		c.pose().popMatrix();
	}

	private String name() {
		return name.text.isBlank() ? address.text.trim() : name.text.trim();
	}

	private void saveNew() {
		saved.add(new ServerData(name(), address.text.trim(), ServerData.Type.OTHER), false);
		saved.save();
		menu.say("Saved " + name(), true);
		name.text = "";
		address.text = "";
		adding = false;
		focus = null;
	}

	@Override
	protected void submit(Field field) {
		if (field == name) {
			focus = address;
		} else if (field == address && ServerAddress.isValidAddress(address.text.trim())) {
			saveNew();
		}
	}

	private void row(Canvas c, Entry entry, int index, int x0, int y, int x1) {
		ServerData data = entry.data();
		float in = fade(0.05f + Math.min(index, 8) * 0.04f, 0.45f);
		boolean hv = hover(x0, y, x1, y + ROW_H);
		float t = motion.to("server" + System.identityHashCode(data), hv);
		c.pose().pushMatrix();
		c.pose().translate((1 - in) * 20, 0);
		Draw.round(c, x0, y, x1, y + ROW_H, radius(7), Draw.alpha(Draw.mix(panel(0.78f), Draw.mix(panel(0.95f), 0xFF3A3A48, 0.5f), t), in));
		boolean sponsored = entry.featured() != null && entry.featured().sponsored();
		if (entry.featured() != null) Draw.round(c, x0, y + 6, x0 + 3, y + ROW_H - 6, 1, Draw.alpha(MenuLogic.ACCENT, in));
		int hue = Math.abs(data.ip.hashCode());
		int tile = java.awt.Color.HSBtoRGB((hue % 360) / 360f, 0.45f, 0.6f) | 0xFF000000;
		Draw.round(c, x0 + 8, y + 6, x0 + 36, y + 34, radius(5), Draw.alpha(tile, in));
		String title = data.name == null || data.name.isEmpty() ? data.ip : data.name;
		Draw.scaledText(c, title.substring(0, 1).toUpperCase(java.util.Locale.ROOT), x0 + 17, y + 12, 2f, Draw.alpha(0xFFFFFFFF, in), true);

		int textX = x0 + 46;
		int buttonsW = entry.savedIndex() >= 0 ? 100 : 50;
		int right = x1 - buttonsW - 10;
		// Ping and players on the right of the text.
		String status;
		int statusColor;
		if (data.ping == -2 || data.ping == 0 && data.players == null) {
			status = "...";
			statusColor = MenuLogic.MUTED;
		} else if (data.ping < 0) {
			status = "Offline";
			statusColor = 0xFFFF8080;
		} else {
			status = data.ping + " ms";
			statusColor = data.ping < 80 ? 0xFF5CD68A : data.ping < 160 ? 0xFFE8C547 : 0xFFFF8F5A;
		}
		String players = data.players != null ? data.players.online() + "/" + data.players.max() : "";
		int sw = Math.max(c.textWidth(status), c.textWidth(players));
		c.text(status, right - c.textWidth(status), y + 8, Draw.alpha(statusColor, in), false);
		if (!players.isEmpty()) c.text(players, right - c.textWidth(players), y + 22, Draw.alpha(MenuLogic.MUTED, in), false);
		int textRight = right - sw - 10;
		String label = title;
		if (sponsored) label = title;
		c.text(Draw.ellipsize(c, label, textRight - textX - (sponsored ? 62 : entry.featured() != null ? 54 : 0)), textX, y + 8, Draw.alpha(0xFFFFFFFF, in), false);
		if (entry.featured() != null) {
			String tag = sponsored ? "Sponsored" : "Featured";
			int tx = textX + Math.min(c.textWidth(label), textRight - textX - 62) + 6;
			int tw = c.textWidth(tag) + 8;
			Draw.round(c, tx, y + 6, tx + tw, y + 17, 3, Draw.alpha(sponsored ? 0x50FFFFFF : Draw.alpha(MenuLogic.ACCENT, 0.4f), in));
			c.text(tag, tx + 4, y + 8, Draw.alpha(0xFFFFFFFF, in), false);
		}
		String motd = entry.featured() != null && !entry.featured().text().isEmpty() ? entry.featured().text() : data.motd != null ? data.motd.getString().replace('\n', ' ') : data.ip;
		c.text(Draw.ellipsize(c, motd, textRight - textX), textX, y + 22, Draw.alpha(MenuLogic.MUTED, in), false);
		c.pose().popMatrix();

		hit(x0, y, x1 - buttonsW, y + ROW_H, () -> join(data));
		int bx = x1 - buttonsW;
		button(c, "join" + System.identityHashCode(data), bx, y + 9, 46, 22, null, "Join", true, in, () -> join(data));
		if (entry.savedIndex() >= 0) {
			boolean confirming = confirmDelete == data;
			button(c, "del" + System.identityHashCode(data), bx + 50, y + 9, 46, 22, null, confirming ? "Sure?" : "Remove", false, in, () -> {
				if (confirming) {
					saved.remove(data);
					saved.save();
					confirmDelete = null;
					menu.say("Removed " + title, false);
				} else {
					confirmDelete = data;
				}
			});
		}
	}

	private void join(ServerData data) {
		if (!ServerAddress.isValidAddress(data.ip)) {
			menu.say("That address doesn't look right", false);
			return;
		}
		ConnectScreen.startConnecting(self(), Minecraft.getInstance(), ServerAddress.parseString(data.ip), data, false, null);
	}

	@Override
	public void removed() {
		pinger.removeAll();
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
