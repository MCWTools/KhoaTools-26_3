package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;

import khoa.tools.client.controls.KhoaControls;

/** Routes every key / mouse event through {@link KhoaControls}: chords with modifiers, several bindings per control. */
@Mixin(KeyMapping.class)
public abstract class KeyMappingDispatchMixin {
	@Inject(method = "set", at = @At("HEAD"), cancellable = true)
	private static void khoa$set(InputConstants.Key key, boolean pressed, CallbackInfo ci) {
		KhoaControls.onSet(key, pressed);
		ci.cancel();
	}

	@Inject(method = "click", at = @At("HEAD"), cancellable = true)
	private static void khoa$click(InputConstants.Key key, CallbackInfo ci) {
		KhoaControls.onClick(key);
		ci.cancel();
	}

	@Inject(method = "releaseAll", at = @At("TAIL"))
	private static void khoa$releaseAll(CallbackInfo ci) {
		KhoaControls.clearActive();
	}

	@Inject(method = "setAll", at = @At("TAIL"))
	private static void khoa$setAll(CallbackInfo ci) {
		KhoaControls.resync();
	}
}
