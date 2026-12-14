package dev.kestrel.menu.feature.gameplay;

import com.google.gson.JsonPrimitive;
import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;

public final class ToggleSneak extends Feature {
	public ToggleSneak() {
		super("toggle_sneak", "Toggle Sneak", "Press sneak once to keep sneaking, instead of holding it.", Category.GAMEPLAY, "sneak", false);
	}

	@Override
	public void onEnable() {
		state().values.put("_previous", new JsonPrimitive(mc().options.toggleCrouch().get()));
		mc().options.toggleCrouch().set(true);
	}

	@Override
	public void onDisable() {
		var previous = state().values.remove("_previous");
		mc().options.toggleCrouch().set(previous != null && previous.getAsBoolean());
	}
}
