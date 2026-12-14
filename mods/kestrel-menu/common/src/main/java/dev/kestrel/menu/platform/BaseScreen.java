package dev.kestrel.menu.platform;

import dev.kestrel.menu.KestrelMenu;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Forwards input to {@link ScreenLogic}. Input works the same way in every supported version. */
public abstract class BaseScreen extends Screen {
	protected final ScreenLogic logic;

	protected BaseScreen(ScreenLogic logic) {
		super(Component.literal("Kestrel Menu"));
		this.logic = logic;
	}

	public ScreenLogic logic() {
		return logic;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return logic.mouseClicked(event.x(), event.y(), event.button()) || super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return logic.mouseReleased(event.x(), event.y(), event.button()) || super.mouseReleased(event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return logic.mouseDragged(event.x(), event.y(), event.button(), dx, dy) || super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return logic.mouseScrolled(x, y, scrollY) || super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (KestrelMenu.get().openKey().matches(event) && logic.openKeyPressed()) return true;
		return logic.keyPressed(event.key(), event.modifiers()) || super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		return logic.charTyped(event.codepoint()) || super.charTyped(event);
	}

	@Override
	public void removed() {
		logic.removed();
		super.removed();
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return logic.closeOnEscape();
	}

	@Override
	public boolean isPauseScreen() {
		return logic.pausesGame();
	}
}
