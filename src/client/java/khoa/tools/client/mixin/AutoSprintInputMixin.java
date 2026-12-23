package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;

import khoa.tools.client.feature.automation.AutoSprintFeature;
import khoa.tools.client.feature.camera.CameraWatch;

/**
 * Auto Sprint sets the sprint bit of this tick's input directly, so it works the same in "hold" and "toggle" sprint mode
 * and never touches the sprint key (no latch to flip or to fight with the player's own key presses).
 */
@Mixin(KeyboardInput.class)
public abstract class AutoSprintInputMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void khoatools$autoSprint(CallbackInfo ci) {
		if (!AutoSprintFeature.isOn() || CameraWatch.isWatching()) {
			return;
		}
		KeyboardInput self = (KeyboardInput) (Object) this;
		Input in = self.keyPresses;
		if (!in.sprint()) {
			self.keyPresses = new Input(in.forward(), in.backward(), in.left(), in.right(), in.jump(), in.shift(), true);
		}
	}
}
