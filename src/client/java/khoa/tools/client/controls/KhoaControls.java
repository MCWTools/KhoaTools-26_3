package khoa.tools.client.controls;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ToggleKeyMapping;

import khoa.tools.KhoaTools;
import khoa.tools.client.mixin.KeyMappingAccessor;
import khoa.tools.client.mixin.KeyMappingKeyAccessor;

/**
 * Built-in controls upgrade (always on, no switch): every control can have several bindings and every binding can be a chord
 * (up to {@link #MAX_KEYS} keys, e.g. Ctrl + Shift + R or Shift + Left click). The first binding is Minecraft's own key (stored in
 * options.txt) plus optional modifiers stored here; further bindings are stored only here (config/khoatools-controls.json).
 * A chord is a list of keys; the LAST key is the trigger, the others must already be held when it is pressed.
 * Several controls on the same chord all run. If a more specific chord (same trigger, more modifiers) is satisfied, the less
 * specific ones on that trigger do not fire (Ctrl+R does not also fire plain R).
 * The dispatch replaces {@code KeyMapping.set/click/setAll/releaseAll} through {@code KeyMappingDispatchMixin}.
 */
public final class KhoaControls {
	public static final int MAX_KEYS = 3;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** Per control name: extra modifiers of the vanilla key, and the further bindings. */
	private static final class Entry {
		List<InputConstants.Key> primaryMods = new ArrayList<>();
		List<List<InputConstants.Key>> extras = new ArrayList<>();

		boolean isEmpty() {
			return primaryMods.isEmpty() && extras.isEmpty();
		}
	}

	private static final Map<String, Entry> DATA = new LinkedHashMap<>();
	private static boolean loaded;

	/** One thing that can press a control: the trigger key with the modifiers that must be held. */
	private record Source(KeyMapping mapping, int index, InputConstants.Key trigger, List<InputConstants.Key> mods) {
	}

	private static final Set<Source> ACTIVE = new HashSet<>();
	private static final Map<KeyMapping, Integer> ACTIVE_COUNT = new IdentityHashMap<>();
	/** Mouse buttons without a MouseHandler getter, tracked from events. */
	private static final Set<InputConstants.Key> HELD_MOUSE = new HashSet<>();

	private KhoaControls() {
	}

	// ---- persistence -------------------------------------------------------------------------------------------------

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("khoatools-controls.json");
	}

	private static synchronized void ensureLoaded() {
		if (loaded) {
			return;
		}
		loaded = true;
		Path path = file();
		if (!Files.exists(path)) {
			return;
		}
		try {
			JsonObject root = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
			for (Map.Entry<String, JsonElement> e : root.entrySet()) {
				JsonObject o = e.getValue().getAsJsonObject();
				Entry entry = new Entry();
				if (o.has("primaryMods")) {
					for (JsonElement k : o.getAsJsonArray("primaryMods")) {
						entry.primaryMods.add(InputConstants.getKey(k.getAsString()));
					}
				}
				if (o.has("extras")) {
					for (JsonElement chord : o.getAsJsonArray("extras")) {
						List<InputConstants.Key> keys = new ArrayList<>();
						for (JsonElement k : chord.getAsJsonArray()) {
							keys.add(InputConstants.getKey(k.getAsString()));
						}
						if (!keys.isEmpty() && keys.size() <= MAX_KEYS) {
							entry.extras.add(keys);
						}
					}
				}
				if (!entry.isEmpty()) {
					DATA.put(e.getKey(), entry);
				}
			}
		} catch (IOException | RuntimeException e) {
			KhoaTools.LOGGER.error("Could not read {}", path, e);
		}
	}

	/** Re-reads config/khoatools-controls.json; held keys are released first. */
	public static synchronized void reload() {
		ACTIVE.forEach(s -> s.mapping().setDown(false));
		ACTIVE.clear();
		ACTIVE_COUNT.clear();
		DATA.clear();
		loaded = false;
		ensureLoaded();
	}

	private static synchronized void save() {
		JsonObject root = new JsonObject();
		for (Map.Entry<String, Entry> e : DATA.entrySet()) {
			if (e.getValue().isEmpty()) {
				continue;
			}
			JsonObject o = new JsonObject();
			JsonArray mods = new JsonArray();
			e.getValue().primaryMods.forEach(k -> mods.add(k.getName()));
			o.add("primaryMods", mods);
			JsonArray extras = new JsonArray();
			for (List<InputConstants.Key> chord : e.getValue().extras) {
				JsonArray a = new JsonArray();
				chord.forEach(k -> a.add(k.getName()));
				extras.add(a);
			}
			o.add("extras", extras);
			root.add(e.getKey(), o);
		}
		try {
			Files.writeString(file(), GSON.toJson(root), StandardCharsets.UTF_8);
		} catch (IOException e) {
			KhoaTools.LOGGER.error("Could not write {}", file(), e);
		}
	}

	private static Entry entry(KeyMapping m, boolean create) {
		ensureLoaded();
		Entry e = DATA.get(m.getName());
		if (e == null && create) {
			e = new Entry();
			DATA.put(m.getName(), e);
		}
		return e;
	}

	// ---- model used by the screen -----------------------------------------------------------------------------------

	public static InputConstants.Key vanillaKey(KeyMapping m) {
		return ((KeyMappingKeyAccessor) m).khoa$getKey();
	}

	/** All bindings of a control as chords (last key = trigger). Index 0 is the vanilla key, it may be missing when unbound. */
	public static List<List<InputConstants.Key>> bindings(KeyMapping m) {
		List<List<InputConstants.Key>> out = new ArrayList<>();
		InputConstants.Key key = vanillaKey(m);
		Entry e = entry(m, false);
		if (!key.equals(InputConstants.UNKNOWN)) {
			List<InputConstants.Key> chord = new ArrayList<>();
			if (e != null) {
				chord.addAll(e.primaryMods);
			}
			chord.add(key);
			out.add(chord);
		}
		if (e != null) {
			for (List<InputConstants.Key> x : e.extras) {
				out.add(List.copyOf(x));
			}
		}
		return out;
	}

	/** Index in {@link #bindings} where the extra (non-vanilla) bindings start. */
	public static int extraStart(KeyMapping m) {
		return hasVanillaBinding(m) ? 1 : 0;
	}

	/** Remove every extra binding of a control and the modifiers of its vanilla key; the vanilla key itself is untouched. */
	public static void clearExtras(KeyMapping m) {
		Entry e = entry(m, false);
		if (e == null) {
			return;
		}
		e.extras.clear();
		e.primaryMods.clear();
		cleanup(m);
		changed();
	}

	public static void clearAllExtras() {
		DATA.clear();
		changed();
	}

	public static boolean hasVanillaBinding(KeyMapping m) {
		return !vanillaKey(m).equals(InputConstants.UNKNOWN);
	}

	/** Replace binding {@code index} of {@link #bindings}; index == size adds a new one. */
	public static void setBinding(KeyMapping m, int index, List<InputConstants.Key> chord) {
		chord = List.copyOf(chord.subList(0, Math.min(chord.size(), MAX_KEYS)));
		Entry e = entry(m, true);
		boolean hasPrimary = hasVanillaBinding(m);
		int size = bindings(m).size();
		if (index >= size) {
			if (!hasPrimary) {
				setPrimary(m, e, chord);
			} else {
				e.extras.add(chord);
			}
		} else if (hasPrimary && index == 0) {
			setPrimary(m, e, chord);
		} else {
			e.extras.set(hasPrimary ? index - 1 : index, chord);
		}
		cleanup(m);
		changed();
	}

	public static void removeBinding(KeyMapping m, int index) {
		Entry e = entry(m, true);
		boolean hasPrimary = hasVanillaBinding(m);
		if (hasPrimary && index == 0) {
			e.primaryMods.clear();
			vanillaSet(m, InputConstants.UNKNOWN);
		} else {
			int i = hasPrimary ? index - 1 : index;
			if (i >= 0 && i < e.extras.size()) {
				e.extras.remove(i);
			}
		}
		cleanup(m);
		changed();
	}

	public static void reset(KeyMapping m) {
		DATA.remove(m.getName());
		vanillaSet(m, m.getDefaultKey());
		changed();
	}

	public static boolean isDefault(KeyMapping m) {
		Entry e = entry(m, false);
		return m.isDefault() && (e == null || e.isEmpty());
	}

	private static void setPrimary(KeyMapping m, Entry e, List<InputConstants.Key> chord) {
		e.primaryMods = new ArrayList<>(chord.subList(0, chord.size() - 1));
		vanillaSet(m, chord.get(chord.size() - 1));
	}

	private static void vanillaSet(KeyMapping m, InputConstants.Key key) {
		m.setKey(key);
		KeyMapping.resetMapping();
	}

	private static void cleanup(KeyMapping m) {
		Entry e = entry(m, false);
		if (e != null && e.isEmpty()) {
			DATA.remove(m.getName());
		}
	}

	private static void changed() {
		ACTIVE.clear();
		ACTIVE_COUNT.clear();
		save();
		Minecraft.getInstance().options.save();
	}

	public static String chordText(List<InputConstants.Key> chord) {
		StringBuilder sb = new StringBuilder();
		for (InputConstants.Key k : chord) {
			if (!sb.isEmpty()) {
				sb.append(" + ");
			}
			sb.append(k.getDisplayName().getString());
		}
		return sb.toString();
	}

	/** True when another control (or another binding) has exactly this chord. For the "shared" colour only: both still run. */
	public static boolean isShared(KeyMapping self, int index, List<InputConstants.Key> chord) {
		return !conflicts(self, index, chord).isEmpty();
	}

	/** The other controls that have exactly this chord (each listed once). */
	public static List<KeyMapping> conflicts(KeyMapping self, int index, List<InputConstants.Key> chord) {
		List<KeyMapping> out = new ArrayList<>();
		for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
			List<List<InputConstants.Key>> binds = bindings(other);
			for (int i = 0; i < binds.size(); i++) {
				if ((other != self || i != index) && sameChord(binds.get(i), chord)) {
					if (other != self && !out.contains(other)) {
						out.add(other);
					}
					break;
				}
			}
		}
		return out;
	}

	private static boolean sameChord(List<InputConstants.Key> a, List<InputConstants.Key> b) {
		return a.get(a.size() - 1).equals(b.get(b.size() - 1)) && new HashSet<>(a).equals(new HashSet<>(b));
	}

	// ---- dispatch (called from KeyMappingDispatchMixin) --------------------------------------------------------------

	private static boolean held(InputConstants.Key key) {
		if (key.getType() == InputConstants.Type.KEYBOARD) {
			return InputConstants.isKeyDown(key.getValue());
		}
		var mouse = Minecraft.getInstance().mouseHandler;
		int b = key.getValue();
		if (b == InputConstants.MOUSE_BUTTON_LEFT) {
			return mouse.isLeftPressed();
		}
		if (b == InputConstants.MOUSE_BUTTON_MIDDLE) {
			return mouse.isMiddlePressed();
		}
		if (b == InputConstants.MOUSE_BUTTON_RIGHT) {
			return mouse.isRightPressed();
		}
		return HELD_MOUSE.contains(key);
	}

	/** Sources whose trigger is {@code key}. */
	private static List<Source> sourcesFor(InputConstants.Key key) {
		ensureLoaded();
		List<Source> out = new ArrayList<>();
		for (KeyMapping m : Minecraft.getInstance().options.keyMappings) {
			Entry e = DATA.get(m.getName());
			if (vanillaKey(m).equals(key)) {
				out.add(new Source(m, -1, key, e == null ? List.of() : List.copyOf(e.primaryMods)));
			}
			if (e != null) {
				for (int i = 0; i < e.extras.size(); i++) {
					List<InputConstants.Key> chord = e.extras.get(i);
					if (chord.get(chord.size() - 1).equals(key)) {
						out.add(new Source(m, i, key, List.copyOf(chord.subList(0, chord.size() - 1))));
					}
				}
			}
		}
		return out;
	}

	/** Sources that should fire when {@code key} goes down now: modifiers held, no more specific one satisfied. */
	private static List<Source> firing(InputConstants.Key key) {
		List<Source> satisfied = new ArrayList<>();
		for (Source s : sourcesFor(key)) {
			boolean ok = true;
			for (InputConstants.Key mod : s.mods()) {
				if (!held(mod)) {
					ok = false;
					break;
				}
			}
			if (ok) {
				satisfied.add(s);
			}
		}
		List<Source> out = new ArrayList<>();
		for (Source s : satisfied) {
			boolean beaten = false;
			for (Source t : satisfied) {
				if (t.mods().size() > s.mods().size() && t.mods().containsAll(s.mods())) {
					beaten = true;
					break;
				}
			}
			if (!beaten) {
				out.add(s);
			}
		}
		return out;
	}

	private static void activate(Source s) {
		if (ACTIVE.add(s)) {
			int n = ACTIVE_COUNT.merge(s.mapping(), 1, Integer::sum);
			if (n == 1) {
				s.mapping().setDown(true);
			}
		}
	}

	private static void deactivate(Source s) {
		if (ACTIVE.remove(s)) {
			int n = ACTIVE_COUNT.merge(s.mapping(), -1, Integer::sum);
			if (n <= 0) {
				ACTIVE_COUNT.remove(s.mapping());
				s.mapping().setDown(false);
			}
		}
	}

	/** Replacement of {@code KeyMapping.set(key, pressed)}. */
	public static void onSet(InputConstants.Key key, boolean pressed) {
		if (key.equals(InputConstants.UNKNOWN)) {
			return;
		}
		if (key.getType() == InputConstants.Type.MOUSE) {
			if (pressed) {
				HELD_MOUSE.add(key);
			} else {
				HELD_MOUSE.remove(key);
			}
		}
		if (pressed) {
			for (Source s : firing(key)) {
				activate(s);
			}
		} else {
			for (Source s : new ArrayList<>(ACTIVE)) {
				if (s.trigger().equals(key)) {
					deactivate(s);
				}
			}
		}
	}

	/** Replacement of {@code KeyMapping.click(key)}. */
	public static void onClick(InputConstants.Key key) {
		if (key.equals(InputConstants.UNKNOWN)) {
			return;
		}
		for (Source s : firing(key)) {
			KeyMappingAccessor acc = (KeyMappingAccessor) s.mapping();
			acc.khoa$setClickCount(acc.khoa$getClickCount() + 1);
		}
	}

	/** After {@code KeyMapping.releaseAll()} or when a screen opens: nothing is pressed any more. */
	public static void clearActive() {
		ACTIVE.clear();
		ACTIVE_COUNT.clear();
		HELD_MOUSE.clear();
	}

	/** After {@code KeyMapping.setAll()} (screen closed / mouse grabbed): redo the state of every control from what is held now. */
	public static void resync() {
		ACTIVE.clear();
		ACTIVE_COUNT.clear();
		ensureLoaded();
		Set<InputConstants.Key> triggers = new HashSet<>();
		for (KeyMapping m : Minecraft.getInstance().options.keyMappings) {
			triggers.add(vanillaKey(m));
			Entry e = DATA.get(m.getName());
			if (e != null) {
				for (List<InputConstants.Key> chord : e.extras) {
					triggers.add(chord.get(chord.size() - 1));
				}
			}
		}
		for (InputConstants.Key t : triggers) {
			if (t.equals(InputConstants.UNKNOWN) || !held(t)) {
				continue;
			}
			for (Source s : firing(t)) {
				if (ACTIVE.add(s)) {
					ACTIVE_COUNT.merge(s.mapping(), 1, Integer::sum);
				}
			}
		}
		for (KeyMapping m : Minecraft.getInstance().options.keyMappings) {
			if (m instanceof ToggleKeyMapping) {
				continue; // vanilla restores toggle states itself
			}
			boolean has = ACTIVE_COUNT.containsKey(m);
			if (m.isDown() != has && hasAnySource(m)) {
				m.setDown(has);
			}
		}
	}

	private static boolean hasAnySource(KeyMapping m) {
		Entry e = DATA.get(m.getName());
		return hasVanillaBinding(m) || (e != null && !e.extras.isEmpty());
	}
}
