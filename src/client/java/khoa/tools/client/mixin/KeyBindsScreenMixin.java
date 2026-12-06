package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

import khoa.tools.client.controls.KhoaControls;
import khoa.tools.client.controls.KhoaExtraKeys;

/** Input capture for the extra keys of Controls > Key Binds. */
@Mixin(KeyBindsScreen.class)
public abstract class KeyBindsScreenMixin {
	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void khoa$mouse(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		if (KhoaExtraKeys.listening()) {
			KhoaExtraKeys.addKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void khoa$key(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (!KhoaExtraKeys.listening()) {
			return;
		}
		if (event.isEscape() && KhoaExtraKeys.listenKeys().isEmpty()) {
			KhoaExtraKeys.escape();
		} else {
			KhoaExtraKeys.addKey(InputConstants.getKey(event));
		}
		cir.setReturnValue(true);
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void khoa$tick(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		KhoaExtraKeys.tick();
	}

	/** "Reset All" also drops every extra key. */
	@Inject(method = "lambda$addFooter$0", at = @At("HEAD"))
	private void khoa$resetAll(net.minecraft.client.gui.components.Button button, CallbackInfo ci) {
		KhoaExtraKeys.cancelIfListening();
		KhoaControls.clearAllExtras();
	}

	/** Leaving the screen while capturing must not leave the capture running. */
	@Inject(method = "removed", at = @At("HEAD"), require = 0)
	private void khoa$removed(CallbackInfo ci) {
		KhoaExtraKeys.cancelIfListening();
	}
}
