package dev.kestrel.menu;

import com.mojang.blaze3d.platform.InputConstants;
import dev.kestrel.menu.config.MenuConfig;
import dev.kestrel.menu.config.Profile;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.gameplay.ClearGlass;
import dev.kestrel.menu.feature.gameplay.Fullbright;
import dev.kestrel.menu.feature.gameplay.LowFire;
import dev.kestrel.menu.feature.gameplay.ToggleSneak;
import dev.kestrel.menu.feature.gameplay.ToggleSprint;
import dev.kestrel.menu.feature.gameplay.Zoom;
import dev.kestrel.menu.feature.hud.ArmorHud;
import dev.kestrel.menu.feature.hud.ClockHud;
import dev.kestrel.menu.feature.hud.CoordsHud;
import dev.kestrel.menu.feature.hud.CpsHud;
import dev.kestrel.menu.feature.hud.FpsHud;
import dev.kestrel.menu.feature.hud.HudFeature;
import dev.kestrel.menu.feature.hud.KeystrokesHud;
import dev.kestrel.menu.platform.BaseScreen;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.platform.Platform;
import dev.kestrel.menu.ui.HudEditorLogic;
import dev.kestrel.menu.ui.MenuLogic;
import dev.kestrel.menu.ui.Draw;
import dev.kestrel.menu.ui.Motion;
import dev.kestrel.menu.ui.TitleLogic;
import dev.kestrel.menu.feature.gameplay.Crosshair;
import dev.kestrel.menu.feature.gameplay.MenuLook;
import dev.kestrel.menu.feature.gameplay.TitleScreenFeature;
import dev.kestrel.menu.feature.hud.BiomeHud;
import dev.kestrel.menu.feature.hud.CompassHud;
import dev.kestrel.menu.feature.hud.DayHud;
import dev.kestrel.menu.feature.hud.DurabilityHud;
import dev.kestrel.menu.feature.gameplay.Waypoints;
import dev.kestrel.menu.feature.hud.MemoryHud;
import dev.kestrel.menu.feature.hud.ComboHud;
import dev.kestrel.menu.feature.hud.ItemsHud;
import dev.kestrel.menu.feature.hud.LightHud;
import dev.kestrel.menu.feature.hud.PlayersHud;
import dev.kestrel.menu.feature.hud.ReachHud;
import dev.kestrel.menu.feature.hud.ServerHud;
import dev.kestrel.menu.feature.hud.SessionHud;
import dev.kestrel.menu.feature.hud.TargetHud;
import dev.kestrel.menu.ui.PauseLogic;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import dev.kestrel.menu.feature.hud.PingHud;
import dev.kestrel.menu.feature.hud.PotionsHud;
import dev.kestrel.menu.feature.hud.SpeedHud;
import dev.kestrel.menu.feature.performance.BackgroundFps;
import dev.kestrel.menu.feature.performance.FpsSaver;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import dev.kestrel.menu.ui.ServersLogic;
import dev.kestrel.menu.ui.WorldsLogic;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/** The in-game menu: its features, keys and saved profiles. */
public final class KestrelMenu {
	public static final String MOD_ID = "kestrelmenu";
	private static KestrelMenu instance;

	private final Platform platform;
	private final Path configPath;
	private final MenuConfig config;
	private final List<Feature> features;
	private final KeyMapping openKey;
	private final KeyMapping zoomKey;
	private final KeyMapping waypointKey;
	private final KeyMapping waypointRemoveKey;
	private int saveIn = -1;

	private KestrelMenu(Platform platform) {
		this.platform = platform;
		this.configPath = FabricLoader.getInstance().getConfigDir().resolve("kestrel-menu.json");
		this.config = MenuConfig.load(configPath);
		this.features = List.of(
			new FpsHud(), new CpsHud(), new CoordsHud(), new ArmorHud(), new KeystrokesHud(), new ClockHud(),
			new PotionsHud(), new SpeedHud(), new PingHud(), new MemoryHud(), new BiomeHud(),
			new CompassHud(), new DayHud(), new DurabilityHud(),
			new ReachHud(), new ComboHud(), new SessionHud(), new LightHud(), new ServerHud(), new PlayersHud(),
			new ItemsHud(), new TargetHud(),
			new Waypoints(),
			new Zoom(), new ToggleSprint(), new ToggleSneak(),
			new Fullbright(), new ClearGlass(), new LowFire(), new Crosshair(), new TitleScreenFeature(),
			new FpsSaver(), new BackgroundFps(),
			new MenuLook()
		);
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		this.openKey = platform.registerKey(new KeyMapping("key.kestrelmenu.open", InputConstants.KEY_RSHIFT, category));
		this.zoomKey = platform.registerKey(new KeyMapping("key.kestrelmenu.zoom", InputConstants.KEY_C, category));
		this.waypointKey = platform.registerKey(new KeyMapping("key.kestrelmenu.waypoint_add", InputConstants.KEY_B, category));
		this.waypointRemoveKey = platform.registerKey(new KeyMapping("key.kestrelmenu.waypoint_remove", InputConstants.UNKNOWN.getValue(), category));
		// Every feature gets its own key to switch it on and off. They start unset; set them in the menu or in Controls.
		for (Feature feature : features) {
			if (feature.alwaysOn()) continue;
			feature.toggleKey = platform.registerKey(
				new KeyMapping("key.kestrelmenu.toggle." + feature.id, InputConstants.UNKNOWN.getValue(), category)
			);
		}
	}

	/** Called once from each version's client entrypoint. */
	public static void init(Platform platform) {
		instance = new KestrelMenu(platform);
		ClientTickEvents.END_CLIENT_TICK.register(client -> instance.tick());
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> instance.applyAll(true));
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> instance.save());
		platform.registerHud(instance::renderHud);
		platform.overrideCrosshair(canvas -> instance.feature(Crosshair.class).draw(canvas));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> instance.addSwitchBackButtons(screen));
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (player == Minecraft.getInstance().player) instance.onAttack(entity, hit);
			return InteractionResult.PASS;
		});
	}

	public static KestrelMenu get() {
		return instance;
	}

	public Platform platform() {
		return platform;
	}

	public MenuConfig config() {
		return config;
	}

	public List<Feature> features() {
		return features;
	}

	public KeyMapping openKey() {
		return openKey;
	}

	public KeyMapping zoomKey() {
		return zoomKey;
	}

	public <T extends Feature> T feature(Class<T> type) {
		for (Feature feature : features) if (type.isInstance(feature)) return type.cast(feature);
		throw new IllegalArgumentException(type.getName());
	}

	/** Whether a feature is on; safe to call from mixins before the menu has started. */
	public static <T extends Feature> T enabled(Class<T> type) {
		if (instance == null) return null;
		T feature = instance.feature(type);
		return feature.enabled() ? feature : null;
	}

	private void applyAll(boolean on) {
		for (Feature feature : features) {
			if (!feature.enabled()) continue;
			if (on) feature.onEnable();
			else feature.onDisable();
		}
	}

	public void switchProfile(int index) {
		if (index == config.active || index < 0 || index >= config.profiles.size()) return;
		applyAll(false);
		config.active = index;
		applyAll(true);
		saveSoon();
	}

	public void addProfile() {
		Profile copy = config.activeProfile().copy("Profile " + (config.profiles.size() + 1));
		// The copy keeps the current profile's remembered vanilla options, so switching back restores them correctly.
		config.profiles.add(copy);
		switchProfile(config.profiles.size() - 1);
	}

	public void deleteProfile(int index) {
		if (config.profiles.size() <= 1 || index < 0 || index >= config.profiles.size()) return;
		if (index == config.active) {
			applyAll(false);
			config.profiles.remove(index);
			config.active = Math.max(0, index - 1);
			applyAll(true);
		} else {
			config.profiles.remove(index);
			if (index < config.active) config.active--;
		}
		saveSoon();
	}

	public MenuLook look() {
		return feature(MenuLook.class);
	}

	/** The button click sound, unless it is switched off in Menu Look. */
	public void click() {
		if (look().get(look().sounds)) platform.click();
	}

	// ------------------------------------------------------------ messages shown when a key switches a feature

	private String notice = "";
	private boolean noticeOn;
	private long noticeAt;

	public void notice(String text, boolean on) {
		if (!look().get(look().notices)) return;
		say(text, on);
	}

	/** Shows a short message at the top of the screen, whatever the notices setting says. */
	public void say(String text, boolean on) {
		notice = text;
		noticeOn = on;
		noticeAt = System.currentTimeMillis();
	}

	public void drawNotice(Canvas c) {
		long age = System.currentTimeMillis() - noticeAt;
		if (notice.isEmpty() || age > 1800) return;
		float fade = Math.min(1, Math.min(age / 150f, (1800 - age) / 300f));
		float rise = Motion.easeOut(Math.min(1, age / 250f));
		int w = c.textWidth(notice) + 30;
		int x = (c.width() - w) / 2;
		int y = Math.round(18 - 6 * (1 - rise));
		Draw.round(c, x, y, x + w, y + 18, 9, Draw.alpha(0xE0141418, fade));
		Draw.round(c, x + 7, y + 6, x + 13, y + 12, 3, Draw.alpha(noticeOn ? 0xFF46C37B : 0xFF8A8A96, fade));
		c.text(notice, x + 19, y + 5, Draw.alpha(0xFFFFFFFF, fade), false);
	}

	// ------------------------------------------------------------ title screen

	/** Switches the start screen to Minecraft's own, and remembers it. */
	public void useClassicStart() {
		TitleScreenFeature screens = feature(TitleScreenFeature.class);
		screens.set(screens.start, false);
		say("Minecraft's start screen. Press Kestrel at the top left to switch back.", false);
		platform.setScreen(new TitleScreen());
	}

	/** Kept for older callers and tests: the same as {@link #useClassicStart()}. */
	public void openClassicTitle() {
		useClassicStart();
	}

	/** Switches the game menu to Minecraft's own, and remembers it. */
	public void useClassicPause() {
		TitleScreenFeature screens = feature(TitleScreenFeature.class);
		screens.set(screens.pause, false);
		say("Minecraft's game menu. Press Kestrel at the top left to switch back.", false);
		platform.setScreen(new PauseScreen(true));
	}

	/** You hit something: tells the Reach and Combo items. */
	private void onAttack(net.minecraft.world.entity.Entity entity, EntityHitResult hit) {
		var player = Minecraft.getInstance().player;
		if (player == null) return;
		ReachHud reach = feature(ReachHud.class);
		if (reach.enabled()) {
			var target = hit != null ? hit.getLocation() : Minecraft.getInstance().hitResult != null ? Minecraft.getInstance().hitResult.getLocation() : null;
			if (target != null) reach.hit(player.getEyePosition(), target);
		}
		ComboHud combo = feature(ComboHud.class);
		if (combo.enabled() && entity instanceof LivingEntity) combo.hit();
	}

	private Object lastLevel;
	private long joinedAt = System.currentTimeMillis();

	/** When you joined the current world or server, for session times. */
	public long joinedAt() {
		return joinedAt;
	}

	public void useClassicWorlds(Screen parent) {
		TitleScreenFeature screens = feature(TitleScreenFeature.class);
		screens.set(screens.worlds, false);
		platform.setScreen(new SelectWorldScreen(parent == null ? new TitleScreen() : parent));
	}

	public void useClassicServers(Screen parent) {
		TitleScreenFeature screens = feature(TitleScreenFeature.class);
		screens.set(screens.servers, false);
		platform.setScreen(new JoinMultiplayerScreen(parent == null ? new TitleScreen() : parent));
	}

	/** Adds a small "Kestrel" button to Minecraft's own start, world and server screens. */
	private void addSwitchBackButtons(Screen screen) {
		TitleScreenFeature screens = feature(TitleScreenFeature.class);
		if (!screens.enabled()) return;
		Runnable action = null;
		if (screen instanceof TitleScreen && !screens.get(screens.start)) {
			action = () -> {
				screens.set(screens.start, true);
				platform.setScreen(platform.createScreen(new TitleLogic()));
			};
		} else if (screen instanceof PauseScreen pause && pause.showsPauseMenu() && !screens.get(screens.pause)) {
			action = () -> {
				screens.set(screens.pause, true);
				platform.setScreen(platform.createScreen(new PauseLogic()));
			};
		} else if (screen instanceof SelectWorldScreen && !screens.get(screens.worlds)) {
			action = () -> {
				screens.set(screens.worlds, true);
				platform.setScreen(platform.createScreen(new WorldsLogic(null)));
			};
		} else if (screen instanceof JoinMultiplayerScreen && !screens.get(screens.servers)) {
			action = () -> {
				screens.set(screens.servers, true);
				platform.setScreen(platform.createScreen(new ServersLogic(null)));
			};
		}
		if (action == null) return;
		Runnable run = action;
		platform.addButton(screen, Button.builder(Component.literal("Kestrel"), button -> run.run()).bounds(4, 4, 60, 20).build());
	}

	/**
	 * Called by a mixin whenever a screen is about to open: swaps Minecraft's start, world and
	 * server screens for Kestrel's when those are switched on.
	 */
	public static Screen replaceTitle(Screen screen) {
		if (instance == null) return screen;
		TitleScreenFeature screens = instance.feature(TitleScreenFeature.class);
		if (!screens.enabled()) return screen;
		boolean title = screen instanceof TitleScreen || (screen == null && Minecraft.getInstance().level == null);
		if (title) return screens.get(screens.start) ? instance.platform.createScreen(new TitleLogic()) : screen;
		if (screen instanceof PauseScreen pause && pause.showsPauseMenu() && screens.get(screens.pause)
			&& Minecraft.getInstance().player != null) {
			return instance.platform.createScreen(new PauseLogic());
		}
		Screen parent = instance.platform.currentScreen();
		if (screen != null && screen.getClass() == SelectWorldScreen.class && screens.get(screens.worlds)) {
			return instance.platform.createScreen(new WorldsLogic(parent));
		}
		if (screen != null && screen.getClass() == JoinMultiplayerScreen.class && screens.get(screens.servers)) {
			return instance.platform.createScreen(new ServersLogic(parent));
		}
		return screen;
	}

	public void saveSoon() {
		saveIn = 20;
	}

	public void save() {
		saveIn = -1;
		config.save(configPath);
	}

	public void openMenu() {
		platform.setScreen(platform.createScreen(new MenuLogic()));
	}

	public void openHudEditor(Screen returnTo, HudFeature focus) {
		platform.setScreen(platform.createScreen(new HudEditorLogic(returnTo, focus)));
	}

	private static long ticks;

	/** Client ticks since start: 20 a second. HUD items use it to build their text once per tick. */
	public static long ticks() {
		return ticks;
	}

	private void tick() {
		ticks++;
		Object level = Minecraft.getInstance().level;
		if (level != null && lastLevel == null) joinedAt = System.currentTimeMillis();
		lastLevel = level;
		while (openKey.consumeClick()) {
			if (platform.currentScreen() == null) openMenu();
		}
		Waypoints waypoints = feature(Waypoints.class);
		while (waypointKey.consumeClick()) {
			if (platform.currentScreen() == null && waypoints.enabled()) waypoints.addHere();
		}
		while (waypointRemoveKey.consumeClick()) {
			if (platform.currentScreen() == null && waypoints.enabled()) waypoints.removeLookedAt();
		}
		for (Feature feature : features) {
			if (feature.toggleKey == null) continue;
			while (feature.toggleKey.consumeClick()) {
				if (platform.currentScreen() != null) continue;
				feature.setEnabled(!feature.enabled());
				notice(feature.name + (feature.enabled() ? " on" : " off"), feature.enabled());
			}
		}
		for (Feature feature : features) {
			if (feature.enabled()) feature.tick();
		}
		if (saveIn > 0 && --saveIn == 0) save();
	}

	/** Whether the HUD editor is open (it draws the HUD items itself). */
	public boolean editingHud() {
		return platform.currentScreen() instanceof BaseScreen screen && screen.logic() instanceof HudEditorLogic;
	}

	private void renderHud(Canvas canvas) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || editingHud()) return;
		Waypoints waypoints = feature(Waypoints.class);
		if (waypoints.enabled()) waypoints.draw(canvas);
		for (Feature feature : features) {
			if (feature instanceof HudFeature hud && hud.enabled()) hud.render(canvas, false);
		}
		dev.kestrel.menu.ui.HostBanner.draw(canvas);
		drawNotice(canvas);
	}

	/** Used by the mixins. */
	public static Fullbright fullbright() {
		return enabled(Fullbright.class);
	}

	public static LowFire lowFire() {
		return enabled(LowFire.class);
	}

	public static Zoom zoom() {
		return instance == null ? null : instance.feature(Zoom.class);
	}

	public static String clearGlassPack() {
		return ClearGlass.PACK_PATH;
	}
}
