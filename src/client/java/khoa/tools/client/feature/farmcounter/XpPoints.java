package khoa.tools.client.feature.farmcounter;

/** Experience in points: the bar fills slower at higher levels, so levels have to be converted with the game's own curve. */
final class XpPoints {
	private XpPoints() {
	}

	/** Points needed to go from {@code level} to the next one (same as Player.getXpNeededForNextLevel). */
	static int needed(int level) {
		return level >= 30 ? 112 + (level - 30) * 9 : level >= 15 ? 37 + (level - 15) * 5 : 7 + level * 2;
	}

	/** All points held at a level with the bar {@code progress} full (0..1). */
	static long total(int level, float progress) {
		long l = level;
		long base = l <= 16 ? l * l + 6 * l : l <= 31 ? (5 * l * l - 81 * l + 720) / 2 : (9 * l * l - 325 * l + 4440) / 2;
		return base + Math.round(progress * needed(level));
	}
}
