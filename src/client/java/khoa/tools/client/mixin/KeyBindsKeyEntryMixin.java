package khoa.tools.client.mixin;

import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.network.chat.Component;

import khoa.tools.client.controls.KeyEntryAccess;
import khoa.tools.client.controls.KhoaControls;
import khoa.tools.client.controls.KhoaExtraKeys;

/** Adds the "+" (add another key) button to every row of Controls > Key Binds. */
@Mixin(KeyBindsList.KeyEntry.class)
public abstract class KeyBindsKeyEntryMixin implements KeyEntryAccess {
	@Shadow
	private KeyMapping key;
	@Shadow
	private Button changeButton;
	@Shadow
	private Button resetButton;
	@Shadow
	KeyBindsList this$0;

	@Unique
	private Button khoa$plus;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void khoa$init(CallbackInfo ci) {
		khoa$plus = Button.builder(Component.literal("+"), b -> KhoaExtraKeys.beginNew(this$0, key))
			.size(20, 20)
			.tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Add another key for this control")))
			.build();
	}

	@Inject(method = "extractContent", at = @At("TAIL"))
	private void khoa$drawPlus(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float partialTick, CallbackInfo ci) {
		KhoaExtraKeys.rememberLayout(changeButton.getX(), resetButton.getX());
		khoa$plus.setPosition(changeButton.getX() - 24, changeButton.getY());
		khoa$plus.active = KhoaControls.bindings(key).size() < 8;
		khoa$plus.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	@Inject(method = "children", at = @At("RETURN"), cancellable = true)
	private void khoa$children(CallbackInfoReturnable<List<? extends GuiEventListener>> cir) {
		List<GuiEventListener> l = new ArrayList<>(cir.getReturnValue());
		l.add(khoa$plus);
		cir.setReturnValue(l);
	}

	@Inject(method = "narratables", at = @At("RETURN"), cancellable = true)
	private void khoa$narratables(CallbackInfoReturnable<List<? extends NarratableEntry>> cir) {
		List<NarratableEntry> l = new ArrayList<>(cir.getReturnValue());
		l.add(khoa$plus);
		cir.setReturnValue(l);
	}

	/** Per-row Reset also drops the extra keys. */
	@Inject(method = "lambda$new$2", at = @At("HEAD"))
	private static void khoa$resetExtras(KeyMapping mapping, KeyBindsList list, Button button, CallbackInfo ci) {
		KhoaExtraKeys.cancelIfListening();
		KhoaControls.clearExtras(mapping);
	}

	@Override
	public KeyMapping khoa$mapping() {
		return key;
	}

	@Override
	public Button khoa$changeButton() {
		return changeButton;
	}

	@Override
	public Button khoa$resetButton() {
		return resetButton;
	}
}
