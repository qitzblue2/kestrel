package dev.kestrel.boost.v26;

import dev.kestrel.boost.KestrelBoost;
import net.fabricmc.api.ClientModInitializer;

public final class KestrelBoostClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KestrelBoost.init();
	}
}
