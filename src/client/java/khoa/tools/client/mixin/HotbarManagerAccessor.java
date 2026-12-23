package khoa.tools.client.mixin;

import net.minecraft.client.HotbarManager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reload Config: marking the saved hotbars as not loaded makes the next access read hotbar.nbt again. */
@Mixin(HotbarManager.class)
public interface HotbarManagerAccessor {
	@Accessor("loaded")
	void khoatools$setLoaded(boolean loaded);
}
