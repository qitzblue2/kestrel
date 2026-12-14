package dev.kestrel.menu.feature;

import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.config.FeatureState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Something the player can switch on and off in the menu. */
public abstract class Feature {
	public final String id;
	public final String name;
	public final String description;
	public final Category category;
	/** The icon's name in the menu's icon folder. */
	public final String icon;
	public final List<Setting<?>> settings = new ArrayList<>();
	private final boolean enabledByDefault;
	/** A key the player can set to switch this feature on and off; null for features that are always on. */
	public net.minecraft.client.KeyMapping toggleKey;

	protected Feature(String id, String name, String description, Category category, String icon, boolean enabledByDefault) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.category = category;
		this.icon = icon;
		this.enabledByDefault = enabledByDefault;
	}

	protected <S extends Setting<?>> S add(S setting) {
		settings.add(setting);
		return setting;
	}

	public FeatureState state() {
		FeatureState state = KestrelMenu.get().config().activeProfile().features.get(id);
		if (state == null) {
			state = new FeatureState();
			state.enabled = enabledByDefault;
			KestrelMenu.get().config().activeProfile().features.put(id, state);
		}
		return state;
	}

	public boolean enabled() {
		return alwaysOn() || state().enabled;
	}

	/** Settings-only features (like the menu's own look) have no ON/OFF button. */
	public boolean alwaysOn() {
		return false;
	}

	/** Hidden features are not shown as cards. */
	public boolean hidden() {
		return false;
	}

	public <T> T get(Setting<T> setting) {
		return setting.read(state());
	}

	public <T> void set(Setting<T> setting, T value) {
		setting.write(state(), value);
		onSettingsChanged();
		KestrelMenu.get().saveSoon();
	}

	/** Switches the feature, running its enable and disable hooks. */
	public void setEnabled(boolean enabled) {
		FeatureState state = state();
		if (state.enabled == enabled) return;
		state.enabled = enabled;
		if (enabled) onEnable();
		else onDisable();
		KestrelMenu.get().saveSoon();
	}

	public void resetSettings() {
		for (Setting<?> setting : settings) setting.reset(state());
		onSettingsChanged();
		KestrelMenu.get().saveSoon();
	}

	protected static Minecraft mc() {
		return Minecraft.getInstance();
	}

	public void onEnable() {}

	public void onDisable() {}

	public void onSettingsChanged() {}

	/** Runs at the end of every client tick while enabled. */
	public void tick() {}
}
