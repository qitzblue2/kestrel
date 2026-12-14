package dev.kestrel.menu.feature;

public enum Category {
	HUD("HUD", 0xFF5EA3F2),
	GAMEPLAY("Gameplay", 0xFF46C37B),
	VISUAL("Visual", 0xFFB48CFF),
	PERFORMANCE("Performance", 0xFFF2B84B);

	public final String label;
	public final int color;

	Category(String label, int color) {
		this.label = label;
		this.color = color;
	}
}
