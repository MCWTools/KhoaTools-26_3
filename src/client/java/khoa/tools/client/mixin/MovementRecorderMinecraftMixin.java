package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;

import khoa.tools.client.feature.movementrecorder.MovementRecorderFeature;

/** Once per rendered frame (not per tick): the Movement Recorder samples / replays here, so it keeps the frame rate's precision. */
@Mixin(Minecraft.class)
public abstract class MovementRecorderMinecraftMixin {
	@Inject(method = "runTick", at = @At("HEAD"))
	private void khoatools$movementFrame(boolean advanceGameTime, CallbackInfo ci) {
		MovementRecorderFeature.frame((Minecraft) (Object) this);
	}
}
