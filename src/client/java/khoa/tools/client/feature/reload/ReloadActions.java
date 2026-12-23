package khoa.tools.client.feature.reload;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.NbtIo;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ArrayListDeque;

import khoa.logoutghost.client.ghost.GhostConfig;
import khoa.sky.client.SkyConfig;
import khoa.sky.client.SkyManager;
import khoa.tools.KhoaTools;
import khoa.tools.client.config.KhoaCheat;
import khoa.tools.client.config.KhoaCommandBinds;
import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.config.KhoaKeybinds;
import khoa.tools.client.controls.KhoaControls;
import khoa.tools.client.feature.KhoaFeature;
import khoa.tools.client.feature.KhoaFeatures;
import khoa.tools.client.feature.camera.CameraStore;
import khoa.tools.client.feature.waypoints.PlayerNames;
import khoa.tools.client.feature.waypoints.WaypointStore;
import khoa.tools.client.mixin.ChatComponentHistoryAccessor;
import khoa.tools.client.mixin.CommandHistoryAccessor;
import khoa.tools.client.mixin.HotbarManagerAccessor;

/** The work behind each button of {@link ReloadConfigScreen}. Every method runs on the client thread and returns the message to show. */
final class ReloadActions {
	private ReloadActions() {
	}

	@FunctionalInterface
	interface Action {
		String run(Minecraft mc) throws Exception;
	}

	// ---- Minecraft ---------------------------------------------------------------------------------------------------

	static String options(Minecraft mc) {
		String language = mc.options.languageCode;
		List<String> packs = List.copyOf(mc.getResourcePackRepository().getSelectedIds());
		mc.options.load();
		for (SoundSource source : SoundSource.values()) {
			mc.getSoundManager().refreshCategoryVolume(source);
		}
		mc.options.loadSelectedResourcePacks(mc.getResourcePackRepository());
		boolean languageChanged = !language.equals(mc.options.languageCode);
		if (languageChanged) {
			mc.getLanguageManager().setSelected(mc.options.languageCode);
		}
		mc.resizeGui();
		if (languageChanged || !packs.equals(List.copyOf(mc.getResourcePackRepository().getSelectedIds()))) {
			mc.reloadResourcePacks();
		}
		return "options.txt reloaded";
	}

	static String hotbars(Minecraft mc) throws IOException {
		Path file = mc.gameDirectory.toPath().resolve("hotbar.nbt");
		if (!Files.exists(file)) {
			throw new IOException("hotbar.nbt does not exist");
		}
		NbtIo.read(file); // fails here, with a message, when the file is broken
		((HotbarManagerAccessor) mc.getHotbarManager()).khoatools$setLoaded(false);
		mc.getHotbarManager().get(0);
		return "Saved hotbars reloaded";
	}

	static String commandHistory(Minecraft mc) {
		var chat = mc.gui.hud.getChat();
		ArrayListDeque<String> commands = ((CommandHistoryAccessor) ((ChatComponentHistoryAccessor) chat).khoatools$getCommandHistory())
			.khoatools$getLastCommands();
		List<String> fromDisk = List.copyOf(new net.minecraft.client.CommandHistory(mc.gameDirectory.toPath()).history());
		commands.clear();
		commands.addAll(fromDisk);
		// the up arrow of the chat box has its own list: swap its commands, keep the plain messages
		chat.getRecentChat().removeIf(line -> line.startsWith("/"));
		fromDisk.forEach(chat::addRecentChat);
		return "Command history reloaded (" + fromDisk.size() + ")";
	}

	static String debugScreen(Minecraft mc) {
		mc.debugEntries.load();
		return "F3 screen entries reloaded";
	}

	static String resourcePacks(Minecraft mc) {
		mc.reloadResourcePacks();
		return "Reloading resource packs";
	}

	static String chunks(Minecraft mc) {
		mc.levelRenderer.invalidateCompiledGeometry(mc.level, mc.options, mc.gameRenderer.mainCamera(), mc.getBlockColors());
		return "Chunks reloaded";
	}

	// ---- KhoaTools ---------------------------------------------------------------------------------------------------

	/** Reads a JSON file only to check it: a broken file must not replace good data in memory (and be overwritten later). */
	private static void check(Path file, boolean required) throws IOException {
		if (!Files.exists(file)) {
			if (required) {
				throw new IOException(file.getFileName() + " does not exist");
			}
			return;
		}
		try {
			JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (RuntimeException e) {
			throw new IOException(file.getFileName() + " is not valid JSON, nothing was reloaded");
		}
	}

	private static Path config(String name) {
		return FabricLoader.getInstance().getConfigDir().resolve(name);
	}

	static String khoatools(Minecraft mc) throws IOException {
		check(config("khoatools.json"), true);
		KhoaConfig.load();
		KhoaKeybinds.reload();
		KhoaCheat.reloadSwitch();
		int failed = 0;
		for (KhoaFeature feature : KhoaFeatures.all()) {
			try {
				feature.onConfigReload();
				restoreState(mc, feature);
			} catch (RuntimeException e) {
				failed++;
				KhoaTools.LOGGER.error("Feature {} failed to reload its config", feature.id(), e);
			}
		}
		KhoaCommandBinds.reload();
		return failed == 0 ? "khoatools.json reloaded" : "khoatools.json reloaded, " + failed + " feature(s) failed (see log)";
	}

	/** Toggles that save their on/off state follow what the file says now. */
	private static void restoreState(Minecraft mc, KhoaFeature feature) {
		if (!feature.persistEnabled() || KhoaCheat.isHidden(feature)) {
			return;
		}
		JsonObject section = KhoaConfig.section(feature.id());
		if (section.has("enabled") && KhoaConfig.getBool(feature.id(), "enabled", false) != feature.isActive()) {
			feature.activate(mc);
		}
	}

	static String controls(Minecraft mc) throws IOException {
		check(config("khoatools-controls.json"), false);
		KhoaControls.reload();
		return "Extra key binds reloaded";
	}

	static String hidden(Minecraft mc) {
		KhoaCheat.reload();
		return "Hidden feature list reloaded";
	}

	static String waypoints(Minecraft mc) throws IOException {
		int count = WaypointStore.reload(mc);
		return count < 0 ? "Waypoints will be read again" : "Waypoints reloaded (" + count + ")";
	}

	static String cameras(Minecraft mc) throws IOException {
		check(config("khoatools-cameras.json"), false);
		CameraStore.reload();
		return "Cameras reloaded";
	}

	static String sky(Minecraft mc) throws IOException {
		check(config("skychanger.json"), false);
		SkyConfig.load();
		SkyManager.reloadAll();
		return "Sky Changer and its images reloaded";
	}

	static String logoutGhost(Minecraft mc) throws IOException {
		check(config("logout-ghost.json"), false);
		GhostConfig.load();
		return "Logout Ghost config reloaded";
	}

	static String playerNames(Minecraft mc) {
		PlayerNames.reload();
		return "Saved player names will be read again";
	}

	/** Everything that only reads config files (no resource packs, chunks, shaders or server commands). */
	static String all(Minecraft mc) {
		List<Action> actions = new ArrayList<>(List.of(ReloadActions::options, ReloadActions::commandHistory, ReloadActions::debugScreen,
			ReloadActions::controls, ReloadActions::hidden, ReloadActions::waypoints, ReloadActions::cameras, ReloadActions::sky,
			ReloadActions::logoutGhost, ReloadActions::playerNames));
		if (Files.exists(mc.gameDirectory.toPath().resolve("hotbar.nbt"))) {
			actions.add(ReloadActions::hotbars);
		}
		if (Files.exists(config("khoatools.json"))) {
			actions.add(ReloadActions::khoatools);
		}
		if (installed("malilib")) {
			actions.add(ReloadActions::malilib);
		}
		List<String> problems = new ArrayList<>();
		for (Action action : actions) {
			try {
				action.run(mc);
			} catch (Exception | LinkageError e) {
				KhoaTools.LOGGER.error("Reload failed", e);
				problems.add(message(e));
			}
		}
		return problems.isEmpty() ? "All config files reloaded" : "Reloaded, except: " + String.join("; ", problems);
	}

	// ---- other mods (optional, called by reflection) -----------------------------------------------------------------

	static boolean installed(String modId) {
		return FabricLoader.getInstance().isModLoaded(modId);
	}

	static String irisShaders(Minecraft mc) throws ReflectiveOperationException {
		Class.forName("net.irisshaders.iris.Iris").getMethod("reload").invoke(null);
		return "Iris shaders reloaded";
	}

	static String malilib(Minecraft mc) throws ReflectiveOperationException {
		Object manager = Class.forName("fi.dy.masa.malilib.config.ConfigManager").getMethod("getInstance").invoke(null);
		manager.getClass().getMethod("loadAllConfigs").invoke(manager);
		return "Litematica / MaLiLib configs reloaded";
	}

	// ---- server ------------------------------------------------------------------------------------------------------

	static String datapacks(Minecraft mc) {
		mc.getConnection().sendCommand("reload");
		return "Sent /reload (needs operator permission)";
	}

	static String message(Throwable e) {
		Throwable cause = e instanceof java.lang.reflect.InvocationTargetException && e.getCause() != null ? e.getCause() : e;
		return cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
	}
}
