package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.Minecraft;

/** The game's own attack / use actions, for Auto Clicker while a menu is open (the game ignores keys then). */
@Mixin(Minecraft.class)
public interface MinecraftClickInvoker {
	@Invoker("startAttack")
	boolean khoa$startAttack();

	@Invoker("startUseItem")
	void khoa$startUseItem();

	@Invoker("continueAttack")
	void khoa$continueAttack(boolean down);

	/** Set very high by the game while a screen is open, which blocks attacking. */
	@Accessor("missTime")
	void khoa$setMissTime(int ticks);
}
