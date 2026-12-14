package dev.kestrel.menu.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.gameplay.LowFire;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
public abstract class FireMixin {
	@Inject(method = "submitFire", at = @At("HEAD"))
	private static void kestrelmenu$lower(PoseStack poseStack, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		poseStack.pushPose();
		LowFire lowFire = KestrelMenu.lowFire();
		if (lowFire != null) poseStack.translate(0, -lowFire.offset(), 0);
	}

	@Inject(method = "submitFire", at = @At("RETURN"))
	private static void kestrelmenu$restore(PoseStack poseStack, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		poseStack.popPose();
	}
}
