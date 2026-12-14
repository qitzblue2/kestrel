package dev.kestrel.menu.config;

import com.google.gson.JsonElement;
import java.util.LinkedHashMap;
import java.util.Map;

/** One feature's saved state inside a profile. */
public final class FeatureState {
	public boolean enabled;
	public Map<String, JsonElement> values = new LinkedHashMap<>();
	/** HUD position as a fraction of the free space on screen, so it survives resizing. */
	public float x = -1;
	public float y = -1;
	public float scale = 1;

	public FeatureState copy() {
		FeatureState copy = new FeatureState();
		copy.enabled = enabled;
		values.forEach((key, value) -> copy.values.put(key, value.deepCopy()));
		copy.x = x;
		copy.y = y;
		copy.scale = scale;
		return copy;
	}
}
