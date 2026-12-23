package khoa.tools.client.feature.farmcounter;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.item.ItemStack;

/** One finished recording. */
public record FarmReport(int number, double seconds, List<Line> mobs, List<Line> items, long xp, long orbXp, int levels) {
	/** A mob or item: its name, the stack drawn as its icon and how many were counted. */
	public record Line(String name, ItemStack icon, long count) {
	}

	public long mobTotal() {
		return total(mobs);
	}

	public long itemTotal() {
		return total(items);
	}

	private static long total(List<Line> lines) {
		return lines.stream().mapToLong(Line::count).sum();
	}

	public static List<Line> sorted(java.util.Collection<Line> lines) {
		List<Line> out = new ArrayList<>(lines);
		out.sort((a, b) -> a.count() != b.count() ? Long.compare(b.count(), a.count()) : a.name().compareToIgnoreCase(b.name()));
		return out;
	}
}
