package dev.kestrel.menu.feature.gameplay;

import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.Setting;
import java.util.List;

/**
 * Kestrel's own start, world and server screens. Each one can be switched back to Minecraft's own,
 * and that choice is remembered until it is switched again from either screen.
 */
public final class TitleScreenFeature extends Feature {
	public final Setting.Toggle start = add(new Setting.Toggle("use_start", "Use Kestrel's start screen", true));
	public final Setting.Toggle worlds = add(new Setting.Toggle("use_worlds", "Use Kestrel's world list", true));
	public final Setting.Toggle servers = add(new Setting.Toggle("use_servers", "Use Kestrel's server list", true));
	public final Setting.Toggle pause = add(new Setting.Toggle("use_pause", "Use Kestrel's game menu", true));
	public final Setting.Choice side = add(new Setting.Choice("side", "Buttons on the", "Left", List.of("Left", "Middle", "Right")));
	public final Setting.Choice buttons = add(new Setting.Choice("buttons", "Button style", "Cards", List.of("Cards", "Simple", "Round")));
	public final Setting.Choice title = add(new Setting.Choice("title", "Big title", "Minecraft", List.of("Minecraft", "Kestrel", "Your name", "Hidden")));
	public final Setting.Slider dim = add(new Setting.Slider("dim", "Background darkness", 70, 0, 100, 10, "%"));
	public final Setting.Toggle blur = add(new Setting.Toggle("blur", "Blur the background", true));
	public final Setting.Color panel = add(new Setting.Color("panel", "Button colour", 0xFF141418));
	public final Setting.Toggle clock = add(new Setting.Toggle("clock", "Show the time", true));
	public final Setting.Toggle date = add(new Setting.Toggle("date", "Show the date", true));
	public final Setting.Toggle name = add(new Setting.Toggle("name", "Show your name", true));
	public final Setting.Toggle tips = add(new Setting.Toggle("tips", "Show tips", true));
	public final Setting.Toggle descriptions = add(new Setting.Toggle("descriptions", "Small text under buttons", true));
	public final Setting.Toggle version = add(new Setting.Toggle("version", "Show the Minecraft version", true));

	public TitleScreenFeature() {
		super("title_screen", "Kestrel Screens", "Kestrel's own start screen, game menu, world list and server list. Switching to Minecraft's screens is remembered.", Category.VISUAL, "title_screen", true);
	}
}
