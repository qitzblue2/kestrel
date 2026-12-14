package dev.kestrel.menu.feature.performance;

import com.google.gson.JsonPrimitive;
import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.Setting;

/** Lowers the frame rate while the game window is in the background, so the computer stays cool and quiet. */
public final class BackgroundFps extends Feature {
	private final Setting.Slider limit = add(new Setting.Slider("limit", "FPS while in the background", 15, 10, 60, 5, ""));
	private boolean lowered;

	public BackgroundFps() {
		super("background_fps", "Background FPS", "Uses less power while you are in another window, and goes back to full speed when you come back.", Category.PERFORMANCE, "background_fps", true);
	}

	@Override
	public void onEnable() {
		// If the game closed while it was in the background, put the real limit back first.
		restore();
	}

	@Override
	public void onDisable() {
		restore();
	}

	private void restore() {
		var previous = state().values.remove("_previous");
		if (previous != null) mc().options.framerateLimit().set(previous.getAsInt());
		lowered = false;
	}

	@Override
	public void tick() {
		boolean active = mc().isWindowActive();
		if (!active && !lowered) {
			state().values.put("_previous", new JsonPrimitive(mc().options.framerateLimit().get()));
			mc().options.framerateLimit().set(get(limit).intValue());
			lowered = true;
		} else if (active && lowered) {
			restore();
		}
	}
}
