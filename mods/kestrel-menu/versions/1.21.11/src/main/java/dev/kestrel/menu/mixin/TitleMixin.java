package dev.kestrel.menu.mixin;

import dev.kestrel.menu.KestrelMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Swaps the vanilla title screen for Kestrel's start screen when that feature is on. */
@Mixin(Minecraft.class)
public abstract class TitleMixin {
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen kestrelmenu$title(Screen screen) {
		return KestrelMenu.replaceTitle(screen);
	}
}
