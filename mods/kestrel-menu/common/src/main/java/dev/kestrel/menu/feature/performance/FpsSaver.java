package dev.kestrel.menu.feature.performance;

import com.google.gson.JsonPrimitive;
import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.Setting;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

/**
 * Turns down the game's most expensive extras for more FPS. What each option was before is remembered, so
 * switching this off puts everything back.
 */
public final class FpsSaver extends Feature {
	private final Setting.Toggle clouds = add(new Setting.Toggle("clouds", "Turn clouds off", true));
	private final Setting.Toggle particles = add(new Setting.Toggle("particles", "Fewest particles", true));
	private final Setting.Toggle shadows = add(new Setting.Toggle("shadows", "No shadows under mobs", true));
	private final Setting.Toggle blend = add(new Setting.Toggle("blend", "Simple biome colour blending", true));

	public FpsSaver() {
		super("fps_saver", "FPS Saver", "Turns off clouds, extra particles and mob shadows for more FPS. Off puts them back.", Category.PERFORMANCE, "fps_saver", false);
	}

	private void remember(String key, String value) {
		state().values.putIfAbsent("_" + key, new JsonPrimitive(value));
	}

	private String recall(String key) {
		var value = state().values.remove("_" + key);
		return value == null ? null : value.getAsString();
	}

	@Override
	public void onEnable() {
		Options o = mc().options;
		if (get(clouds)) {
			remember("clouds", o.cloudStatus().get().name());
			o.cloudStatus().set(CloudStatus.OFF);
		}
		if (get(particles)) {
			remember("particles", o.particles().get().name());
			o.particles().set(ParticleStatus.MINIMAL);
		}
		if (get(shadows)) {
			remember("shadows", String.valueOf(o.entityShadows().get()));
			o.entityShadows().set(false);
		}
		if (get(blend)) {
			remember("blend", String.valueOf(o.biomeBlendRadius().get()));
			if (o.biomeBlendRadius().get() > 1) o.biomeBlendRadius().set(1);
		}
	}

	@Override
	public void onDisable() {
		Options o = mc().options;
		String value;
		if ((value = recall("clouds")) != null) o.cloudStatus().set(CloudStatus.valueOf(value));
		if ((value = recall("particles")) != null) o.particles().set(ParticleStatus.valueOf(value));
		if ((value = recall("shadows")) != null) o.entityShadows().set(Boolean.parseBoolean(value));
		if ((value = recall("blend")) != null) o.biomeBlendRadius().set(Integer.parseInt(value));
	}

	@Override
	public void onSettingsChanged() {
		if (!enabled()) return;
		onDisable();
		onEnable();
	}
}
