package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;

import khoa.tools.client.feature.fog.FogFeature;

/** Fog feature: edits the fog data after vanilla (and other mods) filled it. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	@Shadow
	protected abstract FogType getFogType(Camera camera);

	@Inject(method = "setupFog", at = @At("RETURN"))
	private void khoa$fog(Camera camera, int renderDistance, DeltaTracker delta, float partialTick, ClientLevel level, CallbackInfoReturnable<FogData> cir) {
		FogData data = cir.getReturnValue();
		if (data != null) {
			FogFeature.apply(data, this.getFogType(camera), level.dimension());
		}
	}
}
