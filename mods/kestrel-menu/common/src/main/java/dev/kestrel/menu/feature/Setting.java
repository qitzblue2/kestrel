package dev.kestrel.menu.feature;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.kestrel.menu.config.FeatureState;
import java.util.List;
import java.util.Locale;

/** One option on a feature's options page. Values live in the active profile. */
public abstract sealed class Setting<T> permits Setting.Toggle, Setting.Slider, Setting.Choice, Setting.Color {
	public final String id;
	public final String label;
	public final T fallback;

	protected Setting(String id, String label, T fallback) {
		this.id = id;
		this.label = label;
		this.fallback = fallback;
	}

	public abstract T read(FeatureState state);

	public abstract void write(FeatureState state, T value);

	public void reset(FeatureState state) {
		state.values.remove(id);
	}

	public static final class Toggle extends Setting<Boolean> {
		public Toggle(String id, String label, boolean fallback) {
			super(id, label, fallback);
		}

		@Override
		public Boolean read(FeatureState state) {
			JsonElement value = state.values.get(id);
			return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() ? value.getAsBoolean() : fallback;
		}

		@Override
		public void write(FeatureState state, Boolean value) {
			state.values.put(id, new JsonPrimitive(value));
		}
	}

	public static final class Slider extends Setting<Double> {
		public final double min;
		public final double max;
		public final double step;
		public final String unit;

		public Slider(String id, String label, double fallback, double min, double max, double step, String unit) {
			super(id, label, fallback);
			this.min = min;
			this.max = max;
			this.step = step;
			this.unit = unit;
		}

		@Override
		public Double read(FeatureState state) {
			JsonElement value = state.values.get(id);
			double number = value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsDouble() : fallback;
			return clamp(number);
		}

		public double clamp(double value) {
			double stepped = step > 0 ? Math.round((value - min) / step) * step + min : value;
			return Math.max(min, Math.min(max, stepped));
		}

		@Override
		public void write(FeatureState state, Double value) {
			state.values.put(id, new JsonPrimitive(clamp(value)));
		}

		public String format(double value) {
			String number = step >= 1 ? String.valueOf((long) Math.round(value)) : String.format(Locale.ROOT, "%.1f", value);
			return number + unit;
		}
	}

	public static final class Choice extends Setting<String> {
		public final List<String> options;

		public Choice(String id, String label, String fallback, List<String> options) {
			super(id, label, fallback);
			this.options = options;
		}

		@Override
		public String read(FeatureState state) {
			JsonElement value = state.values.get(id);
			String text = value != null && value.isJsonPrimitive() ? value.getAsString() : fallback;
			return options.contains(text) ? text : fallback;
		}

		@Override
		public void write(FeatureState state, String value) {
			state.values.put(id, new JsonPrimitive(value));
		}

		public String next(String current, int direction) {
			int index = Math.max(0, options.indexOf(current));
			return options.get(Math.floorMod(index + direction, options.size()));
		}
	}

	/** A colour picked from a small palette, stored as ARGB. */
	public static final class Color extends Setting<Integer> {
		public static final List<Integer> PALETTE = List.of(
			0xFFFFFFFF, 0xFFD9D9E0, 0xFF8A8A96, 0xFF1C1C21,
			0xFFF07B2A, 0xFFF2555A, 0xFFF2B84B, 0xFF46C37B,
			0xFF5EA3F2, 0xFFB48CFF, 0xFFFF6FB5, 0xFF4CD6D6
		);

		public Color(String id, String label, int fallback) {
			super(id, label, fallback);
		}

		@Override
		public Integer read(FeatureState state) {
			JsonElement value = state.values.get(id);
			return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsInt() | 0xFF000000 : fallback;
		}

		@Override
		public void write(FeatureState state, Integer value) {
			state.values.put(id, new JsonPrimitive(value | 0xFF000000));
		}
	}
}
