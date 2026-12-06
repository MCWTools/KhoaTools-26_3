package khoa.tools.client.controls;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.network.chat.Component;

/**
 * One extra binding of a control, shown as its own row under the vanilla row of Controls > Key Binds
 * (the "+" button of the vanilla row adds one). Click the key to change it, "Remove" deletes it.
 */
public final class ExtraKeyEntry extends KeyBindsList.Entry {
	private final KeyBindsList list;
	private final KeyMapping mapping;
	/** Index in {@link KhoaControls#bindings}; equal to its size while the binding is still being created. */
	private final int index;
	private final Button chordButton;
	private final Button removeButton;

	public ExtraKeyEntry(KeyBindsList list, KeyMapping mapping, int index) {
		this.list = list;
		this.mapping = mapping;
		this.index = index;
		this.chordButton = Button.builder(Component.empty(), b -> KhoaExtraKeys.begin(list, mapping, index))
			.size(75, 20).build();
		this.removeButton = Button.builder(Component.literal("Remove").withStyle(ChatFormatting.RED), b -> {
			KhoaExtraKeys.cancelIfListening();
			if (index < KhoaControls.bindings(mapping).size()) {
				KhoaControls.removeBinding(mapping, index);
			}
			list.resetMappingAndUpdateButtons();
		}).size(50, 20).build();
		refreshEntry();
	}

	@Override
	public void refreshEntry() {
		boolean listening = KhoaExtraKeys.isListening(mapping, index);
		List<List<InputConstants.Key>> binds = KhoaControls.bindings(mapping);
		List<InputConstants.Key> chord = index < binds.size() ? binds.get(index) : List.of();
		if (listening) {
			List<InputConstants.Key> keys = KhoaExtraKeys.listenKeys();
			String text = keys.isEmpty() ? "> press <" : KhoaControls.chordText(keys);
			chordButton.setMessage(Component.literal("> " + text + " <").withStyle(ChatFormatting.YELLOW));
		} else {
			boolean shared = !chord.isEmpty() && KhoaControls.isShared(mapping, index, chord);
			Component label = Component.literal(chord.isEmpty() ? "None" : KhoaControls.chordText(chord));
			chordButton.setMessage(shared ? label.copy().withStyle(ChatFormatting.RED) : label);
		}
	}

	@Override
	public void extractContent(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float partialTick) {
		refreshEntry();
		int y = getContentY() - 2;
		int changeX = KhoaExtraKeys.changeX(this);
		int resetX = KhoaExtraKeys.resetX(this);
		Minecraft mc = Minecraft.getInstance();
		g.text(mc.font, Component.literal("+ extra key").withStyle(ChatFormatting.DARK_GRAY), getContentX() + 10,
			getContentYMiddle() - 4, -1);
		chordButton.setPosition(changeX, y);
		chordButton.setWidth(75);
		chordButton.extractRenderState(g, mouseX, mouseY, partialTick);
		removeButton.setPosition(resetX, y);
		removeButton.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	@Override
	public List<? extends GuiEventListener> children() {
		return List.of(chordButton, removeButton);
	}

	@Override
	public List<? extends NarratableEntry> narratables() {
		return List.of(chordButton, removeButton);
	}

	public KeyMapping mapping() {
		return mapping;
	}

	public int index() {
		return index;
	}

	public KeyBindsList list() {
		return list;
	}
}
