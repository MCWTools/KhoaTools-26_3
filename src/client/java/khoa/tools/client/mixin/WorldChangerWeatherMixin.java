package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;

import khoa.tools.client.feature.worldchanger.WorldChangerFeature;

/** World Changer: forces the rain / thunder level of the CLIENT level only (the integrated server's level is not touched). */
@Mixin(Level.class)
public abstract class WorldChangerWeatherMixin {
	@Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true)
	private void khoa$rain(float partialTick, CallbackInfoReturnable<Float> cir) {
		float forced = WorldChangerFeature.forcedRain();
		if (forced >= 0.0F && (Object) this instanceof ClientLevel) {
			cir.setReturnValue(forced);
		}
	}

	@Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true)
	private void khoa$thunder(float partialTick, CallbackInfoReturnable<Float> cir) {
		float forced = WorldChangerFeature.forcedThunder();
		if (forced >= 0.0F && (Object) this instanceof ClientLevel) {
			cir.setReturnValue(forced);
		}
	}
}
