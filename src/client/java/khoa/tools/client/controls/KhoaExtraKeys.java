package khoa.tools.client.controls;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;

/**
 * Glue between Minecraft's own Controls > Key Binds screen and {@link KhoaControls}: adds the "+" button to each row, the extra
 * binding rows, and captures the keys while an extra binding is being set (hold modifiers, press the last key, release to confirm).
 */
public final class KhoaExtraKeys {
	/** Extra width of the key list so the "+" button fits between the control name and the key button. */
	public static final int EXTRA_ROW_WIDTH = 26;

	private static KeyBindsList listenList;
	private static KeyMapping listenMapping;
	private static int listenIndex;
	private static final List<InputConstants.Key> LISTEN_KEYS = new ArrayList<>();

	private static int lastChangeX = -1;
	private static int lastResetX = -1;

	private KhoaExtraKeys() {
	}

	// ---- layout (positions copied from the vanilla row each frame) ---------------------------------------------------

	public static void rememberLayout(int changeX, int resetX) {
		lastChangeX = changeX;
		lastResetX = resetX;
	}

	public static int changeX(ExtraKeyEntry e) {
		return lastChangeX >= 0 ? lastChangeX : e.getContentRight() - 135;
	}

	public static int resetX(ExtraKeyEntry e) {
		return lastResetX >= 0 ? lastResetX : e.getContentRight() - 60;
	}

	// ---- list rebuild ------------------------------------------------------------------------------------------------

	/** Re-create the extra rows under every vanilla row. Safe to call any time. */
	public static void rebuild(KeyBindsList list) {
		List<KeyBindsList.Entry> out = new ArrayList<>();
		for (KeyBindsList.Entry e : list.children()) {
			if (e instanceof ExtraKeyEntry) {
				continue;
			}
			out.add(e);
			if (e instanceof KeyEntryAccess access) {
				KeyMapping m = access.khoa$mapping();
				int size = KhoaControls.bindings(m).size();
				for (int i = KhoaControls.extraStart(m); i < size; i++) {
					out.add(new ExtraKeyEntry(list, m, i));
				}
				if (listenMapping == m && listenList == list && listenIndex >= size) {
					out.add(new ExtraKeyEntry(list, m, listenIndex));
				}
			}
		}
		list.replaceEntries(out);
	}

	/** The "+" button: add a new binding to this control and start listening for its keys. */
	public static void beginNew(KeyBindsList list, KeyMapping mapping) {
		int size = KhoaControls.bindings(mapping).size();
		if (size >= 8) {
			return;
		}
		begin(list, mapping, size);
	}

	public static void begin(KeyBindsList list, KeyMapping mapping, int index) {
		if (Minecraft.getInstance().gui.screen() instanceof KeyBindsScreen screen) {
			screen.selectedKey = null;
		}
		listenList = list;
		listenMapping = mapping;
		listenIndex = index;
		LISTEN_KEYS.clear();
		rebuild(list);
	}

	// ---- listening ---------------------------------------------------------------------------------------------------

	public static boolean listening() {
		return listenMapping != null;
	}

	public static boolean isListening(KeyMapping m, int index) {
		return listenMapping == m && listenIndex == index;
	}

	public static List<InputConstants.Key> listenKeys() {
		return LISTEN_KEYS;
	}

	public static void cancelIfListening() {
		listenMapping = null;
		LISTEN_KEYS.clear();
	}

	public static void addKey(InputConstants.Key key) {
		if (!LISTEN_KEYS.contains(key) && LISTEN_KEYS.size() < KhoaControls.MAX_KEYS) {
			LISTEN_KEYS.add(key);
		}
	}

	/** Escape: with nothing pressed yet it clears the binding (or drops the new empty one). */
	public static void escape() {
		KeyBindsList list = listenList;
		KeyMapping m = listenMapping;
		int index = listenIndex;
		cancelIfListening();
		if (m != null && index < KhoaControls.bindings(m).size()) {
			KhoaControls.removeBinding(m, index);
		}
		if (list != null) {
			list.resetMappingAndUpdateButtons();
		}
	}

	/** Called every frame by the screen: confirm the binding once all captured keys are released. */
	public static void tick() {
		if (listenMapping == null || LISTEN_KEYS.isEmpty()) {
			return;
		}
		for (InputConstants.Key k : LISTEN_KEYS) {
			if (down(k)) {
				return;
			}
		}
		KeyBindsList list = listenList;
		KeyMapping m = listenMapping;
		int index = listenIndex;
		List<InputConstants.Key> keys = new ArrayList<>(LISTEN_KEYS);
		cancelIfListening();
		KhoaControls.setBinding(m, index, keys);
		if (list != null) {
			list.resetMappingAndUpdateButtons();
		}
	}

	private static boolean down(InputConstants.Key key) {
		if (key.getType() == InputConstants.Type.KEYBOARD) {
			return InputConstants.isKeyDown(key.getValue());
		}
		var mouse = Minecraft.getInstance().mouseHandler;
		return switch (key.getValue()) {
			case InputConstants.MOUSE_BUTTON_LEFT -> mouse.isLeftPressed();
			case InputConstants.MOUSE_BUTTON_MIDDLE -> mouse.isMiddlePressed();
			case InputConstants.MOUSE_BUTTON_RIGHT -> mouse.isRightPressed();
			default -> false; // other mouse buttons: confirm on the next frame
		};
	}
}
