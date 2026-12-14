package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.config.FeatureState;
import dev.kestrel.menu.feature.Category;
import dev.kestrel.menu.feature.Feature;
import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.ui.Draw;
import java.util.List;

/** A HUD item drawn on screen while playing, which can be moved and resized. */
public abstract class HudFeature extends Feature {
	public final Setting.Color textColor = add(new Setting.Color("text_color", "Text colour", 0xFFFFFFFF));
	public final Setting.Toggle rainbow = add(new Setting.Toggle("rainbow", "Rainbow text", false));
	public final Setting.Toggle shadow = add(new Setting.Toggle("shadow", "Text shadow", true));
	public final Setting.Toggle background = add(new Setting.Toggle("background", "Background box", true));
	public final Setting.Color backgroundColor = add(new Setting.Color("background_color", "Background colour", 0xFF1C1C21));
	public final Setting.Slider backgroundOpacity = add(new Setting.Slider("background_opacity", "Background see-through", 45, 0, 100, 5, "%"));
	public final Setting.Toggle rounded = add(new Setting.Toggle("rounded", "Rounded corners", true));
	public final Setting.Choice brackets = add(new Setting.Choice("brackets", "Brackets", "None", List.of("None", "[ ]", "( )")));
	private final float defaultX;
	private long textTick = -1;
	private Object tickValue;
	private String wrapIn;
	private String wrapBrackets;
	private String wrapOut;
	private final float defaultY;

	protected HudFeature(String id, String name, String description, String icon, boolean enabledByDefault, float defaultX, float defaultY) {
		super(id, name, description, Category.HUD, icon, enabledByDefault);
		this.defaultX = defaultX;
		this.defaultY = defaultY;
	}

	/** Size at scale 1, in GUI pixels. */
	public abstract int width(Canvas c);

	public abstract int height(Canvas c);

	/** Draws at (0, 0); the caller has already moved and scaled. */
	public abstract void draw(Canvas c, boolean preview);

	public float scale() {
		return Math.max(0.5f, Math.min(3f, state().scale <= 0 ? 1 : state().scale));
	}

	public void setScale(float scale) {
		state().scale = Math.max(0.5f, Math.min(3f, scale));
	}

	public float fractionX() {
		FeatureState s = state();
		return s.x < 0 ? defaultX : s.x;
	}

	public float fractionY() {
		FeatureState s = state();
		return s.y < 0 ? defaultY : s.y;
	}

	public void setFraction(float x, float y) {
		state().x = Math.max(0, Math.min(1, x));
		state().y = Math.max(0, Math.min(1, y));
	}

	public void resetPosition() {
		state().x = -1;
		state().y = -1;
		state().scale = 1;
	}

	/** Top-left corner on screen, in GUI pixels. */
	public int screenX(Canvas c) {
		return Math.round((c.width() - width(c) * scale()) * fractionX());
	}

	public int screenY(Canvas c) {
		return Math.round((c.height() - height(c) * scale()) * fractionY());
	}

	public void render(Canvas c, boolean preview) {
		c.pose().pushMatrix();
		c.pose().translate(screenX(c), screenY(c));
		c.pose().scale(scale(), scale());
		draw(c, preview);
		c.pose().popMatrix();
	}

	/** The text colour, or a slowly moving rainbow when that is on. {@code offset} shifts the hue along a line. */
	public int textColor(float offset) {
		if (!get(rainbow)) return get(textColor);
		float hue = ((System.currentTimeMillis() % 4000) / 4000f + offset) % 1f;
		return 0xFF000000 | (java.awt.Color.HSBtoRGB(hue, 0.55f, 1f) & 0xFFFFFF);
	}

	public int textColor() {
		return textColor(0);
	}

	/** The background box colour with its see-through amount applied. */
	public int boxColor() {
		return Draw.alpha(get(backgroundColor), 1f - get(backgroundOpacity).floatValue() / 100f);
	}

	public int radius() {
		return get(rounded) ? 4 : 0;
	}

	/** Draws the background box if it is switched on. */
	protected void box(Canvas c, int x0, int y0, int x1, int y1) {
		if (get(background)) Draw.round(c, x0, y0, x1, y1, radius(), boxColor());
	}

	/**
	 * The text {@code make} gives, worked out at most once per game tick. For text that only changes when the
	 * game ticks (positions, speed, memory, the clock), so it looks exactly the same while costing far less.
	 */
	@SuppressWarnings("unchecked")
	protected <T> T perTick(java.util.function.Supplier<T> make) {
		long now = dev.kestrel.menu.KestrelMenu.ticks();
		if (tickValue == null || now != textTick) {
			tickValue = make.get();
			textTick = now;
		}
		return (T) tickValue;
	}

	protected String wrap(String text) {
		String chosen = get(brackets);
		if (text.equals(wrapIn) && chosen.equals(wrapBrackets)) return wrapOut;
		wrapIn = text;
		wrapBrackets = chosen;
		wrapOut = switch (chosen) {
			case "[ ]" -> "[" + text + "]";
			case "( )" -> "(" + text + ")";
			default -> text;
		};
		return wrapOut;
	}

	/** The usual one-line look: a soft box with padded text. */
	protected int textBoxWidth(Canvas c, String text) {
		return c.textWidth(wrap(text)) + 10;
	}

	protected void drawTextBox(Canvas c, String text) {
		String shown = wrap(text);
		box(c, 0, 0, c.textWidth(shown) + 10, 16);
		c.text(shown, 5, 4, textColor(), get(shadow));
	}

	/** Copies the look (colours, background, corners, brackets) of this item onto {@code other}. */
	public void copyStyleTo(HudFeature other) {
		other.set(other.textColor, get(textColor));
		other.set(other.rainbow, get(rainbow));
		other.set(other.shadow, get(shadow));
		other.set(other.background, get(background));
		other.set(other.backgroundColor, get(backgroundColor));
		other.set(other.backgroundOpacity, get(backgroundOpacity));
		other.set(other.rounded, get(rounded));
		other.set(other.brackets, get(brackets));
	}
}
