package dev.kestrel.menu.ui;

import java.util.HashMap;
import java.util.Map;

/** Soft, frame-rate independent easing for hover glows, switches and page fades. */
public final class Motion {
	private final Map<String, Float> values = new HashMap<>();
	private float dt;

	/** Moves {@code value} towards {@code target}; higher speed settles sooner. */
	public static float approach(float value, float target, float dt, float speed) {
		float next = value + (target - value) * (1 - (float) Math.exp(-dt * speed));
		return Math.abs(target - next) < 0.002f ? target : next;
	}

	public static float easeOut(float t) {
		t = Math.max(0, Math.min(1, t));
		float inv = 1 - t;
		return 1 - inv * inv * inv;
	}

	public void frame(float dt) {
		this.dt = dt;
	}

	public float to(String key, boolean on) {
		return to(key, on ? 1 : 0, 12);
	}

	public float to(String key, float target, float speed) {
		float value = approach(values.getOrDefault(key, target), target, dt, speed);
		values.put(key, value);
		return value;
	}
}
