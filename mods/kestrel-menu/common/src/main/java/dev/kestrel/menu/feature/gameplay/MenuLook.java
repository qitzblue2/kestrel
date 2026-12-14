package dev.kestrel.menu.feature.gameplay;

import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.Setting;
import java.util.List;

/** How the menu itself looks and moves. Opened with the palette button at the top of the menu. */
public final class MenuLook extends Feature {
	public final Setting.Color accent = add(new Setting.Color("accent", "Accent colour", 0xFFF07B2A));
	public final Setting.Choice size = add(new Setting.Choice("size", "Menu size", "Normal", List.of("Small", "Normal", "Big")));
	public final Setting.Choice motion = add(new Setting.Choice("motion", "Animations", "Smooth", List.of("Smooth", "Normal", "Snappy", "Off")));
	public final Setting.Toggle sounds = add(new Setting.Toggle("sounds", "Click sounds", true));
	public final Setting.Toggle categories = add(new Setting.Toggle("categories", "Show the group name on cards", true));
	public final Setting.Choice corners = add(new Setting.Choice("corners", "Corners", "Rounded", List.of("Square", "Rounded", "Extra round")));
	public final Setting.Slider seeThrough = add(new Setting.Slider("see_through", "Menu see-through", 5, 0, 60, 5, "%"));
	public final Setting.Color panelColor = add(new Setting.Color("panel", "Menu colour", 0xFF121217));
	public final Setting.Choice columns = add(new Setting.Choice("columns", "Cards per row", "Fit the screen", List.of("Fit the screen", "2", "3", "4", "5")));
	public final Setting.Toggle blur = add(new Setting.Toggle("blur", "Blur the game behind the menu", true));
	public final Setting.Toggle notices = add(new Setting.Toggle("notices", "Show a message when a key switches a feature", true));

	public MenuLook() {
		super("menu_look", "Menu Look", "Colours, size, animations and sounds of this menu.", Category.VISUAL, "palette", true);
	}

	@Override
	public boolean alwaysOn() {
		return true;
	}

	@Override
	public boolean hidden() {
		return true;
	}

	/** Multiplies every corner radius in the menu. */
	public float cornerScale() {
		return switch (get(corners)) {
			case "Square" -> 0.2f;
			case "Extra round" -> 1.7f;
			default -> 1f;
		};
	}

	/** How much faster or slower than normal animations run. */
	public float motionScale() {
		return switch (get(motion)) {
			case "Smooth" -> 0.75f;
			case "Snappy" -> 1.6f;
			case "Off" -> 100f;
			default -> 1f;
		};
	}
}
