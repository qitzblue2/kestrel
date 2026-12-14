package dev.kestrel.menu.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Everything the menu saves: the profiles and which one is in use. */
public final class MenuConfig {
	private static final Logger LOG = LoggerFactory.getLogger("Kestrel Menu");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public int version = 1;
	public int active = 0;
	public List<Profile> profiles = new ArrayList<>();

	public Profile activeProfile() {
		if (profiles.isEmpty()) profiles.add(new Profile());
		if (active < 0 || active >= profiles.size()) active = 0;
		return profiles.get(active);
	}

	public static MenuConfig load(Path path) {
		if (Files.isRegularFile(path)) {
			try {
				MenuConfig config = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), MenuConfig.class);
				if (config != null) {
					if (config.profiles == null) config.profiles = new ArrayList<>();
					config.profiles.removeIf(profile -> profile == null);
					for (Profile profile : config.profiles) {
						if (profile.features == null) profile.features = new java.util.LinkedHashMap<>();
						if (profile.name == null || profile.name.isBlank()) profile.name = "Profile";
						profile.features.values().removeIf(state -> state == null);
						profile.features.values().forEach(state -> {
							if (state.values == null) state.values = new java.util.LinkedHashMap<>();
						});
					}
					config.activeProfile();
					return config;
				}
			} catch (IOException | JsonParseException error) {
				LOG.warn("Could not read {}; starting with defaults", path, error);
			}
		}
		MenuConfig config = new MenuConfig();
		config.activeProfile();
		return config;
	}

	/** Writes to a temporary file first so a crash mid-write never leaves a broken config. */
	public void save(Path path) {
		try {
			Files.createDirectories(path.getParent());
			Path temp = path.resolveSibling(path.getFileName() + ".tmp");
			Files.writeString(temp, GSON.toJson(this), StandardCharsets.UTF_8);
			Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException error) {
			LOG.warn("Could not save {}", path, error);
		}
	}
}
