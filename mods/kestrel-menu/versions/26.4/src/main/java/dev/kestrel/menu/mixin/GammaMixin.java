package dev.kestrel.menu.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.gameplay.Fullbright;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightmapRenderStateExtractor.class)
public abstract class GammaMixin {
	@WrapOperation(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
	private Object kestrelmenu$fullbright(OptionInstance<?> option, Operation<Object> original) {
		Fullbright fullbright = KestrelMenu.fullbright();
		if (fullbright != null && option == Minecraft.getInstance().options.gamma()) return fullbright.gamma();
		return original.call(option);
	}
}
