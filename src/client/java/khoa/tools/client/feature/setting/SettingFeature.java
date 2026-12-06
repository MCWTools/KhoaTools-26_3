package khoa.tools.client.feature.setting;

import java.util.List;

import net.minecraft.client.Minecraft;

import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.feature.KhoaFeature;
import khoa.tools.client.gui.GuiSort;
import khoa.tools.setting.Setting;

/** A card with no action of its own: its config screen holds the settings that apply to every KhoaTools feature. */
public final class SettingFeature implements KhoaFeature {
	private static final String ID = "setting";

	@Override
	public String id() {
		return ID;
	}

	@Override
	public String displayName() {
		return "Setting";
	}

	@Override
	public String description() {
		return "Global KhoaTools settings. This card does nothing by itself: open its Config.";
	}

	@Override
	public List<Setting> settings() {
		return List.of(
			Setting.bool("chatMessages", "Send chat message about feature",
				"On: features tell you in chat what they did (\"Sneak: on\", progress, results). Off: those messages are not sent.",
				SettingFeature::chatMessages, v -> KhoaConfig.put(ID, "chatMessages", v)),
			Setting.dropdown("sort", "Sort",
				"Order of the cards in the /khoatools list. Category (default): your categories (/khoatoolsclient category ...) then Other. Legit / Cheat: legit tools first (by category) and the cheat tools below in one \"Cheat\" group sorted by name, or the other way round. Pinned cards and the Gui / Setting cards ignore it.",
				GuiSort.OPTIONS, GuiSort::get, GuiSort::set),
			Setting.bool("keepChat", "Keep chat open when the server closes it",
				"Some servers send a \"close container\" packet when you are teleported or hit, which closes the chat while you type. On: the chat stays open and keeps your text (real containers still close).",
				SettingFeature::keepChat, v -> KhoaConfig.put(ID, "keepChat", v)));
	}

	/** Whether a server's "close container" packet leaves an open chat screen alone. Default on. */
	public static boolean keepChat() {
		return KhoaConfig.getBool(ID, "keepChat", true);
	}

	@Override
	public void activate(Minecraft mc) {
		// nothing to run: the card exists for its Config screen
	}

	/** Whether feature chat messages ({@link KhoaFeature#say}) are sent. Default on. */
	public static boolean chatMessages() {
		return KhoaConfig.getBool(ID, "chatMessages", true);
	}
}
