package khoa.tools.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.feature.khoacopy.KhoaCopyFeature;

final class TempCopyTest {
	private static int tick;
	private static String saved = "";

	static void start() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null || mc.level == null) return;
			try {
				step(mc, ++tick);
			} catch (Throwable t) {
				System.out.println("COPYTEST FAIL " + tick);
				t.printStackTrace();
				mc.stop();
			}
		});
	}

	private static void step(Minecraft mc, int t) {
		if (t == 40) {
			var server = mc.getSingleplayerServer();
			var origin = mc.player.blockPosition();
			var dim = mc.level.dimension();
			server.execute(() -> {
				var level = server.getLevel(dim);
				Block[] blocks = { Blocks.STONE, Blocks.DIRT, Blocks.OAK_PLANKS, Blocks.GLASS, Blocks.BRICKS };
				var random = new java.util.Random(1);
				for (var p : net.minecraft.core.BlockPos.betweenClosed(origin.offset(-32, 0, -32), origin.offset(32, 32, 32))) {
					level.setBlock(p, blocks[random.nextInt(blocks.length)].defaultBlockState(), 2 | 16);
				}
			});
		}
		if (t == 200) {
			saved = mc.keyboardHandler.getClipboard();
			KhoaConfig.put("khoacopy", "radius", 32);
			new KhoaCopyFeature().activate(mc);
			String text = mc.keyboardHandler.getClipboard();
			System.out.println("COPYTEST length " + text.length() + " prefix " + text.startsWith("khoacopy:"));
			String big = "không 😀 ".repeat(200_000);
			mc.keyboardHandler.setClipboard(big);
			System.out.println("COPYTEST unicode roundtrip " + mc.keyboardHandler.getClipboard().equals(big));
			mc.keyboardHandler.setClipboard(saved);
			mc.stop();
		}
	}
}
