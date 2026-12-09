package khoa.tools.client.controls;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The "Multikeybind" screen: looks like Minecraft's Controls > Key Binds screen (same layout, buttons, conflict colours) but is a
 * separate screen with its own list, so other mods that replace or change the vanilla Controls screen cannot remove its "+" button.
 * Every change is applied at once through {@link KhoaControls} (vanilla key + options.txt save, extra bindings in KhoaTools config).
 */
public final class MultiKeybindScreen extends Screen {
	private static final int MAX_BINDINGS = 8;

	private final Screen parent;
	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
	private KeyList list;
	private Button resetAllButton;

	private KeyMapping listenMapping;
	/** Index in {@link KhoaControls#bindings}; equal to its size while a new binding is being created. */
	private int listenIndex;
	private final List<InputConstants.Key> listenKeys = new ArrayList<>();

	public MultiKeybindScreen(Screen parent) {
		super(Component.translatable("controls.keybinds.title"));
		this.parent = parent;
	}

	// ---- layout ------------------------------------------------------------------------------------------------------

	@Override
	protected void init() {
		this.layout.addTitleHeader(this.title, this.font);
		this.list = this.layout.addToContents(new KeyList());
		this.resetAllButton = Button.builder(Component.translatable("controls.resetAll"), b -> {
			stopListening();
			for (KeyMapping m : this.minecraft.options.keyMappings) {
				KhoaControls.reset(m);
			}
			this.list.rebuild();
		}).build();
		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		footer.addChild(this.resetAllButton);
		footer.addChild(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).build());
		this.layout.visitWidgets(this::addRenderableWidget);
		repositionElements();
	}

	@Override
	protected void repositionElements() {
		this.layout.arrangeElements();
		this.list.updateSize(this.width, this.layout);
	}

	@Override
	public void onClose() {
		stopListening();
		this.minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		stopListening();
		this.minecraft.options.save();
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return listenMapping == null;
	}

	// ---- listening (hold modifiers, press the last key, release to confirm) --------------------------------------------

	private boolean listening() {
		return listenMapping != null;
	}

	private boolean isListening(KeyMapping m, int index) {
		return listenMapping == m && listenIndex == index;
	}

	private void beginListening(KeyMapping m, int index) {
		listenMapping = m;
		listenIndex = index;
		listenKeys.clear();
		this.list.rebuild();
	}

	private void stopListening() {
		listenMapping = null;
		listenKeys.clear();
	}

	private void addListenKey(InputConstants.Key key) {
		if (!listenKeys.contains(key) && listenKeys.size() < KhoaControls.MAX_KEYS) {
			listenKeys.add(key);
		}
	}

	private void finishListening() {
		KeyMapping m = listenMapping;
		int index = listenIndex;
		List<InputConstants.Key> keys = new ArrayList<>(listenKeys);
		stopListening();
		if (m != null && !keys.isEmpty()) {
			KhoaControls.setBinding(m, index, keys);
		}
		this.list.rebuild();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (listening()) {
			addListenKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (listening()) {
			if (event.isEscape() && listenKeys.isEmpty()) {
				KeyMapping m = listenMapping;
				int index = listenIndex;
				stopListening();
				if (index < KhoaControls.bindings(m).size()) {
					KhoaControls.removeBinding(m, index);
				}
				this.list.rebuild();
			} else {
				addListenKey(InputConstants.getKey(event));
			}
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		if (listening() && !listenKeys.isEmpty()) {
			boolean anyDown = false;
			for (InputConstants.Key k : listenKeys) {
				anyDown |= KhoaExtraKeys.down(k);
			}
			if (!anyDown) {
				finishListening();
			}
		}
		boolean allDefault = true;
		for (KeyMapping m : this.minecraft.options.keyMappings) {
			allDefault &= KhoaControls.isDefault(m);
		}
		this.resetAllButton.active = !allDefault;
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	// ---- list ----------------------------------------------------------------------------------------------------------

	private final class KeyList extends ContainerObjectSelectionList<KeyList.Row> {
		KeyList() {
			super(MultiKeybindScreen.this.minecraft, MultiKeybindScreen.this.width, MultiKeybindScreen.this.layout.getContentHeight(),
				MultiKeybindScreen.this.layout.getHeaderHeight(), 20);
			rebuild();
		}

		@Override
		public int getRowWidth() {
			return 340;
		}

		void rebuild() {
			double keep = this.scrollAmount();
			KeyMapping[] all = this.minecraft.options.keyMappings.clone();
			Arrays.sort(all);
			List<Row> rows = new ArrayList<>();
			KeyMapping.Category last = null;
			for (KeyMapping m : all) {
				if (!m.getCategory().equals(last)) {
					last = m.getCategory();
					rows.add(new CategoryRow(last.label()));
				}
				List<List<InputConstants.Key>> binds = KhoaControls.bindings(m);
				rows.add(new KeyRow(m, 0));
				for (int i = 1; i < binds.size(); i++) {
					rows.add(new KeyRow(m, i));
				}
				if (listenMapping == m && listenIndex >= Math.max(1, binds.size())) {
					rows.add(new KeyRow(m, listenIndex));
				}
			}
			this.replaceEntries(rows);
			this.setScrollAmount(keep);
		}

		abstract class Row extends ContainerObjectSelectionList.Entry<Row> {
		}

		final class CategoryRow extends Row {
			private final Component name;

			CategoryRow(Component name) {
				this.name = name;
			}

			@Override
			public void extractContent(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float partialTick) {
				g.centeredText(MultiKeybindScreen.this.font, this.name, KeyList.this.width / 2, getContentYMiddle() - 4, -1);
			}

			@Override
			public List<? extends GuiEventListener> children() {
				return List.of();
			}

			@Override
			public List<? extends NarratableEntry> narratables() {
				return List.of();
			}
		}

		/**
		 * One binding of a control. Index 0 is the main row (control name, "+" and Reset); the following indexes are shown as
		 * extra rows below it with a Remove button.
		 */
		final class KeyRow extends Row {
			private final KeyMapping mapping;
			private final int index;
			private final Component name;
			private final Button change;
			private final Button plus;
			private final Button reset;

			KeyRow(KeyMapping mapping, int index) {
				this.mapping = mapping;
				this.index = index;
				this.name = Component.translatable(mapping.getName());
				this.change = Button.builder(Component.empty(), b -> beginListening(mapping, index)).bounds(0, 0, 75, 20).build();
				if (index == 0) {
					this.plus = Button.builder(Component.literal("+"), b -> {
						int size = KhoaControls.bindings(mapping).size();
						if (size < MAX_BINDINGS) {
							beginListening(mapping, size);
						}
					}).bounds(0, 0, 20, 20).tooltip(Tooltip.create(Component.literal("Add another key for this control"))).build();
					this.reset = Button.builder(Component.translatable("controls.reset"), b -> {
						stopListening();
						KhoaControls.reset(mapping);
						KeyList.this.rebuild();
					}).bounds(0, 0, 50, 20).build();
				} else {
					this.plus = null;
					this.reset = Button.builder(Component.literal("Remove").withStyle(ChatFormatting.RED), b -> {
						stopListening();
						if (index < KhoaControls.bindings(mapping).size()) {
							KhoaControls.removeBinding(mapping, index);
						}
						KeyList.this.rebuild();
					}).bounds(0, 0, 50, 20).build();
				}
			}

			private void refresh() {
				List<List<InputConstants.Key>> binds = KhoaControls.bindings(mapping);
				List<InputConstants.Key> chord = index < binds.size() ? binds.get(index) : List.of();
				if (isListening(mapping, index)) {
					String text = listenKeys.isEmpty() ? "_" : KhoaControls.chordText(listenKeys);
					change.setMessage(Component.literal("> ").withStyle(ChatFormatting.YELLOW)
						.append(Component.literal(text).withStyle(ChatFormatting.WHITE, ChatFormatting.UNDERLINE))
						.append(Component.literal(" <").withStyle(ChatFormatting.YELLOW)));
					change.setTooltip(null);
				} else if (chord.isEmpty()) {
					change.setMessage(Component.translatable("key.keyboard.unknown"));
					change.setTooltip(null);
				} else {
					List<KeyMapping> others = KhoaControls.conflicts(mapping, index, chord);
					MutableComponent label = Component.literal(KhoaControls.chordText(chord));
					if (others.isEmpty()) {
						change.setMessage(label);
						change.setTooltip(null);
					} else {
						change.setMessage(Component.literal("[ ").append(label.withStyle(ChatFormatting.WHITE)).append(" ]")
							.withStyle(ChatFormatting.RED));
						MutableComponent names = Component.empty();
						for (int i = 0; i < others.size(); i++) {
							if (i > 0) {
								names.append(", ");
							}
							names.append(Component.translatable(others.get(i).getName()));
						}
						change.setTooltip(Tooltip.create(Component.translatable("controls.keybinds.duplicateKeybinds", names)));
					}
				}
				if (reset != null && index == 0) {
					reset.active = !KhoaControls.isDefault(mapping);
				}
				if (plus != null) {
					plus.active = binds.size() < MAX_BINDINGS;
				}
			}

			@Override
			public void extractContent(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float partialTick) {
				refresh();
				Minecraft mc = MultiKeybindScreen.this.minecraft;
				int resetX = getContentRight() - 55;
				int changeX = resetX - 5 - 75;
				int y = getContentY() - 2;
				reset.setPosition(resetX, y);
				reset.extractRenderState(g, mouseX, mouseY, partialTick);
				change.setPosition(changeX, y);
				change.extractRenderState(g, mouseX, mouseY, partialTick);
				int textRight = changeX - 4;
				if (plus != null) {
					plus.setPosition(changeX - 24, y);
					plus.extractRenderState(g, mouseX, mouseY, partialTick);
					textRight = changeX - 28;
				}
				Component shown = index == 0 ? name : Component.literal("+ extra key").withStyle(ChatFormatting.DARK_GRAY);
				String s = shown.getString();
				int limit = textRight - getContentX() - 2;
				String t = s;
				while (t.length() > 1 && mc.font.width(t) > limit) {
					t = t.substring(0, t.length() - 1);
				}
				if (t.length() < s.length()) {
					t = t.substring(0, Math.max(0, t.length() - 1)) + "...";
				}
				g.text(mc.font, index == 0 ? Component.literal(t) : Component.literal(t).withStyle(ChatFormatting.DARK_GRAY),
					getContentX() + (index == 0 ? 0 : 10), getContentYMiddle() - 4, -1);
				if (!listening() && index < KhoaControls.bindings(mapping).size()
					&& !KhoaControls.conflicts(mapping, index, KhoaControls.bindings(mapping).get(index)).isEmpty()) {
					g.fill(changeX - 6, getContentY() - 1, changeX - 3, getContentBottom(), 0xFFFFFF00);
				}
			}

			@Override
			public List<? extends GuiEventListener> children() {
				return plus == null ? List.of(change, reset) : List.of(change, plus, reset);
			}

			@Override
			public List<? extends NarratableEntry> narratables() {
				return plus == null ? List.of(change, reset) : List.of(change, plus, reset);
			}
		}
	}
}
