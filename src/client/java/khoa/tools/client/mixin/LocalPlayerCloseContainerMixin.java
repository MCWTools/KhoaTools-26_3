package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;

import khoa.tools.client.feature.setting.SettingFeature;

/**
 * A server (or an anti-cheat plugin) sends ClientboundContainerClose when you are teleported or hit. The game answers with
 * LocalPlayer.clientSideCloseContainer(), which closes WHATEVER screen is open, including the chat you are typing in. With the setting on, the
 * chat screen is left open (the container state is still reset: only the setScreen(null) is skipped).
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerCloseContainerMixin {
	@Redirect(method = "clientSideCloseContainer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V"))
	private void khoatools$keepChat(Gui gui, Screen screen) {
		if (screen == null && gui.screen() instanceof ChatScreen && SettingFeature.keepChat()) {
			return;
		}
		gui.setScreen(screen);
	}
}
