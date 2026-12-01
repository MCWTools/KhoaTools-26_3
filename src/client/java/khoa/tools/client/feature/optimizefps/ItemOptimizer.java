package khoa.tools.client.feature.optimizefps;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.mixin.ItemLayerRenderStateAccessor;
import khoa.tools.client.mixin.ItemStackRenderStateAccessor;

/**
 * Dropped item part of Optimize FPS: the item limit (separate from the entity limit) and the optimizations that make
 * items cheaper to draw. Everything here only changes rendering on this client; pickup, merging and physics are untouched.
 */
public final class ItemOptimizer {
	/** Hide Stacked Duplicates: identical items inside the same cell of this size (blocks) are drawn once. */
	private static final double CELL_SIZE = 0.5;
	/** Same threshold vanilla uses to tell a flat item model from a block shaped one. */
	private static final double FLAT_DEPTH = 0.0625;
	private static final int MAX_CACHED_MODELS = 4096;

	private record Cell(long x, long y, long z, int stackHash) {
	}

	private static final IntOpenHashSet DUPLICATES = new IntOpenHashSet();
	private static final IntOpenHashSet ALLOWED = new IntOpenHashSet();
	/** Full item quads -> front and back quads only. Render thread only. */
	private static final IdentityHashMap<ItemQuads, ItemQuads> FLAT_QUADS = new IdentityHashMap<>();

	private ItemOptimizer() {
	}

	/** -1 = no limit, 0 = hide all dropped items, N = show the N nearest. */
	public static int limit() {
		return OptimizeFpsFeature.enabled() ? KhoaConfig.getInt("optimizefps", "item", -1) : -1;
	}

	private static boolean flag(String key) {
		return OptimizeFpsFeature.enabled() && KhoaConfig.getBool("optimizefps", key, false);
	}

	public static boolean singleModel() {
		return flag("item_single");
	}

	public static boolean flatModel() {
		return flag("item_flat");
	}

	public static boolean noShadow() {
		return flag("item_no_shadow");
	}

	public static boolean hideDuplicates() {
		return flag("item_hide_duplicates");
	}

	static void clear() {
		DUPLICATES.clear();
		ALLOWED.clear();
		FLAT_QUADS.clear();
	}

	/** Once per client tick: decide which item entities are not drawn. */
	static void recompute(Minecraft mc) {
		DUPLICATES.clear();
		ALLOWED.clear();
		if (!flatModel()) FLAT_QUADS.clear();
		int limit = limit();
		boolean dedupe = hideDuplicates();
		LocalPlayer self = mc.player;
		if (mc.level == null || self == null || (limit <= 0 && !dedupe)) return;

		List<ItemEntity> shown = new ArrayList<>();
		HashMap<Cell, ItemStack> cells = dedupe ? new HashMap<>() : null;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ItemEntity item)) continue;
			if (dedupe) {
				ItemStack stack = item.getItem();
				Cell cell = new Cell(Mth.lfloor(item.getX() / CELL_SIZE), Mth.lfloor(item.getY() / CELL_SIZE),
					Mth.lfloor(item.getZ() / CELL_SIZE), ItemStack.hashItemAndComponents(stack));
				ItemStack first = cells.putIfAbsent(cell, stack);
				if (first != null && ItemStack.isSameItemSameComponents(first, stack)) {
					DUPLICATES.add(item.getId());
					continue;
				}
			}
			shown.add(item);
		}
		if (limit <= 0) return;
		if (shown.size() > limit) {
			shown.sort((a, b) -> Double.compare(a.distanceToSqr(self), b.distanceToSqr(self)));
		}
		for (int i = 0, n = Math.min(limit, shown.size()); i < n; i++) {
			ALLOWED.add(shown.get(i).getId());
		}
	}

	public static boolean isHidden(ItemEntity item) {
		if (hideDuplicates() && DUPLICATES.contains(item.getId())) return true;
		int limit = limit();
		if (limit < 0) return false;
		return limit == 0 || !ALLOWED.contains(item.getId());
	}

	/** Called after the vanilla render state of a dropped item was filled (ItemEntityRendererMixin). */
	public static void simplify(ItemEntityRenderState state) {
		if (singleModel() && state.count > 1) state.count = 1;
		if (flatModel()) flatten(state.item);
	}

	/**
	 * A flat item is a thin 3D slab: a front face, a back face and a small quad for every pixel step of its outline.
	 * Only the front and back face are kept. Block shaped and special (chest, shield, head, ...) models are left alone.
	 */
	private static void flatten(ItemStackRenderState item) {
		if (item.isEmpty() || item.getModelBoundingBox().getZsize() > FLAT_DEPTH) return;
		ItemStackRenderStateAccessor access = (ItemStackRenderStateAccessor) item;
		Object[] layers = access.khoa$layers();
		for (int i = 0, n = access.khoa$activeLayerCount(); i < n; i++) {
			ItemLayerRenderStateAccessor layer = (ItemLayerRenderStateAccessor) layers[i];
			ItemQuads full = layer.khoa$quads();
			if (full == null || full.isEmpty()) continue;
			if (FLAT_QUADS.size() >= MAX_CACHED_MODELS) FLAT_QUADS.clear();
			layer.khoa$setQuads(FLAT_QUADS.computeIfAbsent(full, ItemOptimizer::frontAndBack));
		}
	}

	private static ItemQuads frontAndBack(ItemQuads full) {
		List<BakedQuad> faces = new ArrayList<>(2);
		for (BakedQuad quad : full.all()) {
			if (quad.direction() == Direction.SOUTH || quad.direction() == Direction.NORTH) faces.add(quad);
		}
		return faces.isEmpty() || faces.size() == full.all().size() ? full : ItemQuads.split(faces);
	}
}
