package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

import khoa.tools.client.feature.crouchnametag.CrouchNameTagFeature;

/** See Crouched Nametags: a crouching player's name is drawn solid and through blocks. */
@Mixin(EntityRenderer.class)
public abstract class CrouchNameTagLookMixin {
	@ModifyExpressionValue(method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;I)V",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/entity/state/EntityRenderState;isDiscrete:Z"))
	private boolean khoatools$solidName(boolean discrete, @Local(argsOnly = true) EntityRenderState state) {
		return discrete && !(CrouchNameTagFeature.isOn() && state instanceof AvatarRenderState);
	}
}
