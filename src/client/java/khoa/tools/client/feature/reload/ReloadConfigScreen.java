package khoa.tools.client.feature.reload;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import khoa.tools.KhoaTools;
import khoa.tools.client.feature.KhoaFeature;

/** Nothing but reload buttons, in three columns: Minecraft, KhoaTools, other. */
public final class ReloadConfigScreen extends Screen {
	private static final int ROW_H = 21;
	private static final int TOP = 36;

	private final Screen parent;
	private Component status = Component.literal("Pick what to read from disk again.").withStyle(ChatFormatting.GRAY);
	private int columnWidth;
	private int left;

	public ReloadConfigScreen(Screen parent) {
		super(Component.literal("Reload Config"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		columnWidth = Math.min(150, (this.width - 24) / 3);
		left = (this.width - columnWidth * 3 - 8) / 2;
		boolean inWorld = this.minecraft.level != null;

		add(0, 0, "Options.txt", "Video, sound, controls, chat and language settings.", null, ReloadActions::options);
		add(0, 1, "Saved Hotbars", "hotbar.nbt: the creative saved hotbars.", null, ReloadActions::hotbars);
		add(0, 2, "Command History", "command_history.txt: the commands on the up arrow.", null, ReloadActions::commandHistory);
		add(0, 3, "F3 Screen", "debug-profile.json: which F3 lines are shown.", null, ReloadActions::debugScreen);
		add(0, 4, "Resource Packs", "Same as F3 + T.", null, ReloadActions::resourcePacks);
		add(0, 5, "Chunks", "Same as F3 + A.", inWorld ? null : "Join a world first.", ReloadActions::chunks);

		add(1, 0, "KhoaTools Config", "config/khoatools.json: feature settings, keybinds, command binds, categories.", null,
			ReloadActions::khoatools);
		add(1, 1, "Extra Key Binds", "config/khoatools-controls.json: Multikeybind.", null, ReloadActions::controls);
		add(1, 2, "Hidden Features", "config/khoatools-hidden.txt", null, ReloadActions::hidden);
		add(1, 3, "Waypoints", "Waypoints.json and Groups.json of this world.", null, ReloadActions::waypoints);
		add(1, 4, "Cameras", "config/khoatools-cameras.json", null, ReloadActions::cameras);
		add(1, 5, "Sky Changer", "config/skychanger.json and the images in the skyboxes folder.", null, ReloadActions::sky);
		add(1, 6, "Logout Ghost", "config/logout-ghost.json", null, ReloadActions::logoutGhost);
		add(1, 7, "Player Names", "Saved player names used by Tab completion.", null, ReloadActions::playerNames);

		add(2, 0, "Iris Shaders", "The shader pack and Iris settings.", ReloadActions.installed("iris") ? null : "Iris is not installed.",
			ReloadActions::irisShaders);
		add(2, 1, "Litematica Configs", "Config files of Litematica and the other MaLiLib mods.",
			ReloadActions.installed("malilib") ? null : "MaLiLib is not installed.", ReloadActions::malilib);
		add(2, 2, "Datapacks (/reload)", "Sends /reload to the server. Needs operator permission.", inWorld ? null : "Join a world first.",
			ReloadActions::datapacks);

		int y = Math.min(this.height - 24, TOP + ROW_H * 8 + 18);
		Button all = Button.builder(Component.literal("Reload All Configs"), b -> run(ReloadActions::all))
			.bounds(this.width / 2 - 154, y, 150, 20).build();
		all.setTooltip(Tooltip.create(Component.literal("Every config file above. Not resource packs, chunks, shaders or /reload.")));
		this.addRenderableWidget(all);
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(this.width / 2 + 4, y, 150, 20).build());
	}

	/** @param unavailable why the button cannot be used (greyed out), or null. */
	private void add(int column, int row, String label, String tooltip, String unavailable, ReloadActions.Action action) {
		Button button = Button.builder(Component.literal(label), b -> run(action))
			.bounds(left + column * (columnWidth + 4), TOP + row * ROW_H, columnWidth, 20).build();
		button.setTooltip(Tooltip.create(Component.literal(unavailable == null ? tooltip : unavailable)));
		button.active = unavailable == null;
		this.addRenderableWidget(button);
	}

	private void run(ReloadActions.Action action) {
		String message;
		ChatFormatting color = ChatFormatting.GREEN;
		try {
			message = action.run(this.minecraft);
		} catch (Exception | LinkageError e) {
			KhoaTools.LOGGER.error("Reload failed", e);
			message = "Failed: " + ReloadActions.message(e);
			color = ChatFormatting.RED;
		}
		status = Component.literal(message).withStyle(color);
		KhoaFeature.say(this.minecraft, "[Reload Config] " + message);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		g.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
		g.centeredText(this.font, status, this.width / 2, 21, 0xFFFFFFFF);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}
}
