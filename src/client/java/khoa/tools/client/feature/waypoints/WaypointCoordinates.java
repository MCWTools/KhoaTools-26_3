package khoa.tools.client.feature.waypoints;

import net.minecraft.client.Minecraft;

/** Parses coordinate-only teleport commands using the player's current block position. */
final class WaypointCoordinates {
	private WaypointCoordinates() {}

	static int[] parse(String text, Minecraft mc) {
		if (text == null || mc.player == null) return null;
		String[] parts = text.trim().split("\\s+");
		if (parts.length < 3 || !(parts[0].equalsIgnoreCase("/tp") || parts[0].equalsIgnoreCase("/teleport"))) return null;
		if (parts.length != 3 && parts.length != 4) return null;
		int[] current = { mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ() };
		try {
			if (parts.length == 3) {
				return new int[] { coordinate(parts[1], current[0]), current[1], coordinate(parts[2], current[2]) };
			}
			return new int[] { coordinate(parts[1], current[0]), coordinate(parts[2], current[1]), coordinate(parts[3], current[2]) };
		} catch (NumberFormatException | ArithmeticException e) {
			return null;
		}
	}

	private static int coordinate(String token, int current) {
		if (token.equals("~")) return current;
		if (token.startsWith("~")) return Math.addExact(current, Integer.parseInt(token.substring(1)));
		return Integer.parseInt(token);
	}
}
