package dev.kestrel.menu.mixin;

import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.gameplay.Zoom;
import dev.kestrel.menu.feature.hud.Clicks;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Inject(method = "onButton", at = @At("HEAD"))
	private void kestrelmenu$countClick(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
		KestrelMenu menu = KestrelMenu.get();
		if (action == InputConstants.PRESS && menu != null && menu.platform().currentScreen() == null) Clicks.record(info.button());
	}

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void kestrelmenu$zoomScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
		Zoom zoom = KestrelMenu.zoom();
		if (zoom != null && zoom.onScroll(yOffset)) ci.cancel();
	}
}
