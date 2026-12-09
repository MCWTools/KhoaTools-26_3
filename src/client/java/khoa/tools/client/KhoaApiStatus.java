package khoa.tools.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.Version;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import khoa.tools.KhoaTools;

/**
 * KhoaAPILibs (mod id {@code khoaapi}) is an OPTIONAL companion mod. This class looks at what is installed and decides what
 * KhoaTools may do with it. It must never touch a {@code khoa.api} class itself: it is loaded even when the API is missing.
 *
 * <ul>
 *   <li>{@link State#MISSING}: not installed. Features that need it are replaced by a stub that says "Install KhoaAPILibs to use this feature".</li>
 *   <li>{@link State#OUTDATED}: older than {@link #MIN_VERSION}, or a call into it failed (missing class or method). Same stubs, other text.</li>
 *   <li>{@link State#OK}: fine.</li>
 *   <li>{@link State#TOO_NEW}: far newer than the version KhoaTools was built against. Only a warning, the API is still used.</li>
 * </ul>
 */
public final class KhoaApiStatus {
	public static final String MOD_ID = "khoaapi";
	/** Oldest KhoaAPILibs the API features of this KhoaTools need (it is compiled against this exact version). */
	public static final String MIN_VERSION = "1.4.0";
	/** The version KhoaTools was compiled against. "Way too new" = a higher major, or this many minor versions ahead or more. */
	private static final int[] BUILT_AGAINST = {1, 4, 0};
	private static final int TOO_NEW_MINOR_GAP = 3;

	public enum State { MISSING, OUTDATED, OK, TOO_NEW }

	private static State state;
	private static String foundVersion = "";
	/** Set when a call into the API failed with a LinkageError (class or method not there). The API is not used any more after that. */
	private static volatile boolean broken;
	private static boolean warned;

	private KhoaApiStatus() {
	}

	public static synchronized State state() {
		if (state == null) {
			state = detect();
			if (state != State.OK) {
				KhoaTools.LOGGER.warn("KhoaAPILibs: {} ({})", state, joinMessage());
			}
		}
		return state;
	}

	/** True when the API may be used: installed, new enough, and no call into it has failed yet. */
	public static boolean usable() {
		State s = state();
		return !broken && (s == State.OK || s == State.TOO_NEW);
	}

	/** Remembers that the API could not be linked (usually: it is older than this KhoaTools expects) and stops using it. */
	public static void markBroken(Throwable cause) {
		if (!broken) {
			broken = true;
			KhoaTools.LOGGER.error("KhoaAPILibs {} does not match this KhoaTools, its features are turned off", foundVersion, cause);
		}
	}

	/** Chat / screen text for a feature that needs the API but cannot run. */
	public static String featureMessage() {
		State s = state();
		if (s == State.MISSING) {
			return "Install KhoaAPILibs to use this feature";
		}
		if (s == State.TOO_NEW) {
			return "KhoaAPILibs is way too new for this feature. Try downgrading it or update KhoaTools to latest version";
		}
		return "Missing feature, make sure KhoaAPILibs is updated";
	}

	/** One line for the warning shown when joining a world. Empty when everything is fine. */
	public static String joinMessage() {
		State s = state();
		if (broken && s != State.TOO_NEW) {
			s = State.OUTDATED;
		}
		return switch (s) {
			case MISSING -> "You have no KhoaAPILibs installed, some features may not work";
			case OUTDATED -> "KhoaAPILibs " + foundVersion + " is outdated (need " + MIN_VERSION + " or newer). Missing features, make sure KhoaAPILibs is updated";
			case TOO_NEW -> "KhoaAPILibs " + foundVersion + " is way too new. Try downgrading it or update KhoaTools to latest version";
			case OK -> "";
		};
	}

	/** Registers the one-time chat warning on the first world join. Call once from the client entrypoint. */
	public static void init() {
		state(); // detect now so the log line appears at startup
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> warnOnce(client)));
	}

	private static void warnOnce(Minecraft mc) {
		String text = joinMessage();
		if (warned || text.isEmpty() || mc.player == null) {
			return;
		}
		warned = true;
		mc.player.sendSystemMessage(Component.literal("[KhoaTools] " + text + ".").withStyle(ChatFormatting.YELLOW));
	}

	private static State detect() {
		if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) {
			return State.OK;
		}
		java.util.Optional<ModContainer> container = FabricLoader.getInstance().getModContainer(MOD_ID);
		if (container.isEmpty()) {
			return State.MISSING;
		}
		Version version = container.get().getMetadata().getVersion();
		foundVersion = version.getFriendlyString();
		if (!(version instanceof SemanticVersion semver)) {
			return State.OK; // can't compare a non semantic version: trust it
		}
		int major = component(semver, 0);
		int minor = component(semver, 1);
		int patch = component(semver, 2);
		int[] min = parse(MIN_VERSION);
		if (compare(new int[] {major, minor, patch}, min) < 0) {
			return State.OUTDATED;
		}
		if (major > BUILT_AGAINST[0] || (major == BUILT_AGAINST[0] && minor >= BUILT_AGAINST[1] + TOO_NEW_MINOR_GAP)) {
			return State.TOO_NEW;
		}
		return State.OK;
	}

	private static int component(SemanticVersion v, int index) {
		return index < v.getVersionComponentCount() ? v.getVersionComponent(index) : 0;
	}

	private static int[] parse(String version) {
		String[] parts = version.split("\\.");
		int[] out = new int[3];
		for (int i = 0; i < 3 && i < parts.length; i++) {
			out[i] = Integer.parseInt(parts[i]);
		}
		return out;
	}

	private static int compare(int[] a, int[] b) {
		for (int i = 0; i < 3; i++) {
			if (a[i] != b[i]) {
				return Integer.compare(a[i], b[i]);
			}
		}
		return 0;
	}
}
