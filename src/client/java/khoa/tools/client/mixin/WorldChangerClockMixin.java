package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.ClientClockManager;

import khoa.tools.client.feature.worldchanger.WorldChangerFeature;

/** World Changer: the client clock shows the chosen tick of the day and stands still. */
@Mixin(ClientClockManager.ClientClockInstance.class)
public abstract class WorldChangerClockMixin {
	@Inject(method = "totalTicks", at = @At("RETURN"), cancellable = true)
	private void khoa$totalTicks(CallbackInfoReturnable<Long> cir) {
		if (WorldChangerFeature.timeActive()) {
			cir.setReturnValue(WorldChangerFeature.fixedTotalTicks(cir.getReturnValueJ()));
		}
	}

	@Inject(method = "partialTick", at = @At("RETURN"), cancellable = true)
	private void khoa$partialTick(CallbackInfoReturnable<Float> cir) {
		if (WorldChangerFeature.timeActive()) {
			cir.setReturnValue(0.0F);
		}
	}

	@Inject(method = "isPaused", at = @At("RETURN"), cancellable = true)
	private void khoa$paused(CallbackInfoReturnable<Boolean> cir) {
		if (WorldChangerFeature.timeActive()) {
			cir.setReturnValue(true);
		}
	}
}
