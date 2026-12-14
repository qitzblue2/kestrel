package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.ui.Draw;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;

public final class KeystrokesHud extends HudFeature {
	private final Setting.Color pressedColor = add(new Setting.Color("pressed_color", "Pressed colour", 0xFFF07B2A));
	private final Setting.Toggle showMouse = add(new Setting.Toggle("show_mouse", "Show mouse buttons", true));
	private final Setting.Toggle showSpace = add(new Setting.Toggle("show_space", "Show jump bar", true));
	private final Map<String, Float> glow = new HashMap<>();
	private long lastFrame = System.nanoTime();

	public KeystrokesHud() {
		super("keystrokes", "Keystrokes", "Shows which movement keys and mouse buttons you press.", "keystrokes", false, 0.01f, 0.75f);
	}

	private static final int KEY = 22;
	private static final int GAP = 2;

	@Override
	public int width(Canvas c) {
		return KEY * 3 + GAP * 2;
	}

	@Override
	public int height(Canvas c) {
		int h = KEY * 2 + GAP;
		if (get(showMouse)) h += KEY + GAP;
		if (get(showSpace)) h += 10 + GAP;
		return h;
	}

	private float glow(String id, boolean down, float dt) {
		float now = glow.getOrDefault(id, 0f);
		float target = down ? 1f : 0f;
		// Ease towards the target so presses fade in and out instead of blinking.
		now += (target - now) * Math.min(1f, dt * 18f);
		glow.put(id, now);
		return now;
	}

	private void key(Canvas c, String id, String label, KeyMapping mapping, int x, int y, int w, int h, float dt) {
		float t = glow(id, mapping.isDown(), dt);
		int fill = get(background) ? Draw.mix(boxColor(), Draw.alpha(get(pressedColor), 0.9f), t) : Draw.alpha(get(pressedColor), 0.9f * t);
		Draw.round(c, x, y, x + w, y + h, radius(), fill);
		int text = Draw.mix(textColor((x + y) / 200f), 0xFF101014, t * 0.8f);
		c.text(label, x + (w - c.textWidth(label)) / 2, y + (h - 8) / 2, text, get(shadow) && t < 0.5f);
	}

	private final int[] mouseCounts = {-1, -1};
	private final String[] mouseLabels = new String[2];

	/** "LMB 7", rebuilt only when the count changes. */
	private String mouseLabel(int button, String prefix, int count) {
		if (mouseCounts[button] != count) {
			mouseCounts[button] = count;
			mouseLabels[button] = prefix + count;
		}
		return mouseLabels[button];
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - lastFrame) / 1_000_000_000f);
		lastFrame = now;
		Options o = mc().options;
		key(c, "w", "W", o.keyUp, KEY + GAP, 0, KEY, KEY, dt);
		key(c, "a", "A", o.keyLeft, 0, KEY + GAP, KEY, KEY, dt);
		key(c, "s", "S", o.keyDown, KEY + GAP, KEY + GAP, KEY, KEY, dt);
		key(c, "d", "D", o.keyRight, (KEY + GAP) * 2, KEY + GAP, KEY, KEY, dt);
		int y = (KEY + GAP) * 2;
		if (get(showMouse)) {
			int half = (width(c) - GAP) / 2;
			key(c, "lmb", mouseLabel(0, "LMB ", Clicks.left()), o.keyAttack, 0, y, half, KEY, dt);
			key(c, "rmb", mouseLabel(1, "RMB ", Clicks.right()), o.keyUse, half + GAP, y, width(c) - half - GAP, KEY, dt);
			y += KEY + GAP;
		}
		if (get(showSpace)) {
			float t = glow("space", o.keyJump.isDown(), dt);
			int fill = get(background) ? Draw.mix(boxColor(), Draw.alpha(get(pressedColor), 0.9f), t) : Draw.alpha(get(pressedColor), 0.9f * t);
			Draw.round(c, 0, y, width(c), y + 10, Math.min(3, radius()), fill);
			c.fill(width(c) / 2 - 10, y + 4, width(c) / 2 + 10, y + 5, Draw.mix(textColor(), 0xFF101014, t * 0.8f));
		}
	}
}
