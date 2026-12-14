package dev.kestrel.menu.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Sponsors, featured servers, tips and start-screen text that the Kestrel launcher writes into
 * {@code config/kestrel-menu-content.json} before the game starts. The mod never goes online for
 * this itself. A missing or broken file simply means nothing extra is shown.
 */
public final class RemoteContent {
	public record Sponsor(String id, String name, String text, String description, String url, String button, String server, int color, List<String> placements) {
		public boolean shows(String place) {
			return placements.isEmpty() || placements.contains(place);
		}
	}

	public record Server(String name, String address, String text, boolean sponsored) {}

	/** A note from the admin app shown on the start screen. {@code tone} is info, success or warning. */
	public record Announcement(String title, String text, String url, String button, String tone) {
		public int color() {
			return switch (tone) {
				case "success" -> 0xFF46C37B;
				case "warning" -> 0xFFF2B84B;
				default -> 0xFF5EA3F2;
			};
		}
	}

	private static final int MAX_ITEMS = 20;
	private static final int MAX_TEXT = 200;
	private static final int MAX_DESCRIPTION = 600;

	private static RemoteContent cached;
	private static long cachedStamp = Long.MIN_VALUE;

	public final List<Sponsor> sponsors;
	public final List<Server> servers;
	public final List<String> tips;
	public final List<Announcement> announcements;
	/** Where sponsor counts go, or empty when the admin hasn't set it up or the player turned it off. */
	public final String statsUrl;
	public final String title;
	public final String subtitle;

	private RemoteContent(List<Sponsor> sponsors, List<Server> servers, List<String> tips, String title, String subtitle, List<Announcement> announcements, String statsUrl) {
		this.announcements = announcements;
		this.statsUrl = statsUrl;
		this.sponsors = sponsors;
		this.servers = servers;
		this.tips = tips;
		this.title = title;
		this.subtitle = subtitle;
	}

	public static final RemoteContent EMPTY = new RemoteContent(List.of(), List.of(), List.of(), "", "", List.of(), "");

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("kestrel-menu-content.json");
	}

	/** The current content, read again only when the file changes. */
	public static synchronized RemoteContent get() {
		Path path = file();
		long stamp;
		try {
			stamp = Files.exists(path) ? Files.getLastModifiedTime(path).toMillis() : -1;
		} catch (Exception e) {
			stamp = -1;
		}
		if (cached != null && stamp == cachedStamp) return cached;
		cachedStamp = stamp;
		cached = stamp < 0 ? EMPTY : read(path);
		return cached;
	}

	/** The first sponsor meant for {@code place}, or null. */
	public Sponsor sponsorFor(String place) {
		for (Sponsor sponsor : sponsors) if (sponsor.shows(place)) return sponsor;
		return null;
	}

	static RemoteContent read(Path path) {
		try {
			return parse(Files.readString(path, StandardCharsets.UTF_8));
		} catch (Exception e) {
			return EMPTY;
		}
	}

	public static RemoteContent parse(String json) {
		try {
			JsonObject root = JsonParser.parseString(json).getAsJsonObject();
			List<Sponsor> sponsors = new ArrayList<>();
			for (JsonObject o : objects(root.get("sponsors"))) {
				if (!active(o) || !today(o)) continue;
				String name = text(o, "name");
				if (name.isEmpty()) continue;
				List<String> places = new ArrayList<>();
				if (o.get("placements") instanceof JsonArray array) {
					for (JsonElement e : array) if (e.isJsonPrimitive()) places.add(e.getAsString().toLowerCase(Locale.ROOT));
				}
				String button = text(o, "button");
				String server = address(text(o, "server"));
				Sponsor sponsor = new Sponsor(text(o, "id").toLowerCase(Locale.ROOT), name, text(o, "text"), description(o), link(text(o, "url")), button.isEmpty() ? "Visit" : button, server, color(text(o, "color")), List.copyOf(places));
				sponsors.add(sponsor);
			}
			List<Server> servers = new ArrayList<>();
			for (JsonObject o : objects(root.get("servers"))) {
				if (!active(o)) continue;
				String address = text(o, "address");
				if (address.isEmpty() || address.contains(" ")) continue;
				String name = text(o, "name");
				servers.add(new Server(name.isEmpty() ? address : name, address, text(o, "text"), o.has("sponsored") && o.get("sponsored").getAsBoolean()));
			}
			// A sponsor's own server comes first in the server list, marked Sponsored.
			List<Server> sponsorServers = new ArrayList<>();
			for (Sponsor sponsor : sponsors) {
				if (sponsor.server().isEmpty() || !sponsor.shows("servers")) continue;
				boolean listed = servers.stream().anyMatch(server -> server.address().equalsIgnoreCase(sponsor.server()));
				if (!listed) sponsorServers.add(new Server(sponsor.name(), sponsor.server(), sponsor.text(), true));
			}
			servers.addAll(0, sponsorServers);
			List<String> tips = new ArrayList<>();
			if (root.get("tips") instanceof JsonArray array) {
				for (JsonElement e : array) {
					if (e.isJsonPrimitive() && tips.size() < MAX_ITEMS) tips.add(clip(e.getAsString()));
				}
			}
			// Only announcements the admin chose for the start screen; older files have no places and stay in the launcher.
			List<Announcement> announcements = new ArrayList<>();
			for (JsonObject o : objects(root.get("announcements"))) {
				if (!active(o) || !today(o)) continue;
				boolean start = false;
				if (o.get("places") instanceof JsonArray array) {
					for (JsonElement e : array) if (e.isJsonPrimitive() && e.getAsString().equals("start")) start = true;
				}
				String title = text(o, "title");
				if (!start || title.isEmpty()) continue;
				String button = text(o, "button");
				String tone = text(o, "tone");
				announcements.add(new Announcement(title, text(o, "text"), link(text(o, "url")), button.isEmpty() ? "Open" : button, tone));
			}
			JsonObject start = root.get("start") instanceof JsonObject o ? o : new JsonObject();
			return new RemoteContent(List.copyOf(limit(sponsors)), List.copyOf(limit(servers)), List.copyOf(tips), text(start, "title"), text(start, "subtitle"), List.copyOf(limit(announcements)), statsUrl(root));
		} catch (Exception e) {
			return EMPTY;
		}
	}

	private static <T> List<T> limit(List<T> list) {
		return list.size() > MAX_ITEMS ? list.subList(0, MAX_ITEMS) : list;
	}

	private static List<JsonObject> objects(JsonElement element) {
		List<JsonObject> out = new ArrayList<>();
		if (element instanceof JsonArray array) {
			for (JsonElement e : array) if (e instanceof JsonObject o) out.add(o);
		}
		return out;
	}

	/** Items the admin switched off stay in the file but are not shown. */
	private static boolean active(JsonObject o) {
		JsonElement e = o.get("active");
		return e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean() || e.getAsBoolean();
	}

	private static String text(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e != null && e.isJsonPrimitive() ? clip(e.getAsString().trim()) : "";
	}

	/** Shown only between the sponsor's first and last day, if it has them. */
	private static boolean today(JsonObject o) {
		String day = java.time.LocalDate.now().toString();
		String from = text(o, "startsAt");
		String to = text(o, "endsAt");
		return (!from.matches("\\d{4}-\\d{2}-\\d{2}") || from.compareTo(day) <= 0)
			&& (!to.matches("\\d{4}-\\d{2}-\\d{2}") || day.compareTo(to) <= 0);
	}

	/** Longer text whose line breaks are kept. */
	private static String description(JsonObject o) {
		JsonElement e = o.get("description");
		if (e == null || !e.isJsonPrimitive()) return "";
		String clean = e.getAsString().replace("\r", "").replaceAll("[\\p{Cntrl}&&[^\n]]|§", "").trim();
		return clean.length() > MAX_DESCRIPTION ? clean.substring(0, MAX_DESCRIPTION) : clean;
	}

	private static String address(String value) {
		return value.matches("[A-Za-z0-9.-]{1,253}(:\\d{1,5})?") ? value : "";
	}

	private static String clip(String s) {
		// Keep only printable text: no colour codes or control characters from the feed.
		String clean = s.replaceAll("[\\p{Cntrl}§]", "");
		return clean.length() > MAX_TEXT ? clean.substring(0, MAX_TEXT) : clean;
	}

	/** Only plain web links are opened. */
	/** Only when the launcher says the player allows counting, and only an https address. */
	private static String statsUrl(JsonObject root) {
		JsonElement enabled = root.get("statsEnabled");
		if (enabled == null || !enabled.isJsonPrimitive() || !enabled.getAsJsonPrimitive().isBoolean() || !enabled.getAsBoolean()) return "";
		String url = link(text(root, "statsUrl")).replaceAll("/+$", "");
		return url.matches("https://[A-Za-z0-9.-]+(:\\d+)?(/[A-Za-z0-9._~/-]*)?") ? url : "";
	}

	private static String link(String url) {
		return url.startsWith("https://") ? url : "";
	}

	private static int color(String hex) {
		if (hex.matches("#[0-9a-fA-F]{6}")) return 0xFF000000 | Integer.parseInt(hex.substring(1), 16);
		return 0xFFF07B2A;
	}
}
