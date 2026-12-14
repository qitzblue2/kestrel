package dev.kestrel.menu.platform;

/** A screen's drawing and input, written once and shown by each version's screen class. */
public interface ScreenLogic {
	void render(Canvas canvas, int mouseX, int mouseY, float delta);

	default boolean mouseClicked(double x, double y, int button) {
		return false;
	}

	default boolean mouseReleased(double x, double y, int button) {
		return false;
	}

	default boolean mouseDragged(double x, double y, int button, double dx, double dy) {
		return false;
	}

	default boolean mouseScrolled(double x, double y, double amount) {
		return false;
	}

	/** Return true to stop Minecraft handling the key (including Escape). */
	default boolean keyPressed(int key, int modifiers) {
		return false;
	}

	default boolean charTyped(int codepoint) {
		return false;
	}

	/** The menu's open key was pressed while this screen is showing; return true if it was used. */
	default boolean openKeyPressed() {
		return false;
	}

	default void removed() {}

	/** Whether Escape closes this screen (the title screen never closes). */
	default boolean closeOnEscape() {
		return true;
	}

	/** Whether singleplayer stops while this screen is open, like Minecraft's game menu. */
	default boolean pausesGame() {
		return false;
	}

	/** Whether the world keeps its normal blurred and dimmed background behind this screen. */
	default boolean blurBackground() {
		return true;
	}
}
