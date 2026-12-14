package dev.kestrel.menu.v26;

import dev.kestrel.menu.platform.BaseScreen;
import dev.kestrel.menu.platform.ScreenLogic;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class Screen26 extends BaseScreen {
	Screen26(ScreenLogic logic) {
		super(logic);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		if (logic.blurBackground()) super.extractBackground(graphics);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		logic.render(new Canvas26(graphics), graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
	}
}
