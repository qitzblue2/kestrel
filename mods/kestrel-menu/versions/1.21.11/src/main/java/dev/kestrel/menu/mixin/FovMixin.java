package dev.kestrel.menu.mixin;

import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.gameplay.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class FovMixin {
	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void kestrelmenu$zoom(Camera camera, float partialTicks, boolean useFovSetting, CallbackInfoReturnable<Float> cir) {
		Zoom zoom = KestrelMenu.zoom();
		if (zoom != null && useFovSetting) {
			double multiplier = zoom.fovMultiplier();
			if (multiplier != 1) cir.setReturnValue((float) (cir.getReturnValueF() * multiplier));
		}
	}
}
