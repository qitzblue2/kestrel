package dev.kestrel.menu.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.feature.gameplay.ClearGlass;
import dev.kestrel.menu.feature.gameplay.Crosshair;
import dev.kestrel.menu.feature.gameplay.Fullbright;
import dev.kestrel.menu.feature.hud.BiomeHud;
import dev.kestrel.menu.feature.hud.CompassHud;
import dev.kestrel.menu.feature.hud.DayHud;
import dev.kestrel.menu.feature.hud.DurabilityHud;
import dev.kestrel.menu.feature.gameplay.Waypoints;
import dev.kestrel.menu.feature.hud.MemoryHud;
import dev.kestrel.menu.feature.hud.PingHud;
import dev.kestrel.menu.feature.hud.PotionsHud;
import dev.kestrel.menu.feature.hud.SpeedHud;
import dev.kestrel.menu.feature.hud.ArmorHud;
import dev.kestrel.menu.feature.hud.CoordsHud;
import dev.kestrel.menu.feature.hud.KeystrokesHud;
import dev.kestrel.menu.platform.BaseScreen;
import dev.kestrel.menu.ui.HudEditorLogic;
import dev.kestrel.menu.ui.MenuLogic;
import dev.kestrel.menu.ui.TitleLogic;
import dev.kestrel.menu.ui.ServersLogic;
import dev.kestrel.menu.ui.WorldsLogic;
import dev.kestrel.menu.feature.gameplay.TitleScreenFeature;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.KeyMapping;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public final class MenuGameTest implements FabricClientGameTest {
	private static final java.util.List<Class<? extends dev.kestrel.menu.feature.Feature>> MORE_HUD = java.util.List.of(
		dev.kestrel.menu.feature.hud.ReachHud.class, dev.kestrel.menu.feature.hud.ComboHud.class,
		dev.kestrel.menu.feature.hud.SessionHud.class, dev.kestrel.menu.feature.hud.LightHud.class,
		dev.kestrel.menu.feature.hud.ServerHud.class, dev.kestrel.menu.feature.hud.PlayersHud.class,
		dev.kestrel.menu.feature.hud.ItemsHud.class, dev.kestrel.menu.feature.hud.TargetHud.class
	);

	private static void click(ClientGameTestContext context, double x, double y) {
		context.getInput().setCursorPos(x, y);
		context.getInput().pressMouse(0);
	}

	@SuppressWarnings("unchecked")
	private static <T> void setting(Feature feature, String id, T value) {
		for (Setting<?> s : feature.settings) {
			if (s.id.equals(id)) {
				feature.set((Setting<T>) s, value);
				return;
			}
		}
		throw new AssertionError(feature.id + " has no setting " + id);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		// What the launcher writes from the admin's content: a sponsor, a featured server and a tip.
		try {
			java.nio.file.Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("kestrel-menu-content.json"), """
				{"announcements":[{"id":"cup","title":"Kestrel Winter Cup on Saturday","text":"Sign up in the launcher for prizes.","url":"https://example.com","button":"Sign up","tone":"info","places":["bar","start"]},{"id":"old","title":"Only in the launcher"}],
				 "sponsors":[{"name":"Forsaken SMP","text":"Survival with friends, no pay-to-win","description":"Seasons every 3 months, custom bosses and a friendly community.\\nUse code KESTREL for a free starter kit!","url":"https://example.com","button":"Join the Discord","server":"play.example.com","color":"#c0392b","placements":["start","servers"]}],
				 "servers":[{"name":"Kestrel Test Server","address":"127.0.0.1:25599","text":"Featured by the admin","sponsored":true}],
				 "tips":["Admin tip: this text came from the admin app."]}
				""");
		} catch (java.io.IOException e) {
			throw new AssertionError(e);
		}
		context.runOnClient(mc -> {
			TitleScreenFeature screens = KestrelMenu.get().feature(TitleScreenFeature.class);
			screens.set(screens.start, true);
			screens.set(screens.worlds, true);
			screens.set(screens.servers, true);
			mc.gui.setScreen(null);
		});
		context.waitFor(mc -> mc.gui.screen() instanceof BaseScreen s && s.logic() instanceof TitleLogic);
		context.waitTicks(40);
		context.takeScreenshot("kestrel-0-title");

		// Kestrel's world and server lists replace Minecraft's.
		context.runOnClient(mc -> mc.gui.setScreen(new SelectWorldScreen(mc.gui.screen())));
		context.waitFor(mc -> mc.gui.screen() instanceof BaseScreen s && s.logic() instanceof WorldsLogic);
		context.waitTicks(30);
		context.takeScreenshot("kestrel-0b-worlds");
		context.runOnClient(mc -> mc.gui.setScreen(new JoinMultiplayerScreen(mc.gui.screen())));
		context.waitFor(mc -> mc.gui.screen() instanceof BaseScreen s && s.logic() instanceof ServersLogic);
		context.waitTicks(60);
		context.takeScreenshot("kestrel-0c-servers");

		// Picking Minecraft's list is remembered, and that list gets a Kestrel button to switch back.
		context.runOnClient(mc -> KestrelMenu.get().useClassicWorlds(null));
		context.waitTicks(10);
		context.runOnClient(mc -> mc.gui.setScreen(new SelectWorldScreen(null)));
		context.waitTicks(10);
		// With no worlds yet, Minecraft's list goes straight on to Create World; either way it is not Kestrel's.
		if (context.computeOnClient(mc -> mc.gui.screen() instanceof BaseScreen s && s.logic() instanceof WorldsLogic)) {
			throw new AssertionError("Kestrel's world list came back after choosing Minecraft's");
		}
		context.takeScreenshot("kestrel-0d-classic-worlds");
		context.runOnClient(mc -> {
			TitleScreenFeature screens = KestrelMenu.get().feature(TitleScreenFeature.class);
			screens.set(screens.worlds, true);
			mc.gui.setScreen(null);
		});
		context.waitFor(mc -> mc.gui.screen() instanceof BaseScreen s && s.logic() instanceof TitleLogic);

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			context.waitTicks(80);
			context.runOnClient(mc -> {
				KestrelMenu menu = KestrelMenu.get();
				menu.feature(KeystrokesHud.class).setEnabled(true);
				menu.feature(CoordsHud.class).setEnabled(true);
				menu.feature(ArmorHud.class).setEnabled(true);
				setting(menu.feature(ArmorHud.class), "layout", "Horizontal");
				menu.feature(PotionsHud.class).setEnabled(true);
				menu.feature(SpeedHud.class).setEnabled(true);
				menu.feature(PingHud.class).setEnabled(true);
				menu.feature(MemoryHud.class).setEnabled(true);
				menu.feature(BiomeHud.class).setEnabled(true);
				Crosshair crosshair = menu.feature(Crosshair.class);
				crosshair.setEnabled(true);
				crosshair.useCustom();
				crosshair.clearDrawing();
				// A small diamond with a dot, drawn with mirroring on.
				crosshair.paint(7, 7, true);
				crosshair.paint(7, 4, true);
				crosshair.paint(6, 5, true);
				crosshair.paint(5, 6, true);
				crosshair.paint(4, 7, true);
			});
			world.getServer().runCommand("item replace entity @a armor.head with diamond_helmet");
			world.getServer().runCommand("item replace entity @a armor.chest with iron_chestplate");
			world.getServer().runCommand("item replace entity @a armor.feet with golden_boots");
			world.getServer().runCommand("effect give @a speed 600 1");
			world.getServer().runCommand("effect give @a night_vision 600 0");

			// The start screen only shows announcements meant for it.
			if (dev.kestrel.menu.content.RemoteContent.get().announcements.size() != 1) {
				throw new AssertionError("expected one start-screen announcement");
			}
			// Sponsor counts are only sent when the launcher says the player allows it, and only over https.
			String statsOn = "{\"statsUrl\":\"https://stats.example.workers.dev/\",\"statsEnabled\":true,\"sponsors\":[{\"id\":\"Forsaken-SMP\",\"name\":\"F\"}]}";
			var parsed = dev.kestrel.menu.content.RemoteContent.parse(statsOn);
			if (!parsed.statsUrl.equals("https://stats.example.workers.dev") || !parsed.sponsors.get(0).id().equals("forsaken-smp")) {
				throw new AssertionError("statistics address or sponsor id not read: " + parsed.statsUrl);
			}
			if (!dev.kestrel.menu.content.RemoteContent.parse(statsOn.replace("true", "false")).statsUrl.isEmpty()
				|| !dev.kestrel.menu.content.RemoteContent.parse("{\"statsUrl\":\"https://x.dev\"}").statsUrl.isEmpty()
				|| !dev.kestrel.menu.content.RemoteContent.parse("{\"statsUrl\":\"http://x.dev\",\"statsEnabled\":true}").statsUrl.isEmpty()) {
				throw new AssertionError("statistics must stay off unless allowed and https");
			}

			// New HUD items: compass, day counter and a warning for a nearly broken pickaxe.
			context.runOnClient(mc -> {
				KestrelMenu menu = KestrelMenu.get();
				menu.feature(CompassHud.class).setEnabled(true);
				menu.feature(DayHud.class).setEnabled(true);
				menu.feature(DurabilityHud.class).setEnabled(true);
			});
			world.getServer().runCommand("item replace entity @a weapon.mainhand with diamond_pickaxe[damage=1550]");

			// A waypoint where we stand, then step back and look at it.
			context.runOnClient(mc -> {
				Waypoints waypoints = KestrelMenu.get().feature(Waypoints.class);
				waypoints.setEnabled(true);
				int before = waypoints.here().size();
				waypoints.addHere();
				if (waypoints.here().size() != before + 1) throw new AssertionError("the waypoint was not added");
				if (!java.nio.file.Files.exists(waypoints.file())) throw new AssertionError("waypoints were not saved");
				waypoints.reload();
				if (waypoints.here().size() != before + 1) throw new AssertionError("saved waypoints did not read back");
			});
			world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~-12 0 8");

			// e4mc's chat line gives the hosted world's address; the menu picks it up.
			context.runOnClient(mc -> mc.gui.hud.getChat().addClientSystemMessage(net.minecraft.network.chat.Component.literal("Local game hosted on domain [funny-words.eu.e4mc.link]")));
			if (!context.computeOnClient(mc -> dev.kestrel.menu.ui.HostBanner.address().equals("funny-words.eu.e4mc.link"))) {
				throw new AssertionError("the hosting address was not picked up from chat");
			}
			context.waitTicks(30);
			context.takeScreenshot("kestrel-6-new-hud-waypoint-host");

			// Eight more HUD items, then Kestrel's game menu in place of Minecraft's.
			context.runOnClient(mc -> {
				KestrelMenu menu = KestrelMenu.get();
				menu.feature(CompassHud.class).setEnabled(false);
				menu.feature(DayHud.class).setEnabled(false);
				menu.feature(DurabilityHud.class).setEnabled(false);
				menu.feature(Waypoints.class).setEnabled(false);
				for (Class<? extends dev.kestrel.menu.feature.Feature> type : MORE_HUD) menu.feature(type).setEnabled(true);
				menu.feature(dev.kestrel.menu.feature.hud.ReachHud.class).hit(new net.minecraft.world.phys.Vec3(0, 0, 0), new net.minecraft.world.phys.Vec3(0, 0, 3.07));
				for (int i = 0; i < 3; i++) menu.feature(dev.kestrel.menu.feature.hud.ComboHud.class).hit();
			});
			world.getServer().runCommand("give @a arrow 32");
			world.getServer().runCommand("give @a totem_of_undying 2");
			world.getServer().runCommand("give @a ender_pearl 5");
			context.waitTicks(10);
			context.takeScreenshot("kestrel-6b-more-hud");
			if (!dev.kestrel.menu.feature.hud.SessionHud.format(3_725_000, false).equals("1h 02m")
				|| !dev.kestrel.menu.feature.hud.SessionHud.format(249_000, true).equals("4m 09s")) {
				throw new AssertionError("session time is formatted wrongly");
			}
			// Let the advancement pop-ups go away first, so the whole menu shows.
			context.waitTicks(140);
			context.runOnClient(mc -> KestrelMenu.get().platform().setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)));
			context.waitTicks(30);
			if (!context.computeOnClient(mc -> KestrelMenu.get().platform().currentScreen() instanceof dev.kestrel.menu.platform.BaseScreen screen
				&& screen.logic() instanceof dev.kestrel.menu.ui.PauseLogic)) {
				throw new AssertionError("Kestrel's game menu did not open");
			}
			context.takeScreenshot("kestrel-6c-game-menu");
			context.runOnClient(mc -> KestrelMenu.get().useClassicPause());
			context.waitTicks(10);
			if (!context.computeOnClient(mc -> KestrelMenu.get().platform().currentScreen() instanceof net.minecraft.client.gui.screens.PauseScreen)) {
				throw new AssertionError("Minecraft's game menu did not open");
			}
			context.takeScreenshot("kestrel-6d-classic-game-menu");
			context.runOnClient(mc -> {
				KestrelMenu menu = KestrelMenu.get();
				var screens = menu.feature(dev.kestrel.menu.feature.gameplay.TitleScreenFeature.class);
				screens.set(screens.pause, true);
				menu.platform().setScreen(null);
				for (Class<? extends dev.kestrel.menu.feature.Feature> type : MORE_HUD) menu.feature(type).setEnabled(false);
			});
			context.waitTicks(5);

			// Give Fullbright the G key and check that pressing it switches the feature on.
			context.runOnClient(mc -> {
				Fullbright fullbright = KestrelMenu.get().feature(Fullbright.class);
				fullbright.setEnabled(false);
				fullbright.toggleKey.setKey(InputConstants.UNKNOWN.getType().getOrCreate(InputConstants.KEY_G));
				KeyMapping.resetMapping();
			});
			context.getInput().pressKey(InputConstants.KEY_G);
			context.waitTicks(3);
			if (!context.computeOnClient(mc -> KestrelMenu.get().feature(Fullbright.class).enabled())) {
				throw new AssertionError("the Fullbright key did not switch Fullbright on");
			}
			context.takeScreenshot("kestrel-1a-key-notice");
			context.getInput().pressKey(InputConstants.KEY_G);
			context.waitTicks(3);
			if (context.computeOnClient(mc -> KestrelMenu.get().feature(Fullbright.class).enabled())) {
				throw new AssertionError("the Fullbright key did not switch Fullbright off");
			}
			context.runOnClient(mc -> KestrelMenu.get().feature(ClearGlass.class).setEnabled(true));
			context.waitTicks(5);
			context.waitFor(mc -> mc.gui.overlay() == null);
			if (!context.computeOnClient(mc -> mc.getResourcePackRepository().getSelectedIds().contains(ClearGlass.packId()))) {
				throw new AssertionError("Clear Glass pack was not switched on");
			}
			context.runOnClient(mc -> KestrelMenu.get().feature(ClearGlass.class).setEnabled(false));
			context.waitTicks(5);
			context.waitFor(mc -> mc.gui.overlay() == null);
			if (context.computeOnClient(mc -> mc.getResourcePackRepository().getSelectedIds().contains(ClearGlass.packId()))) {
				throw new AssertionError("Clear Glass pack was not switched off");
			}

			context.getInput().holdKey(InputConstants.KEY_W);
			context.waitTicks(5);
			context.takeScreenshot("kestrel-1-hud");
			context.getInput().releaseKey(InputConstants.KEY_W);

			context.getInput().pressKey(InputConstants.KEY_RSHIFT);
			context.waitFor(mc -> mc.gui.screen() instanceof BaseScreen s && s.logic() instanceof MenuLogic);
			context.waitTicks(10);
			context.takeScreenshot("kestrel-2-menu");

			context.getInput().typeChars("zoo");
			context.waitTicks(6);
			context.takeScreenshot("kestrel-3-search");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			for (int i = 0; i < 3; i++) context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
			context.waitTicks(4);

			// The window is 854x480, so the menu draws at 1:1 and these are its own coordinates.
			click(context, 408, 139); // the FPS card's gear
			context.waitTicks(10);
			context.takeScreenshot("kestrel-3b-options");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(4);
			click(context, 210, 157); // New profile
			context.waitTicks(4);
			click(context, 210, 157); // the new profile is active; click it to rename
			context.getInput().typeChars("Kid");
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			context.waitTicks(10);
			context.takeScreenshot("kestrel-3c-profiles");
			int profiles = context.computeOnClient(mc -> KestrelMenu.get().config().profiles.size());
			if (profiles != 2) throw new AssertionError("expected 2 profiles, got " + profiles);
			String name = context.computeOnClient(mc -> KestrelMenu.get().config().activeProfile().name);
			if (!name.equals("Kid")) throw new AssertionError("expected the profile to be renamed to Kid, got " + name);

			context.runOnClient(mc -> KestrelMenu.get().openHudEditor(mc.gui.screen(), null));
			context.waitFor(mc -> mc.gui.screen() instanceof BaseScreen s && s.logic() instanceof HudEditorLogic);
			context.waitTicks(10);
			context.takeScreenshot("kestrel-4-editor");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(4);
			context.runOnClient(mc -> {
				if (mc.gui.screen() instanceof BaseScreen s && s.logic() instanceof MenuLogic logic) {
					logic.openPage(KestrelMenu.get().feature(Fullbright.class));
				}
			});
			context.waitTicks(15);
			context.takeScreenshot("kestrel-4b-fullbright-key");
			context.runOnClient(mc -> {
				if (mc.gui.screen() instanceof BaseScreen s && s.logic() instanceof MenuLogic logic) {
					logic.openPage(KestrelMenu.get().look());
				}
			});
			context.waitTicks(15);
			context.takeScreenshot("kestrel-4c-menu-look");
			context.runOnClient(mc -> {
				if (mc.gui.screen() instanceof BaseScreen s && s.logic() instanceof MenuLogic logic) {
					logic.openPage(KestrelMenu.get().feature(Crosshair.class));
				}
			});
			context.waitTicks(15);
			context.takeScreenshot("kestrel-4d-crosshair-editor");
			context.runOnClient(mc -> KestrelMenu.get().openHudEditor(mc.gui.screen(), null));
			context.waitTicks(10);
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(4);
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(15);
			context.takeScreenshot("kestrel-5-closed");

			context.getInput().resizeWindow(1600, 900);
			context.waitTicks(5);
			context.getInput().pressKey(InputConstants.KEY_RSHIFT);
			context.waitTicks(15);
			context.takeScreenshot("kestrel-6-menu-large");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(15);
		}
		// Leaving the world lands on Kestrel's start screen; its Classic button opens Minecraft's own.
		context.waitFor(mc -> mc.gui.screen() instanceof BaseScreen s && s.logic() instanceof TitleLogic);
		context.runOnClient(mc -> KestrelMenu.get().openClassicTitle());
		context.waitFor(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen);
		context.waitTicks(10);
		context.takeScreenshot("kestrel-7-classic-title");
		boolean switchBack = context.computeOnClient(mc -> mc.gui.screen().children().stream()
			.anyMatch(w -> w instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals("Kestrel")));
		if (!switchBack) throw new AssertionError("Minecraft's title screen has no Kestrel button");
		// Put the setting back for the next run; the screen showing now stays Minecraft's.
		context.runOnClient(mc -> {
			TitleScreenFeature screens = KestrelMenu.get().feature(TitleScreenFeature.class);
			screens.set(screens.start, true);
			KestrelMenu.get().save();
		});
	}
}
