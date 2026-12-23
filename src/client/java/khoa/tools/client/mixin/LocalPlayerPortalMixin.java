package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;

import khoa.tools.client.feature.overlay.OverlayFeature;

/** Overlays feature: vanilla closes every screen that does not say isAllowedInPortal() while you stand in a nether portal; with the setting on they all stay open. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerPortalMixin {
	@Redirect(method = "handlePortalTransitionEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;isAllowedInPortal()Z"))
	private boolean khoatools$allowInPortal(Screen screen) {
		return OverlayFeature.keepScreenInPortal() || screen.isAllowedInPortal();
	}
}
