package dev.kestrel.boost.test;

import java.util.Arrays;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Development-only frame-time benchmark, switched on with {@code -Dkboost.bench=true} (the runBenchmark task).
 * Once a world is open it waits for the chunks to build, then turns the camera in a full circle while timing
 * every frame, prints one KBOOST_RESULT line and closes the game. Unlike a client game test the game runs
 * freely here, so the frame rate is real.
 */
public final class Benchmark implements ClientModInitializer {
	private static final int MAX_FRAMES = 2_000_000;
	private static final long[] FRAMES = new long[MAX_FRAMES];
	private static int count;
	private static boolean recording;
	private static int ticks;
	private static int menuTicks;
	private static boolean opened;

	@Override
	public void onInitializeClient() {
		if (!Boolean.getBoolean("kboost.bench")) return;
		int warmup = Integer.getInteger("kboost.warmup", 600);
		int measure = Integer.getInteger("kboost.seconds", 40) * 20;
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("kestrelboost-test", "frames"), graphics -> {
			if (recording && count < MAX_FRAMES) FRAMES[count++] = System.nanoTime();
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null || mc.level == null) {
				// Open the benchmark world ourselves once the game has started up.
				if (!opened && ++menuTicks > 40) {
					opened = true;
					mc.options.onboardAccessibility = false;
					mc.createWorldOpenFlows().openWorld("bench", () -> {});
				}
				return;
			}
			ticks++;
			if (ticks == 1) {
				mc.options.framerateLimit().set(260);
				mc.options.enableVsync().set(false);
				mc.options.renderDistance().set(Integer.getInteger("kboost.distance", 12));
				mc.options.pauseOnLostFocus = false;
				// Otherwise Minecraft drops to 30 FPS after a minute without input.
				mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
			}
			if (ticks < warmup) return;
			int t = ticks - warmup;
			if (t == 0) {
				count = 0;
				recording = true;
			}
			mc.player.setYRot(360f * t / measure);
			mc.player.setXRot(10f);
			if (t >= measure) {
				recording = false;
				report(count);
				mc.stop();
			}
		});
	}

	private static void report(int n) {
		if (n < 3) {
			System.out.println("KBOOST_RESULT frames=" + n);
			return;
		}
		double[] ms = new double[n - 1];
		for (int i = 1; i < n; i++) ms[i - 1] = (FRAMES[i] - FRAMES[i - 1]) / 1e6;
		double total = (FRAMES[n - 1] - FRAMES[0]) / 1e9;
		double[] sorted = ms.clone();
		Arrays.sort(sorted);
		int k = Math.max(1, sorted.length / 100);
		double worst = 0;
		for (int i = sorted.length - k; i < sorted.length; i++) worst += sorted[i];
		worst /= k;
		System.out.printf("KBOOST_RESULT frames=%d seconds=%.1f avg_fps=%.1f median_ms=%.3f p99_ms=%.3f low1_fps=%.1f%n",
			n, total, (n - 1) / total, sorted[sorted.length / 2], sorted[(int) (sorted.length * 0.99)], 1000 / worst);
	}

	static Minecraft mc() {
		return Minecraft.getInstance();
	}
}
