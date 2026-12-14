package dev.kestrel.menu.platform;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

/** The drawing calls the menu needs. Each Minecraft version provides its own implementation. */
public interface Canvas {
	int width();

	int height();

	/** Fills a rectangle; {@code argb} must include alpha. */
	void fill(int x0, int y0, int x1, int y1, int argb);

	void text(String text, int x, int y, int argb, boolean shadow);

	int textWidth(String text);

	/** Draws a square texture of {@code textureSize} pixels, tinted, into a square of {@code size}. */
	void blitIcon(Identifier texture, int textureSize, int x, int y, int size, int argb);

	/** Draws one of the menu's icons, picking the texture size closest to the pixels it covers. */
	default void icon(String name, int x, int y, int size, int argb) {
		int pixels = Math.round(size * pose().m00() * Math.max(1, Minecraft.getInstance().getWindow().getGuiScale()));
		int textureSize = ICON_SIZES[ICON_SIZES.length - 1];
		for (int candidate : ICON_SIZES) {
			if (candidate >= pixels) {
				textureSize = candidate;
				break;
			}
		}
		blitIcon(Identifier.fromNamespaceAndPath("kestrelmenu", "textures/gui/icon/" + name + "_" + textureSize + ".png"), textureSize, x, y, size, argb);
	}

	int[] ICON_SIZES = {16, 24, 32, 48, 64, 96};

	void item(ItemStack stack, int x, int y);

	void scissor(int x0, int y0, int x1, int y1);

	void endScissor();

	Matrix3x2fStack pose();
}
