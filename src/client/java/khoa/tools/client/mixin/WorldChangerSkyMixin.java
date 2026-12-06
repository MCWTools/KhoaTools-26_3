package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import net.minecraft.client.renderer.SkyRenderer;

import khoa.tools.client.feature.worldchanger.WorldChangerFeature;

/** World Changer: turns the sun / moon / star path (the -90 degree yaw vanilla uses) by the chosen direction. */
@Mixin(SkyRenderer.class)
public abstract class WorldChangerSkyMixin {
	@ModifyConstant(method = "renderSunMoonAndStars", constant = @Constant(floatValue = -90.0F))
	private float khoa$skyYaw(float vanilla) {
		return WorldChangerFeature.skyYaw();
	}
}
