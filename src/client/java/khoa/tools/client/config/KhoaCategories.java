package khoa.tools.client.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import khoa.tools.client.feature.KhoaFeature;
import khoa.tools.client.feature.KhoaFeatures;

/**
 * User categories for the feature list of the /khoatools GUI (config/khoatools.json -> gui.categories = { "Name": ["featureId", ...] }, in
 * creation order). A feature is in at most one category; features in none are listed under "Other". Managed with
 * /khoatoolsclient category create|add|remove|delete. Deleting asks for a typed "confirm" in chat, which is swallowed (never sent to the server).
 */
public final class KhoaCategories {
	private static final String SECTION = "gui";
	private static final String KEY = "categories";
	private static final String SEEDED = "categoriesSeeded2";
	private static final long CONFIRM_MS = 30_000;

	/** Waiting for "confirm" typed in chat. */
	private static String pendingDelete;
	private static long pendingUntil;

	private KhoaCategories() {
	}

	// ------------------------------------------------------------------ data

	/** Default grouping of every feature (first start). Cheat tools are in here too: they only show while the cheat switch is on. */
	private static final String[][] DEFAULTS = {
		{ "Locator Bar", "locatorcoord", "locatorfinder", "locatortrace", "playerindirection" },
		{ "Chat", "betterchat", "chathighlight", "chatsearch", "suggestionsearch" },
		{ "Waypoints & Measuring", "waypoints", "heightlaser", "ruler", "movementhud", "movementrecorder" },
		{ "Automation", "autoclicker", "autosprint", "autotool", "autorefill", "autoreplace", "smartmining", "autoeat", "autodrop", "autofish",
			"autoreconnect", "autorespawn", "afkmode", "afkalert", "sneak" },
		{ "Building", "blocktext", "drawshape", "drawshape2", "palette", "schematicguard", "airplace", "khoacopy", "bettertnt", "tnthitray" },
		{ "Inventory & Items", "inventorytweak", "invprofile", "itemcomponentreader", "itemcounter", "farmcounter", "customitemtab", "give", "ghostitem", "totemtweaks" },
		{ "Visuals & Performance", "fullbright", "worldchanger", "fog", "overlays", "portaldistance", "sky", "armormaterial", "handsize", "lightlevel", "visiblebarrier", "lazychunk", "logoutghost",
			"farlod", "optimizefps", "biggerhitbox", "soundvolume" },
		{ "Camera", "camlock", "freecam", "camera" },
		{ "World Finders", "blockfinder", "mobfinder", "spawnerfinder", "oregen", "seedcracker", "downloadchunk", "loaddownloadedchunk" },
		{ "Server & Utility", "blocklog", "getip", "playlist", "findleak", "pwscan", "pwnearest", "pwrecord", "remoteswitch", "kickmyself", "fakeplayer", "reloadconfig" }
	};

	/** First start (or only the old one-category default present): the default categories. Never recreated once the user changed them. */
	private static void seed() {
		if (KhoaConfig.getBool(SECTION, SEEDED, false)) {
			return;
		}
		KhoaConfig.put(SECTION, SEEDED, true);
		JsonObject all = KhoaConfig.getObject(SECTION, KEY);
		boolean onlyOld = all.size() == 1 && all.has("Locator Bar") && all.getAsJsonArray("Locator Bar").size() == 4;
		if (all.size() == 0 || onlyOld) {
			all = new JsonObject();
			for (String[] row : DEFAULTS) {
				JsonArray ids = new JsonArray();
				for (int i = 1; i < row.length; i++) {
					ids.add(row[i]);
				}
				all.add(row[0], ids);
			}
			KhoaConfig.putObject(SECTION, KEY, all);
		}
	}

	private static JsonObject load() {
		seed();
		return KhoaConfig.getObject(SECTION, KEY);
	}

	/** Category names in creation order. */
	public static List<String> names() {
		return new ArrayList<>(load().keySet());
	}

	/** Feature ids of one category (empty when it does not exist). */
	public static List<String> ids(String category) {
		List<String> out = new ArrayList<>();
		JsonElement e = load().get(category);
		if (e != null && e.isJsonArray()) {
			for (JsonElement x : e.getAsJsonArray()) {
				out.add(x.getAsString());
			}
		}
		return out;
	}

	/** The category that holds the feature, or null. */
	public static String categoryOf(String featureId) {
		JsonObject all = load();
		for (String name : all.keySet()) {
			if (ids(name).contains(featureId)) {
				return name;
			}
		}
		return null;
	}

	private static String find(String name) {
		for (String existing : names()) {
			if (existing.equalsIgnoreCase(name.trim())) {
				return existing;
			}
		}
		return null;
	}

	private static void store(String name, List<String> ids) {
		JsonObject all = load();
		JsonArray array = new JsonArray();
		ids.forEach(array::add);
		all.add(name, array);
		KhoaConfig.putObject(SECTION, KEY, all);
	}

	/** Accepts the feature id or its display name without spaces, any case. Null when no feature matches. */
	public static KhoaFeature feature(String text) {
		String q = text.trim().toLowerCase(Locale.ROOT).replace(" ", "");
		for (KhoaFeature f : KhoaFeatures.all()) {
			if (f.id().toLowerCase(Locale.ROOT).equals(q) || f.displayName().toLowerCase(Locale.ROOT).replace(" ", "").equals(q)) {
				return f;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ operations (return the chat message)

	public static String create(String rawName) {
		String name = rawName.trim();
		if (name.isEmpty()) {
			return "§cCategory: give it a name.";
		}
		if (find(name) != null) {
			return "§cCategory \"" + find(name) + "\" already exists.";
		}
		store(name, new ArrayList<>());
		return "Category \"" + name + "\" created. Add features: /khoatoolsclient category add <feature> " + name;
	}

	public static String add(String featureText, String categoryText) {
		KhoaFeature f = feature(featureText);
		if (f == null) {
			return "§cCategory: no feature called \"" + featureText + "\".";
		}
		String category = find(categoryText);
		if (category == null) {
			return "§cCategory: \"" + categoryText.trim() + "\" does not exist (create it first).";
		}
		String old = categoryOf(f.id());
		if (category.equals(old)) {
			return "§e" + f.displayName() + " is already in " + category + ".";
		}
		if (old != null) {
			List<String> oldIds = ids(old);
			oldIds.remove(f.id());
			store(old, oldIds);
		}
		List<String> list = ids(category);
		list.add(f.id());
		store(category, list);
		return f.displayName() + " is now in " + category + (old != null ? " (moved from " + old + ")." : ".");
	}

	public static String remove(String featureText, String categoryText) {
		KhoaFeature f = feature(featureText);
		if (f == null) {
			return "§cCategory: no feature called \"" + featureText + "\".";
		}
		String category = find(categoryText);
		if (category == null) {
			return "§cCategory: \"" + categoryText.trim() + "\" does not exist.";
		}
		List<String> list = ids(category);
		if (!list.remove(f.id())) {
			return "§e" + f.displayName() + " is not in " + category + ".";
		}
		store(category, list);
		return f.displayName() + " removed from " + category + ".";
	}

	private static String doDelete(String category) {
		JsonObject all = load();
		all.remove(category);
		KhoaConfig.putObject(SECTION, KEY, all);
		return "Category \"" + category + "\" deleted (its features are in Other again).";
	}

	// ------------------------------------------------------------------ chat confirmation

	/** Registers the chat interceptor. Call once on client start. */
	public static void init() {
		ClientSendMessageEvents.ALLOW_CHAT.register(KhoaCategories::allowChat);
	}

	/** False = the message is swallowed and never sent. */
	private static boolean allowChat(String message) {
		if (pendingDelete == null) {
			return true;
		}
		Minecraft mc = Minecraft.getInstance();
		String word = message.trim().toLowerCase(Locale.ROOT);
		String category = pendingDelete;
		boolean expired = System.currentTimeMillis() > pendingUntil;
		if (!expired && (word.equals("confirm") || word.equals("cancel"))) {
			pendingDelete = null;
			reply(mc, word.equals("confirm") ? doDelete(category) : "Delete cancelled.");
			return false;
		}
		pendingDelete = null; // any other message ends the question and is sent as usual
		if (!expired) {
			reply(mc, "Delete of category \"" + category + "\" cancelled.");
		}
		return true;
	}

	/** Starts the chat confirmation for deleting a category; false when it does not exist. */
	public static boolean requestDelete(String name) {
		String category = find(name);
		if (category == null) {
			return false;
		}
		pendingDelete = category;
		pendingUntil = System.currentTimeMillis() + CONFIRM_MS;
		return true;
	}

	private static int askDelete(FabricClientCommandSource source, String name) {
		if (!requestDelete(name)) {
			source.sendError(Component.literal("Category \"" + name.trim() + "\" does not exist."));
			return 0;
		}
		source.sendFeedback(Component.literal("§eDelete category \"" + pendingDelete + "\"? Type §aconfirm§e in chat (or §ccancel§e). It is not sent to the server. 30 s."));
		return 1;
	}

	private static void reply(Minecraft mc, String text) {
		if (mc.player != null) {
			mc.player.sendSystemMessage(Component.literal(text));
		}
	}

	// ------------------------------------------------------------------ /khoatoolsclient category ...

	public static LiteralArgumentBuilder<FabricClientCommandSource> command() {
		var feature = ClientCommands.argument("feature", StringArgumentType.word())
			.suggests((c, b) -> SharedSuggestionProvider.suggest(KhoaFeatures.all().stream().map(KhoaFeature::id).toList(), b));
		return ClientCommands.literal("category")
			.then(ClientCommands.literal("create")
				.then(ClientCommands.argument("name", StringArgumentType.greedyString()).executes(c -> say(c.getSource(), create(StringArgumentType.getString(c, "name"))))))
			.then(ClientCommands.literal("add")
				.then(feature.then(ClientCommands.argument("category", StringArgumentType.greedyString())
					.suggests((c, b) -> SharedSuggestionProvider.suggest(names(), b))
					.executes(c -> say(c.getSource(), add(StringArgumentType.getString(c, "feature"), StringArgumentType.getString(c, "category")))))))
			.then(ClientCommands.literal("remove")
				.then(ClientCommands.argument("feature", StringArgumentType.word())
					.suggests((c, b) -> SharedSuggestionProvider.suggest(KhoaFeatures.all().stream().map(KhoaFeature::id).toList(), b))
					.then(ClientCommands.argument("category", StringArgumentType.greedyString())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(names(), b))
						.executes(c -> say(c.getSource(), remove(StringArgumentType.getString(c, "feature"), StringArgumentType.getString(c, "category")))))))
			.then(ClientCommands.literal("delete")
				.then(ClientCommands.argument("category", StringArgumentType.greedyString())
					.suggests((c, b) -> SharedSuggestionProvider.suggest(names(), b))
					.executes(c -> askDelete(c.getSource(), StringArgumentType.getString(c, "category")))))
			.then(ClientCommands.literal("list").executes(c -> {
				for (String n : names()) {
					c.getSource().sendFeedback(Component.literal("§e" + n + "§r: " + String.join(", ", ids(n))));
				}
				return 1;
			}));
	}

	private static int say(FabricClientCommandSource source, String text) {
		source.sendFeedback(Component.literal(text));
		return text.startsWith("§c") ? 0 : 1;
	}
}
