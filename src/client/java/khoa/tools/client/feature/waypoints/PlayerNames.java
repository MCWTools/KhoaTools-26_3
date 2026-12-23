package khoa.tools.client.feature.waypoints;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

import khoa.tools.KhoaTools;
import khoa.tools.client.config.KhoaConfig;

/**
 * Player names for the Tab completion of the waypoint name box. Names come from the online player list; with the "Use saved player name" setting
 * on, the list is also scanned every few seconds and every new name is kept in an all-time file per server:
 * {@code .minecraft/khoatools/playernames/<host>_<port>.json}.
 */
public final class PlayerNames {
	static final String SETTING = "saved_names";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	/** Real account names (a leading dot is a Bedrock player). Servers also put decorative fake entries in the tab list; those are skipped. */
	private static final Pattern NAME = Pattern.compile("\\.?[A-Za-z0-9_]{2,16}");
	private static final int SCAN_TICKS = 100;

	/** Loaded files; the map key is the lower case name, so a name is stored once whatever its case. */
	private static final Map<Path, Map<String, String>> LOADED = new LinkedHashMap<>();
	private static int timer;

	private PlayerNames() {
	}

	private static final class NameFile {
		int version = 1;
		String host;
		int port;
		List<String> players = new ArrayList<>();
	}

	static boolean useSaved() {
		return KhoaConfig.getBool(WaypointsFeature.ID, SETTING, false);
	}

	/** Called every client tick. */
	static void tick(Minecraft mc) {
		if (!useSaved() || mc.getConnection() == null) {
			timer = 0; // scan right away when switched on or after joining
			return;
		}
		if (timer-- > 0) {
			return;
		}
		timer = SCAN_TICKS;
		record(mc);
	}

	/** Adds the online names that are not in this server's file yet. */
	static void record(Minecraft mc) {
		ServerAddress address = address(mc);
		if (address != null) {
			record(file(address), address.getHost(), address.getPort(), online(mc));
		}
	}

	static void record(Path file, String host, int port, Collection<String> names) {
		Map<String, String> known = load(file);
		if (known == null) {
			return; // unreadable file: never overwrite the history with a shorter list
		}
		boolean added = false;
		for (String name : names) {
			added |= known.putIfAbsent(name.toLowerCase(Locale.ROOT), name) == null;
		}
		if (added) {
			write(file, host, port, known.values());
		}
	}

	/** Names that fit the typed text, best first: online players, plus the saved ones when the setting is on. */
	static List<String> complete(Minecraft mc, String typed) {
		List<String> online = mc.getConnection() == null ? List.of() : online(mc);
		List<String> saved = List.of();
		if (useSaved()) {
			record(mc);
			ServerAddress address = address(mc);
			Map<String, String> known = address == null ? null : load(file(address));
			if (known != null) {
				saved = new ArrayList<>(known.values());
			}
		}
		return match(typed, online, saved);
	}

	static List<String> match(String typed, Collection<String> online, Collection<String> saved) {
		String query = typed.trim().toLowerCase(Locale.ROOT);
		if (query.isEmpty()) {
			return List.of();
		}
		record Hit(String name, int score, boolean online) {
		}
		Map<String, Hit> hits = new LinkedHashMap<>();
		for (int pass = 0; pass < 2; pass++) {
			for (String name : pass == 0 ? online : saved) {
				String key = name.toLowerCase(Locale.ROOT);
				int score = score(query, key);
				if (score >= 0) {
					hits.putIfAbsent(key, new Hit(name, score, pass == 0));
				}
			}
		}
		return hits.values().stream()
			.sorted(Comparator.<Hit>comparingInt(Hit::score).thenComparing(h -> !h.online()).thenComparingInt(h -> h.name().length())
				.thenComparing(Hit::name, String.CASE_INSENSITIVE_ORDER))
			.map(Hit::name)
			.toList();
	}

	/**
	 * How far a name is from the typed text (lower is closer), -1 = not similar. Same name, then start of the name, then inside it, then a typo
	 * (one edit per 3 typed letters, compared with the whole name or its start), then the typed letters in order ("kcp" for "khoacodeplay").
	 */
	private static int score(String query, String name) {
		if (name.equals(query)) {
			return 0;
		}
		if (name.startsWith(query)) {
			return 100;
		}
		int at = name.indexOf(query);
		if (at >= 0) {
			return 200 + at;
		}
		if (query.length() >= 3) {
			int edits = Math.min(edits(query, name), edits(query, name.substring(0, Math.min(name.length(), query.length()))));
			if (edits <= query.length() / 3) {
				return 300 + edits;
			}
		}
		if (query.length() >= 2 && name.charAt(0) == query.charAt(0)) {
			int found = 0;
			for (int i = 0; i < name.length() && found < query.length(); i++) {
				if (name.charAt(i) == query.charAt(found)) {
					found++;
				}
			}
			if (found == query.length()) {
				return 400;
			}
		}
		return -1;
	}

	/** Edit distance where two swapped neighbouring letters count as one edit ("stvee" is close to "steve"). */
	private static int edits(String a, String b) {
		int[][] d = new int[a.length() + 1][b.length() + 1];
		for (int i = 0; i <= a.length(); i++) {
			d[i][0] = i;
		}
		for (int j = 0; j <= b.length(); j++) {
			d[0][j] = j;
		}
		for (int i = 1; i <= a.length(); i++) {
			for (int j = 1; j <= b.length(); j++) {
				d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
				if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
					d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
				}
			}
		}
		return d[a.length()][b.length()];
	}

	private static List<String> online(Minecraft mc) {
		List<String> names = new ArrayList<>();
		for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
			String name = info.getProfile().name();
			if (name != null && NAME.matcher(name).matches()) {
				names.add(name);
			}
		}
		return names;
	}

	/** Host and port of the multiplayer server, or null (singleplayer / unknown). */
	private static ServerAddress address(Minecraft mc) {
		ServerData server = mc.getCurrentServer();
		if (mc.hasSingleplayerServer() || server == null || server.ip == null || server.ip.isBlank()) {
			return null;
		}
		return ServerAddress.parseString(server.ip.trim().toLowerCase(Locale.ROOT));
	}

	/** Forgets the saved names in memory; the files are read again on next use. */
	public static void reload() {
		LOADED.clear();
	}

	private static Path file(ServerAddress address) {
		String name = (address.getHost() + "_" + address.getPort()).replaceAll("[\\\\/:*?\"<>|]", "_");
		return FabricLoader.getInstance().getGameDir().resolve("khoatools").resolve("playernames").resolve(name + ".json");
	}

	private static Map<String, String> load(Path file) {
		if (LOADED.containsKey(file)) {
			return LOADED.get(file); // null = unreadable (reported once)
		}
		Map<String, String> known = new LinkedHashMap<>();
		if (Files.exists(file)) {
			try {
				NameFile data = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), NameFile.class);
				if (data == null || data.players == null) {
					throw new IOException("no player list in the file");
				}
				for (String name : data.players) {
					if (name != null) {
						known.putIfAbsent(name.toLowerCase(Locale.ROOT), name);
					}
				}
			} catch (IOException | RuntimeException e) {
				KhoaTools.LOGGER.error("Could not read {}; it is left as it is and no names are added to it", file, e);
				LOADED.put(file, null);
				return null;
			}
		}
		LOADED.put(file, known);
		return known;
	}

	private static void write(Path file, String host, int port, Collection<String> names) {
		NameFile data = new NameFile();
		data.host = host;
		data.port = port;
		data.players = new ArrayList<>(names);
		try {
			Files.createDirectories(file.getParent());
			Path temp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(temp, GSON.toJson(data), StandardCharsets.UTF_8);
			Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			KhoaTools.LOGGER.error("Could not save the player names in {}", file, e);
		}
	}
}
