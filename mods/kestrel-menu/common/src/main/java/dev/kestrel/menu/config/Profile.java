package dev.kestrel.menu.config;

import java.util.LinkedHashMap;
import java.util.Map;

/** A named set of feature states the player can switch between. */
public final class Profile {
	public String name = "Default";
	public Map<String, FeatureState> features = new LinkedHashMap<>();

	public FeatureState state(String featureId) {
		return features.computeIfAbsent(featureId, id -> new FeatureState());
	}

	public Profile copy(String newName) {
		Profile copy = new Profile();
		copy.name = newName;
		features.forEach((id, state) -> copy.features.put(id, state.copy()));
		return copy;
	}
}
