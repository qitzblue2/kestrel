package dev.kestrel.menu.v121;

import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.platform.TextWidths;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

final class Canvas121 implements Canvas {
	private final GuiGraphics g;
	private final Font font = Minecraft.getInstance().font;

	Canvas121(GuiGraphics g) {
		this.g = g;
	}

	@Override
	public int width() {
		return g.guiWidth();
	}

	@Override
	public int height() {
		return g.guiHeight();
	}

	@Override
	public void fill(int x0, int y0, int x1, int y1, int argb) {
		if ((argb >>> 24) != 0) g.fill(x0, y0, x1, y1, argb);
	}

	@Override
	public void text(String text, int x, int y, int argb, boolean shadow) {
		if ((argb >>> 24) != 0) g.drawString(font, text, x, y, argb, shadow);
	}

	@Override
	public int textWidth(String text) {
		return TextWidths.get(text, font::width);
	}

	@Override
	public void blitIcon(Identifier texture, int textureSize, int x, int y, int size, int argb) {
		if ((argb >>> 24) != 0) g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, size, size, textureSize, textureSize, textureSize, textureSize, argb);
	}

	@Override
	public void item(ItemStack stack, int x, int y) {
		g.renderItem(stack, x, y);
		g.renderItemDecorations(font, stack, x, y);
	}

	@Override
	public void scissor(int x0, int y0, int x1, int y1) {
		g.enableScissor(x0, y0, x1, y1);
	}

	@Override
	public void endScissor() {
		g.disableScissor();
	}

	@Override
	public Matrix3x2fStack pose() {
		return g.pose();
	}
}
