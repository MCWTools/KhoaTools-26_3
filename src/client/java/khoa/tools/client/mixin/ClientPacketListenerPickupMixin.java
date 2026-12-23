package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;

import khoa.tools.client.feature.farmcounter.FarmCounterFeature;

/** Farm Counter: what the player picks up, read before the game removes the entity. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerPickupMixin {
	@Inject(method = "handleTakeItemEntity", at = @At("HEAD"))
	private void khoatools$pickup(ClientboundTakeItemEntityPacket packet, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		// the method runs once on the network thread (which only reschedules it) and once on the client thread
		if (mc.isSameThread() && mc.player != null && mc.level != null && packet.getPlayerId() == mc.player.getId()) {
			FarmCounterFeature.onPickup(mc.level.getEntity(packet.getItemId()), packet.getAmount());
		}
	}
}
