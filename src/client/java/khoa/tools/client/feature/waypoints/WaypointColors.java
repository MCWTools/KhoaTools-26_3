package khoa.tools.client.feature.waypoints;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * Colour of a new waypoint: a random shade that fits the biome at its position and is clearly different from the colours of the waypoints that
 * already exist. When every shade of the biome is taken, any random colour that is still different. Differences are measured in OKLab, which
 * follows what the eye sees much better than RGB.
 */
final class WaypointColors {
	/** OKLab distance under which two colours count as "too similar". */
	static final double MIN_DISTANCE = 0.085;
	private static final int RANDOM_TRIES = 400;
	private static final Random RANDOM = new Random();

	private WaypointColors() {
	}

	/** The colour for a new waypoint at {@code pos} in the current world. */
	static int pick(Minecraft mc, BlockPos pos) {
		String biome = mc.level.getBiome(pos).unwrapKey().map(key -> key.identifier().getPath()).orElse("");
		List<Integer> used = new ArrayList<>();
		for (Waypoint w : WaypointStore.current(mc)) {
			if (!w.death) {
				used.add(w.rgb);
			}
		}
		return pick(biome, used, RANDOM);
	}

	static int pick(String biome, Collection<Integer> used, Random random) {
		List<Integer> free = new ArrayList<>();
		for (int shade : shades(biome)) {
			if (closest(shade, used) >= MIN_DISTANCE) {
				free.add(shade);
			}
		}
		if (!free.isEmpty()) {
			return free.get(random.nextInt(free.size()));
		}
		// every shade of the biome is taken: any bright colour that is different enough, else the most different one found
		int best = 0xFFFFFF;
		double bestDistance = -1;
		for (int i = 0; i < RANDOM_TRIES; i++) {
			int rgb = java.awt.Color.HSBtoRGB(random.nextFloat(), 0.25F + random.nextFloat() * 0.75F, 0.5F + random.nextFloat() * 0.5F) & 0xFFFFFF;
			double distance = closest(rgb, used);
			if (distance >= MIN_DISTANCE) {
				return rgb;
			}
			if (distance > bestDistance) {
				best = rgb;
				bestDistance = distance;
			}
		}
		return best;
	}

	/** Shades (main colour, lighter, darker, neighbours) of a biome path such as "cherry_grove". Empty for an unknown (modded) biome. */
	static int[] shades(String b) {
		// the order matters: the specific names come before the words they contain
		if (b.contains("cherry")) {
			return new int[] { 0xFF8FC4, 0xFFC1DD, 0xFF5FA8, 0xE0408C, 0xB52D6E, 0xFFA3B8, 0xF27BD6 };
		}
		if (b.contains("pale_garden")) {
			return new int[] { 0xD8D6D0, 0xB4B2AC, 0x8C8A86, 0xF2EFE6, 0xE08A3C };
		}
		if (b.contains("mushroom")) {
			return new int[] { 0xC77DBA, 0x9B5C95, 0xE04848, 0xE8B0DC, 0x7A3F78 };
		}
		if (b.contains("flower") || b.contains("sunflower")) {
			return new int[] { 0xFFD83D, 0xFFB020, 0xFF6F91, 0xC774E8, 0x6FA8FF, 0xFF5A4E };
		}
		if (b.contains("badlands")) {
			return new int[] { 0xD9682B, 0xF08A3C, 0xB04A24, 0xE0A458, 0x8E3B22, 0xF2C27A };
		}
		if (b.contains("desert") || b.contains("beach") && !b.contains("snowy")) {
			return new int[] { 0xF0DC8C, 0xFFF0B8, 0xD9B95C, 0xB89438, 0xF5C76A };
		}
		if (b.contains("deep_dark")) {
			return new int[] { 0x1FA8B0, 0x0F6E7C, 0x4DE0E6, 0x174A62, 0x2A8F78 };
		}
		if (b.contains("lush")) {
			return new int[] { 0x7BD13C, 0xB4E85A, 0xF08CC8, 0xFFB638, 0x3E9E2E };
		}
		if (b.contains("dripstone")) {
			return new int[] { 0xA8795A, 0xC89C7A, 0x7C5640, 0xDEBB98 };
		}
		if (b.contains("sulfur")) {
			return new int[] { 0xE8E040, 0xFFF47A, 0xBDB020, 0xD0F050, 0x8F8718 };
		}
		if (b.contains("nether_wastes")) {
			return new int[] { 0xD83A30, 0xFF6A50, 0x9E241E, 0xFF9A3C, 0x6E1A18 };
		}
		if (b.contains("crimson")) {
			return new int[] { 0xC8143C, 0xF04060, 0x8C0C2C, 0xFF7088, 0x601028 };
		}
		if (b.contains("warped")) {
			return new int[] { 0x1FC4A8, 0x6CF0D6, 0x128A7C, 0x0C5C58, 0x38E0E0 };
		}
		if (b.contains("soul_sand")) {
			return new int[] { 0x5CD8E8, 0x9AF0F8, 0x8A6E5C, 0x3898B0, 0x5E4A3E };
		}
		if (b.contains("basalt")) {
			return new int[] { 0x6E6A74, 0x96929C, 0x48444E, 0xFF7A28, 0xBAB6C0 };
		}
		if (b.contains("end")) {
			return new int[] { 0xB678E8, 0xD8AEF8, 0x8240B8, 0xECEBA8, 0x5C2A88 };
		}
		if (b.contains("ocean")) {
			if (b.contains("frozen")) {
				return new int[] { 0x9CCBFF, 0xCDE6FF, 0x6A9AE0, 0x4870C0 };
			}
			if (b.contains("warm")) { // warm and lukewarm
				return new int[] { 0x28D8C8, 0x78F0E0, 0x18A8C8, 0xFF8878, 0x108C8C };
			}
			return new int[] { 0x2C6CE0, 0x5C9CFF, 0x1C48A8, 0x2AA6D8, 0x122E78, 0x8CBCFF };
		}
		if (b.contains("snow") || b.contains("frozen") || b.contains("ice") || b.equals("grove") || b.contains("jagged")) {
			return new int[] { 0xF4FBFF, 0xB8E4FF, 0x86C8F0, 0xD6D8FF, 0x5CA8D8, 0xA8F0F4 };
		}
		if (b.contains("river")) {
			return new int[] { 0x3C8CF0, 0x74B4FF, 0x2462C0, 0x48C8E8 };
		}
		if (b.contains("mangrove")) {
			return new int[] { 0x7C8C34, 0xA8402C, 0x9CB048, 0xD06048, 0x546020 };
		}
		if (b.contains("swamp")) {
			return new int[] { 0x6A7C38, 0x8CA04C, 0x4A5A28, 0x7A6840, 0xAEB870 };
		}
		if (b.contains("bamboo")) {
			return new int[] { 0xA8D820, 0xCCF050, 0x7CA810, 0xE0E878 };
		}
		if (b.contains("jungle")) {
			return new int[] { 0x28C428, 0x6CE84C, 0x148A20, 0xB8E818, 0x0C6018 };
		}
		if (b.contains("savanna")) {
			return new int[] { 0xC4B040, 0xE4D468, 0x9C8828, 0xE08434, 0xA8A050 };
		}
		if (b.contains("dark_forest")) {
			return new int[] { 0x2E7028, 0x4C9040, 0x184818, 0x7A5030, 0xB03830 };
		}
		if (b.contains("birch")) {
			return new int[] { 0xB8E070, 0xDCF4A0, 0x8CBC4C, 0xF0F0E0, 0xE0D860 };
		}
		if (b.contains("taiga")) {
			return new int[] { 0x3C9878, 0x64C0A0, 0x246850, 0x8CD4BC, 0x886038 };
		}
		if (b.contains("meadow")) {
			return new int[] { 0x74D868, 0xA4F094, 0x6C9CFF, 0xF8E868, 0x44A84C };
		}
		if (b.contains("plains")) {
			return new int[] { 0x84CC44, 0xACE870, 0x5CA028, 0xE8E054, 0x3C7C20 };
		}
		if (b.contains("forest")) {
			return new int[] { 0x44A838, 0x70D058, 0x2C7C28, 0x9CC850, 0x185C20 };
		}
		if (b.contains("peaks") || b.contains("stony") || b.contains("windswept") || b.contains("slopes")) {
			return new int[] { 0xA0A4AC, 0xCCD0D8, 0x70747C, 0x8898B8, 0xB0A090 };
		}
		return new int[0];
	}

	private static double closest(int rgb, Collection<Integer> used) {
		double best = Double.MAX_VALUE;
		for (int other : used) {
			best = Math.min(best, distance(rgb, other));
		}
		return best;
	}

	static double distance(int a, int b) {
		double[] x = oklab(a);
		double[] y = oklab(b);
		return Math.sqrt((x[0] - y[0]) * (x[0] - y[0]) + (x[1] - y[1]) * (x[1] - y[1]) + (x[2] - y[2]) * (x[2] - y[2]));
	}

	private static double[] oklab(int rgb) {
		double r = linear((rgb >> 16) & 0xFF);
		double g = linear((rgb >> 8) & 0xFF);
		double b = linear(rgb & 0xFF);
		double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
		double m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
		double s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
		return new double[] {
			0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
			1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
			0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s };
	}

	private static double linear(int channel) {
		double c = channel / 255.0;
		return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
	}
}
