package khoa.tools.client.feature.portal;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;

import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.feature.KhoaFeature;
import khoa.tools.setting.Setting;

/**
 * Portal Distance: draws a box around every nether portal you can see, showing how far another portal must be so that it does not lead to the same portal on the
 * other side. Vanilla (PortalForcer in 26.3) looks for the destination portal in a SQUARE around the arrival point: 128 blocks when the destination is the
 * Overworld, 16 blocks when it is the Nether. So two Overworld portals need more than 128 blocks between them (X or Z), two Nether portals more than 16.
 */
public final class PortalDistanceFeature implements KhoaFeature {
	private static final String ID = "portaldistance";
	private static final int OVERWORLD_RADIUS = 128;
	private static final int NETHER_RADIUS = 16;
	private static final int SCAN_PERIOD = 40;
	private static final int OUTLINE_RGB = 0xB040FF;

	private static boolean on;
	private static int timer;
	private static volatile List<BlockPos> portals = List.of();
	private static int radius;
	private static ClientLevel level;

	private static int mode() {
		return Math.max(0, Math.min(1, KhoaConfig.getInt(ID, "mode", 0)));
	}

	private static int range() {
		return Math.max(32, Math.min(256, KhoaConfig.getInt(ID, "range", 160)));
	}

	@Override
	public String id() {
		return ID;
	}

	@Override
	public String displayName() {
		return "Portal Distance";
	}

	@Override
	public String description() {
		return "Draws a box around each nether portal near you: another portal inside the box links to the same portal on the other side. "
			+ "Overworld portals must be more than 128 blocks apart (X or Z), Nether portals more than 16 (vanilla looks in a square). "
			+ "2D = a flat square at the portal's height, 3D = a cube around it (the real rule ignores height). Works in the Overworld and the Nether.";
	}

	@Override
	public List<Setting> settings() {
		return List.of(
			Setting.choice("mode", "Shape", "2D = flat square at the bottom of the portal. 3D = cube around the portal.", List.of("2D", "3D"),
				PortalDistanceFeature::mode, v -> KhoaConfig.put(ID, "mode", v)),
			Setting.slider("range", "Search range (blocks)", "How far from you portals are looked for (only loaded chunks).", 32, 256,
				PortalDistanceFeature::range, v -> KhoaConfig.put(ID, "range", v)));
	}

	@Override
	public boolean persistEnabled() {
		return true;
	}

	@Override
	public boolean isActive() {
		return on;
	}

	@Override
	public void activate(Minecraft mc) {
		on = !on;
		timer = 0;
		portals = List.of();
		KhoaFeature.say(mc, "Portal Distance: " + (on ? "on" : "off"));
	}

	@Override
	public void onInit() {
		ClientTickEvents.END_CLIENT_TICK.register(PortalDistanceFeature::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
			portals = List.of();
			level = null;
		});
		LevelRenderEvents.END_EXTRACTION.register(context -> draw());
	}

	private static void tick(Minecraft mc) {
		if (!on || mc.level == null || mc.player == null || mc.isPaused()) {
			return;
		}
		if (mc.level != level) {
			level = mc.level;
			timer = 0;
			portals = List.of();
		}
		if (timer-- > 0) {
			return;
		}
		timer = SCAN_PERIOD;
		var dim = mc.level.dimension();
		radius = dim == Level.OVERWORLD ? OVERWORLD_RADIUS : dim == Level.NETHER ? NETHER_RADIUS : 0;
		portals = radius == 0 ? List.of() : scan(mc.level, mc.player.blockPosition(), range());
	}

	/** Finds the portal blocks of the loaded chunks near {@code center}, joins touching ones into portals and returns the bottom centre of each. */
	private static List<BlockPos> scan(ClientLevel lvl, BlockPos center, int range) {
		Set<Long> blocks = new HashSet<>();
		int cr = (range >> 4) + 1;
		int ccx = center.getX() >> 4;
		int ccz = center.getZ() >> 4;
		int minY = lvl.getMinY();
		for (int cx = ccx - cr; cx <= ccx + cr; cx++) {
			for (int cz = ccz - cr; cz <= ccz + cr; cz++) {
				LevelChunk chunk = lvl.getChunkSource().getChunkNow(cx, cz);
				if (chunk == null) {
					continue;
				}
				LevelChunkSection[] sections = chunk.getSections();
				for (int i = 0; i < sections.length; i++) {
					LevelChunkSection s = sections[i];
					if (s == null || s.hasOnlyAir() || !s.maybeHas(st -> st.is(Blocks.NETHER_PORTAL))) {
						continue;
					}
					for (int y = 0; y < 16; y++) {
						for (int z = 0; z < 16; z++) {
							for (int x = 0; x < 16; x++) {
								if (s.getBlockState(x, y, z).is(Blocks.NETHER_PORTAL)) {
									blocks.add(BlockPos.asLong((cx << 4) + x, minY + (i << 4) + y, (cz << 4) + z));
								}
							}
						}
					}
				}
			}
		}
		List<BlockPos> out = new ArrayList<>();
		Set<Long> seen = new HashSet<>();
		for (long start : blocks) {
			if (!seen.add(start)) {
				continue;
			}
			int minX = Integer.MAX_VALUE;
			int maxX = Integer.MIN_VALUE;
			int minYb = Integer.MAX_VALUE;
			int minZ = Integer.MAX_VALUE;
			int maxZ = Integer.MIN_VALUE;
			ArrayDeque<Long> queue = new ArrayDeque<>();
			queue.add(start);
			while (!queue.isEmpty()) {
				long p = queue.poll();
				int x = BlockPos.getX(p);
				int y = BlockPos.getY(p);
				int z = BlockPos.getZ(p);
				minX = Math.min(minX, x);
				maxX = Math.max(maxX, x);
				minYb = Math.min(minYb, y);
				minZ = Math.min(minZ, z);
				maxZ = Math.max(maxZ, z);
				for (Direction d : Direction.values()) {
					long n = BlockPos.asLong(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ());
					if (blocks.contains(n) && seen.add(n)) {
						queue.add(n);
					}
				}
			}
			out.add(new BlockPos((minX + maxX) / 2, minYb, (minZ + maxZ) / 2));
		}
		return List.copyOf(out);
	}

	private static void draw() {
		Minecraft mc = Minecraft.getInstance();
		if (!on || mc.level == null || radius == 0) {
			return;
		}
		boolean flat = mode() == 0;
		GizmoStyle style = GizmoStyle.stroke(0xFF000000 | OUTLINE_RGB, 2.0F);
		for (BlockPos p : portals) {
			double cx = p.getX() + 0.5;
			double cz = p.getZ() + 0.5;
			AABB box = flat
				? new AABB(cx - radius - 0.5, p.getY() + 0.02, cz - radius - 0.5, cx + radius + 0.5, p.getY() + 0.04, cz + radius + 0.5)
				: new AABB(cx - radius - 0.5, p.getY() - radius, cz - radius - 0.5, cx + radius + 0.5, p.getY() + radius, cz + radius + 0.5);
			Gizmos.cuboid(box, style);
		}
	}
}
