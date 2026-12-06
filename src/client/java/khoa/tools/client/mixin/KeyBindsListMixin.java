package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.gui.screens.options.controls.KeyBindsList;

import khoa.tools.client.controls.KhoaExtraKeys;

/** Keeps the extra key rows in Controls > Key Binds in sync and makes room for the "+" button. */
@Mixin(KeyBindsList.class)
public abstract class KeyBindsListMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void khoa$initRows(CallbackInfo ci) {
		KhoaExtraKeys.rebuild((KeyBindsList) (Object) this);
	}

	@Inject(method = "refreshEntries", at = @At("TAIL"))
	private void khoa$refreshRows(CallbackInfo ci) {
		KhoaExtraKeys.rebuild((KeyBindsList) (Object) this);
	}

	@Inject(method = "getRowWidth", at = @At("RETURN"), cancellable = true)
	private void khoa$wider(CallbackInfoReturnable<Integer> cir) {
		cir.setReturnValue(cir.getReturnValue() + KhoaExtraKeys.EXTRA_ROW_WIDTH);
	}
}
