package dev.kestrel.menu.feature.gameplay;

import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;
import net.minecraft.server.packs.repository.PackRepository;

/** Switches a small built-in resource pack that removes the streaks from glass. */
public final class ClearGlass extends Feature {
	public static final String PACK_PATH = "clear_glass";

	public ClearGlass() {
		super("clear_glass", "Clear Glass", "Makes glass see-through with only a thin edge.", Category.VISUAL, "clear_glass", false);
	}

	public static String packId() {
		return KestrelMenu.MOD_ID + ":" + PACK_PATH;
	}

	private void apply(boolean on) {
		PackRepository packs = mc().getResourcePackRepository();
		boolean changed = on ? packs.addPack(packId()) : packs.removePack(packId());
		if (changed) {
			mc().options.updateResourcePacks(packs);
		}
	}

	@Override
	public void onEnable() {
		apply(true);
	}

	@Override
	public void onDisable() {
		apply(false);
	}
}
