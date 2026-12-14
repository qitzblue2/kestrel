package dev.kestrel.menu.v26;

import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.gameplay.ClearGlass;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.platform.Platform;
import dev.kestrel.menu.platform.ScreenLogic;
import java.util.function.Consumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

public final class KestrelMenuClient implements ClientModInitializer, Platform {
	@Override
	public void onInitializeClient() {
		ResourceLoader.registerBuiltinPack(
			Identifier.fromNamespaceAndPath(KestrelMenu.MOD_ID, ClearGlass.PACK_PATH),
			FabricLoader.getInstance().getModContainer(KestrelMenu.MOD_ID).orElseThrow(),
			Component.literal("Kestrel Clear Glass"),
			PackActivationType.NORMAL
		);
		KestrelMenu.init(this);
	}

	@Override
	public KeyMapping registerKey(KeyMapping key) {
		return KeyMappingHelper.registerKeyMapping(key);
	}

	@Override
	public void registerHud(Consumer<Canvas> renderer) {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(KestrelMenu.MOD_ID, "hud"), graphics -> renderer.accept(new Canvas26(graphics)));
	}

	@Override
	public void addButton(Screen screen, net.minecraft.client.gui.components.AbstractWidget button) {
		net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).add(button);
	}

	@Override
	public void overrideCrosshair(java.util.function.Predicate<Canvas> custom) {
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> graphics -> { if (!custom.test(new Canvas26(graphics))) original.extractRenderState(graphics); });
	}

	@Override
	public @Nullable Screen currentScreen() {
		return Minecraft.getInstance().gui.screen();
	}

	@Override
	public void setScreen(@Nullable Screen screen) {
		Minecraft.getInstance().gui.setScreen(screen);
	}

	@Override
	public long dayTime(net.minecraft.world.level.Level level) {
		return level.getOverworldClockTime();
	}

	@Override
	public void click() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
	}

	@Override
	public Screen createScreen(ScreenLogic logic) {
		return new Screen26(logic);
	}

	@Override
	public void leaveWorld() {
		Minecraft.getInstance().disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE);
	}

	@Override
	public @Nullable Screen worldScreen(Screen parent) {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null ? null : new net.minecraft.client.gui.screens.WorldOptionsScreen(parent, mc.level);
	}

	@Override
	public String worldScreenLabel() {
		return "World options";
	}
}
