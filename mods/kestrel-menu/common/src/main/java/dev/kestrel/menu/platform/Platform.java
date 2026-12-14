package dev.kestrel.menu.platform;

import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;

/** Things that differ between Minecraft versions, provided by each version's entrypoint. */
public interface Platform {
	KeyMapping registerKey(KeyMapping key);

	/** Draws something on the in-game HUD every frame. */
	void registerHud(Consumer<Canvas> renderer);

	@Nullable Screen currentScreen();

	void setScreen(@Nullable Screen screen);

	/** Adds a widget to another mod's or Minecraft's screen after it is set up. */
	void addButton(Screen screen, net.minecraft.client.gui.components.AbstractWidget button);

	/**
	 * Lets the menu draw its own crosshair. {@code custom} returns true when it drew one (or none should show),
	 * false to keep the normal crosshair.
	 */
	void overrideCrosshair(java.util.function.Predicate<Canvas> custom);

	/** Plays the normal button click sound. */
	void click();

	/** The overworld clock in ticks; Minecraft renamed it between versions. */
	long dayTime(net.minecraft.world.level.Level level);

	/** Leaves the world or server, like Minecraft's Disconnect and Save and Quit buttons. */
	void leaveWorld();

	/**
	 * Minecraft's extra screen for the current world, or null when there is none: World Options in 26.x,
	 * Open to LAN in 1.21 singleplayer.
	 */
	@Nullable Screen worldScreen(Screen parent);

	/** The label for {@link #worldScreen}. */
	String worldScreenLabel();

	/** Creates the version's screen class around the shared screen logic. */
	Screen createScreen(ScreenLogic logic);
}
