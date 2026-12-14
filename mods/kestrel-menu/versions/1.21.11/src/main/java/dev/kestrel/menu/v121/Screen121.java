package dev.kestrel.menu.v121;

import dev.kestrel.menu.platform.BaseScreen;
import dev.kestrel.menu.platform.ScreenLogic;
import net.minecraft.client.gui.GuiGraphics;

final class Screen121 extends BaseScreen {
	Screen121(ScreenLogic logic) {
		super(logic);
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (logic.blurBackground()) super.renderBackground(graphics, mouseX, mouseY, delta);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		logic.render(new Canvas121(graphics), mouseX, mouseY, delta);
	}
}
