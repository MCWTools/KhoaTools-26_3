package khoa.tools.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.ItemQuads;

/** Optimize FPS (flat dropped items): swap the quads of one model layer. */
@Mixin(ItemStackRenderState.LayerRenderState.class)
public interface ItemLayerRenderStateAccessor {
	@Accessor("quads")
	ItemQuads khoa$quads();

	@Accessor("quads")
	void khoa$setQuads(ItemQuads quads);
}
