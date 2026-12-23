package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import khoa.tools.client.feature.crouchnametag.CrouchNameTagFeature;

/** See Crouched Nametags: a crouching player does not get the shorter name tag range. */
@Mixin(LivingEntityRenderer.class)
public abstract class CrouchNameTagRangeMixin {
	@ModifyExpressionValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isDiscrete()Z"))
	private boolean khoatools$fullRange(boolean discrete, LivingEntity entity, double distanceToCameraSq) {
		return discrete && !(CrouchNameTagFeature.isOn() && entity instanceof Player);
	}
}
