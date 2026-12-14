package dev.kestrel.menu.feature.gameplay;

import com.google.gson.JsonPrimitive;
import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.Setting;

/** Uses Minecraft's own toggle option, and remembers what it was so turning this off restores it. */
public final class ToggleSprint extends Feature {
	private final Setting.Toggle always = add(new Setting.Toggle("always", "Always sprint when walking forward", false));

	public ToggleSprint() {
		super("toggle_sprint", "Toggle Sprint", "Press sprint once to keep sprinting, instead of holding it.", Category.GAMEPLAY, "sprint", false);
	}

	@Override
	public void onEnable() {
		state().values.put("_previous", new JsonPrimitive(mc().options.toggleSprint().get()));
		mc().options.toggleSprint().set(true);
	}

	@Override
	public void onDisable() {
		var previous = state().values.remove("_previous");
		mc().options.toggleSprint().set(previous != null && previous.getAsBoolean());
	}

	@Override
	public void tick() {
		if (get(always) && mc().player != null && mc().options.keyUp.isDown() && !mc().player.isShiftKeyDown()) {
			mc().player.setSprinting(true);
		}
	}
}
