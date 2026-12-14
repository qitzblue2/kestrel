package dev.kestrel.menu.feature.gameplay;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.ui.Draw;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * Markers for places you want to find again. Press the waypoint key to mark where you stand; a marker is also
 * left where you last died. They are saved per world and per server, and drawn over the game with their distance.
 */
public final class Waypoints extends Feature {
	private static final int MAX_PER_WORLD = 100;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public final Setting.Toggle death = add(new Setting.Toggle("death", "Mark where you die", true));
	public final Setting.Toggle distance = add(new Setting.Toggle("distance", "Show distance", true));
	public final Setting.Slider farthest = add(new Setting.Slider("farthest", "Hide farther than", 5000, 100, 20000, 100, " blocks"));
	public final Setting.Slider size = add(new Setting.Slider("size", "Marker size", 100, 50, 200, 10, "%"));

	/** One saved place. Public fields so Gson can read and write them. */
	public static final class Point {
		public String name;
		public int x;
		public int y;
		public int z;
		public String dimension;
		public int color;
		public boolean death;

		public Vec3 center() {
			return new Vec3(x + 0.5, y + 1.2, z + 0.5);
		}
	}

	private final Path file = FabricLoader.getInstance().getConfigDir().resolve("kestrel-menu-waypoints.json");
	private Map<String, List<Point>> all;
	private boolean wasDead;

	public Waypoints() {
		super("waypoints", "Waypoints", "Mark places with a key and see how far away they are. Saved for each world and server.", Category.GAMEPLAY, "waypoints", true);
	}


	// ------------------------------------------------------------ saving

	private Map<String, List<Point>> all() {
		if (all != null) return all;
		all = new LinkedHashMap<>();
		try {
			if (Files.exists(file)) {
				Map<String, List<Point>> read = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), new TypeToken<Map<String, List<Point>>>() {}.getType());
				if (read != null) {
					read.forEach((key, list) -> {
						if (key == null || list == null) return;
						List<Point> clean = new ArrayList<>();
						for (Point p : list) {
							if (p == null || p.dimension == null) continue;
							if (p.name == null || p.name.isBlank()) p.name = "Waypoint";
							p.name = p.name.length() > 40 ? p.name.substring(0, 40) : p.name;
							if (clean.size() < MAX_PER_WORLD) clean.add(p);
						}
						all.put(key, clean);
					});
				}
			}
		} catch (IOException | RuntimeException e) {
			KestrelMenuLog.warn("Could not read waypoints: " + e);
		}
		return all;
	}

	private void write() {
		try {
			Files.createDirectories(file.getParent());
			Path temp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(temp, GSON.toJson(all()), StandardCharsets.UTF_8);
			Files.move(temp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			KestrelMenuLog.warn("Could not save waypoints: " + e);
		}
	}

	/** Which saved list belongs to the world or server you are in, or null when not in one. */
	private String worldKey() {
		Minecraft mc = mc();
		if (mc.level == null) return null;
		if (mc.getSingleplayerServer() != null) return "world:" + mc.getSingleplayerServer().getWorldData().getLevelName();
		var server = mc.getCurrentServer();
		return server == null ? "unknown" : "server:" + server.ip.toLowerCase(Locale.ROOT);
	}

	private String dimension() {
		return mc().level.dimension().identifier().toString();
	}

	/** The waypoints of this world, in this dimension. */
	public List<Point> here() {
		String key = worldKey();
		if (key == null) return List.of();
		List<Point> list = all().get(key);
		if (list == null) return List.of();
		String dim = dimension();
		List<Point> out = new ArrayList<>();
		for (Point p : list) if (dim.equals(p.dimension)) out.add(p);
		return out;
	}

	// ------------------------------------------------------------ adding and removing

	private Point make(String name, boolean death) {
		var player = mc().player;
		Point p = new Point();
		p.name = name;
		p.x = player.getBlockX();
		p.y = player.getBlockY();
		p.z = player.getBlockZ();
		p.dimension = dimension();
		p.death = death;
		List<Integer> palette = Setting.Color.PALETTE;
		p.color = death ? 0xFFF2555A : palette.get(Math.floorMod(all().getOrDefault(worldKey(), List.of()).size() + 2, palette.size()));
		return p;
	}

	/** Marks where you stand, named after the biome. */
	public void addHere() {
		if (mc().player == null || worldKey() == null) return;
		List<Point> list = all().computeIfAbsent(worldKey(), k -> new ArrayList<>());
		if (list.size() >= MAX_PER_WORLD) {
			KestrelMenu.get().say("This world has " + MAX_PER_WORLD + " waypoints already", false);
			return;
		}
		String biome = mc().level.getBiome(mc().player.blockPosition()).unwrapKey()
			.map(key -> pretty(key.identifier().getPath())).orElse("Waypoint");
		int same = 1;
		for (Point p : list) if (p.name.startsWith(biome)) same++;
		Point p = make(same == 1 ? biome : biome + " " + same, false);
		list.add(p);
		write();
		KestrelMenu.get().say("Waypoint added: " + p.name, true);
	}

	/** Removes the waypoint closest to where you are looking. */
	public void removeLookedAt() {
		var player = mc().player;
		if (player == null) return;
		Point best = null;
		double bestAngle = Math.toRadians(12);
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1f);
		for (Point p : here()) {
			Vec3 to = p.center().subtract(eye).normalize();
			double angle = Math.acos(Math.max(-1, Math.min(1, to.dot(look))));
			if (angle < bestAngle) {
				bestAngle = angle;
				best = p;
			}
		}
		if (best == null) {
			KestrelMenu.get().say("Look at a waypoint to remove it", false);
			return;
		}
		all().get(worldKey()).remove(best);
		write();
		KestrelMenu.get().say("Waypoint removed: " + best.name, false);
	}

	@Override
	public void tick() {
		var player = mc().player;
		if (player == null) {
			wasDead = false;
			return;
		}
		boolean dead = player.isDeadOrDying();
		if (dead && !wasDead && get(death) && worldKey() != null) {
			List<Point> list = all().computeIfAbsent(worldKey(), k -> new ArrayList<>());
			list.removeIf(p -> p.death);
			list.add(make("Last death", true));
			write();
		}
		wasDead = dead;
	}

	// ------------------------------------------------------------ drawing

	/** Draws every waypoint of this dimension where it is on screen, or at the edge when it is behind you. */
	public void draw(Canvas c) {
		Minecraft mc = mc();
		var player = mc.player;
		if (player == null || !mc.options.getCameraType().isFirstPerson()) return;
		List<Point> points = here();
		if (points.isEmpty()) return;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 eye = player.getEyePosition(pt);
		double yaw = Math.toRadians(player.getViewYRot(pt));
		double pitch = Math.toRadians(player.getViewXRot(pt));
		Vec3 forward = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		Vec3 up = right.cross(forward);
		Zoom zoom = KestrelMenu.zoom();
		double fov = mc.options.fov().get() * (zoom == null ? 1 : zoom.fovMultiplier());
		double focal = (c.height() / 2.0) / Math.tan(Math.toRadians(fov) / 2);
		float scale = get(size).floatValue() / 100f;
		double limit = get(farthest);
		for (Point p : points) {
			Vec3 d = p.center().subtract(eye);
			double far = d.length();
			if (far > limit) continue;
			double cx = d.dot(right), cy = d.dot(up), cz = d.dot(forward);
			double sx, sy;
			boolean onScreen = cz > 0.1;
			if (onScreen) {
				sx = c.width() / 2.0 + cx / cz * focal;
				sy = c.height() / 2.0 - cy / cz * focal;
				onScreen = sx >= 0 && sx <= c.width() && sy >= 0 && sy <= c.height();
			} else {
				// Behind you: point towards it from the middle of the screen.
				double len = Math.max(1e-6, Math.hypot(cx, cy));
				sx = c.width() / 2.0 + cx / len * c.width();
				sy = c.height() / 2.0 - cy / len * c.height();
			}
			int margin = 14;
			int x = (int) Math.round(Math.max(margin, Math.min(c.width() - margin, sx)));
			int y = (int) Math.round(Math.max(margin + 10, Math.min(c.height() - margin, sy)));
			marker(c, p, x, y, far, onScreen, scale);
		}
	}

	private void marker(Canvas c, Point p, int x, int y, double far, boolean onScreen, float scale) {
		c.pose().pushMatrix();
		c.pose().translate(x, y);
		c.pose().scale(scale, scale);
		float fade = onScreen ? 1f : 0.65f;
		int color = Draw.alpha(p.color | 0xFF000000, fade);
		Draw.round(c, -5, -5, 5, 5, 3, Draw.alpha(0xFF141418, 0.7f * fade));
		Draw.round(c, -3, -3, 3, 3, 2, color);
		String label = get(distance) ? p.name + " · " + format(far) : p.name;
		int w = c.textWidth(label) + 8;
		Draw.round(c, -w / 2, -19, w - w / 2, -7, 4, Draw.alpha(0xFF141418, 0.55f * fade));
		c.text(label, -w / 2 + 4, -17, Draw.alpha(0xFFFFFFFF, fade), false);
		c.pose().popMatrix();
	}

	private static String format(double blocks) {
		return blocks >= 1000 ? String.format(Locale.ROOT, "%.1fk", blocks / 1000) : Math.round(blocks) + "m";
	}

	private static String pretty(String path) {
		StringBuilder out = new StringBuilder();
		for (String word : path.split("_")) {
			if (word.isEmpty()) continue;
			if (!out.isEmpty()) out.append(' ');
			out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
		}
		return out.toString();
	}

	/** For tests: forgets what was read so the file is read again. */
	public void reload() {
		all = null;
	}

	/** Where the waypoints are saved. */
	public Path file() {
		return file;
	}

	private static final class KestrelMenuLog {
		private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("kestrelmenu");

		static void warn(String text) {
			LOG.warn(text);
		}
	}
}
