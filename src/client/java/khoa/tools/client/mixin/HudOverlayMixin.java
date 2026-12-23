package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.client.gui.Hud;
import net.minecraft.util.ARGB;

import khoa.tools.client.feature.overlay.OverlayFeature;

/** Overlays feature: scales the nether portal overlay alpha and the Nausea overlay colour (vanilla 26.3 Hud methods extractPortalOverlay / extractConfusionOverlay). */
@Mixin(Hud.class)
public abstract class HudOverlayMixin {
	@ModifyVariable(method = "extractPortalOverlay", at = @At("HEAD"), argsOnly = true)
	private float khoatools$portalAlpha(float alpha) {
		return alpha * OverlayFeature.portalFactor();
	}

	/** The Nausea overlay is drawn with a colour that is 0.2 / 0.4 / 0.2 times the effect strength; scaling it down fades the overlay out. */
	@Redirect(method = "extractConfusionOverlay", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;colorFromFloat(FFFF)I"))
	private int khoatools$poisonColor(float a, float r, float g, float b) {
		float f = OverlayFeature.poisonFactor();
		return ARGB.colorFromFloat(a, r * f, g * f, b * f);
	}
}
