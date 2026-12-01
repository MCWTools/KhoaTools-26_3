package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;

import khoa.tools.client.feature.optimizefps.ItemOptimizer;

/** Optimize FPS: no shadow under dropped items (a radius of 0 also skips the block lookups for it). */
@Mixin(EntityRenderer.class)
public class EntityRendererShadowMixin {
	@Inject(method = "getShadowRadius", at = @At("HEAD"), cancellable = true)
	private void khoa$noItemShadow(EntityRenderState state, CallbackInfoReturnable<Float> cir) {
		if (state instanceof ItemEntityRenderState && ItemOptimizer.noShadow()) cir.setReturnValue(0.0F);
	}
}
