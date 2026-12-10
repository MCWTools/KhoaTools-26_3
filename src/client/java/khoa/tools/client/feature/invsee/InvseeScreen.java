package khoa.tools.client.feature.invsee;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Six read-only slots (main hand, off hand, helmet, chestplate, leggings, boots) of one player, plus a dropdown to pick the
 * player. This is a plain screen, not a container screen: there is no menu behind it, so no click can move or change anything.
 * The equipment is read from the player's entity every frame, so it is always what the server last sent.
 */
public final class InvseeScreen extends Screen {
	private static final EquipmentSlot[] SLOTS = {
		EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final String[] LABELS = { "Main hand", "Off hand", "Helmet", "Chestplate", "Leggings", "Boots" };
	/** Vanilla's grey outlines for empty slots (none for the main hand). */
	private static final String[] EMPTY_ICONS = { null, "shield", "helmet", "chestplate", "leggings", "boots" };

	private static final int SLOT = 18;
	private static final int GROUP_GAP = 6; // between the two hands and the four armor slots
	private static final int PANEL_W = 176;
	private static final int PANEL_H = 66;
	private static final int ROW_H = 14;

	/** The watched player. Kept by UUID: a player who leaves and comes back is a new entity. */
	private UUID target;
	private String targetName;
	private boolean dropdownOpen;
	private int dropdownScroll;

	InvseeScreen(AbstractClientPlayer player) {
		super(Component.literal("Invsee"));
		if (player != null) {
			select(player);
		}
	}

	private void select(AbstractClientPlayer player) {
		target = player.getUUID();
		targetName = InvseeFeature.name(player);
	}

	private AbstractClientPlayer targetPlayer() {
		if (target != null) {
			for (AbstractClientPlayer player : InvseeFeature.players(this.minecraft)) {
				if (player.getUUID().equals(target)) {
					return player;
				}
			}
		}
		return null;
	}

	private int panelX() {
		return (this.width - PANEL_W) / 2;
	}

	private int panelY() {
		return Math.max(4, (this.height - PANEL_H) / 2 - 20);
	}

	private int slotX(int i) {
		int rowW = SLOTS.length * SLOT + GROUP_GAP;
		return panelX() + (PANEL_W - rowW) / 2 + i * SLOT + (i >= 2 ? GROUP_GAP : 0);
	}

	private int slotY() {
		return panelY() + 40;
	}

	private int dropdownY() {
		return panelY() + 18;
	}

	private int visibleRows(int players) {
		int room = (this.height - (dropdownY() + 16) - 4) / ROW_H;
		return Math.max(1, Math.min(Math.min(10, room), Math.max(1, players)));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		AbstractClientPlayer player = targetPlayer();
		int x = panelX();
		int y = panelY();

		// Panel in the style of a vanilla container.
		g.fill(x - 1, y - 1, x + PANEL_W + 1, y + PANEL_H + 1, 0xFF000000);
		g.fill(x, y, x + PANEL_W, y + PANEL_H, 0xFFC6C6C6);
		g.text(this.font, this.title, x + 8, y + 6, 0xFF404040, false);
		if (target != null && player == null) {
			String away = "out of render distance";
			g.text(this.font, away, x + PANEL_W - 8 - this.font.width(away), y + 6, 0xFFAA0000, false);
		}

		// Dropdown button.
		int dy = dropdownY();
		boolean overButton = inButton(mouseX, mouseY);
		g.fill(x + 8, dy, x + PANEL_W - 8, dy + 16, 0xFF000000);
		g.fill(x + 9, dy + 1, x + PANEL_W - 9, dy + 15, overButton ? 0xFF666666 : 0xFF444444);
		g.text(this.font, targetName != null ? targetName : "Select a player...", x + 13, dy + 4, 0xFFFFFFFF);
		g.text(this.font, dropdownOpen ? "▲" : "▼", x + PANEL_W - 19, dy + 4, 0xFFFFFFFF);

		int hovered = -1;
		for (int i = 0; i < SLOTS.length; i++) {
			int sx = slotX(i);
			int sy = slotY();
			g.fill(sx, sy, sx + SLOT, sy + SLOT, 0xFF373737);
			g.fill(sx + 1, sy + 1, sx + SLOT, sy + SLOT, 0xFFFFFFFF);
			g.fill(sx + 1, sy + 1, sx + SLOT - 1, sy + SLOT - 1, 0xFF8B8B8B);
			ItemStack stack = player == null ? ItemStack.EMPTY : player.getItemBySlot(SLOTS[i]);
			if (!stack.isEmpty()) {
				g.item(stack, sx + 1, sy + 1);
				g.itemDecorations(this.font, stack, sx + 1, sy + 1); // count and durability bar
			} else if (EMPTY_ICONS[i] != null) {
				g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("container/slot/" + EMPTY_ICONS[i]),
					sx + 1, sy + 1, 16, 16);
			}
			if (!dropdownOpen && mouseX >= sx && mouseX < sx + SLOT && mouseY >= sy && mouseY < sy + SLOT) {
				hovered = i;
				g.fill(sx + 1, sy + 1, sx + SLOT - 1, sy + SLOT - 1, 0x60FFFFFF);
			}
		}

		if (dropdownOpen) {
			drawDropdown(g, mouseX, mouseY);
		} else if (hovered >= 0) {
			ItemStack stack = player == null ? ItemStack.EMPTY : player.getItemBySlot(SLOTS[hovered]);
			if (stack.isEmpty()) {
				g.setTooltipForNextFrame(this.font, Component.literal(LABELS[hovered] + ": empty"), mouseX, mouseY);
			} else {
				drawItemTooltip(g, stack, LABELS[hovered], mouseX, mouseY);
			}
		}
	}

	/** The vanilla tooltip (name, enchantments, trim, lore...) plus the slot, the count and the durability. */
	private void drawItemTooltip(GuiGraphicsExtractor g, ItemStack stack, String slot, int mouseX, int mouseY) {
		List<Component> lines = new ArrayList<>(getTooltipFromItem(this.minecraft, stack));
		String extra = slot + " | Count: " + stack.getCount();
		if (stack.isDamageableItem()) {
			extra += " | Durability: " + (stack.getMaxDamage() - stack.getDamageValue()) + "/" + stack.getMaxDamage();
		}
		lines.add(Component.literal(extra).withStyle(ChatFormatting.DARK_GRAY));
		g.setTooltipForNextFrame(this.font, lines, stack.getTooltipImage(), mouseX, mouseY, stack.get(DataComponents.TOOLTIP_STYLE));
	}

	private void drawDropdown(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		List<AbstractClientPlayer> players = InvseeFeature.players(this.minecraft);
		int rows = visibleRows(players.size());
		dropdownScroll = Math.max(0, Math.min(dropdownScroll, players.size() - rows));
		int x = panelX() + 8;
		int y = dropdownY() + 16;
		int w = PANEL_W - 16;
		g.nextStratum(); // above the slot items
		g.fill(x, y, x + w, y + rows * ROW_H + 2, 0xFF000000);
		if (players.isEmpty()) {
			g.text(this.font, "No players nearby", x + 5, y + 4, 0xFFAAAAAA);
			return;
		}
		for (int i = 0; i < rows; i++) {
			AbstractClientPlayer player = players.get(dropdownScroll + i);
			int ry = y + 1 + i * ROW_H;
			if (mouseX >= x && mouseX < x + w && mouseY >= ry && mouseY < ry + ROW_H) {
				g.fill(x + 1, ry, x + w - 1, ry + ROW_H, 0xFF555555);
			}
			g.text(this.font, InvseeFeature.name(player), x + 5, ry + 3, player.getUUID().equals(target) ? 0xFF55FF77 : 0xFFFFFFFF);
			if (this.minecraft.player != null) {
				String distance = Math.round(this.minecraft.player.distanceTo(player)) + "m";
				g.text(this.font, distance, x + w - 5 - this.font.width(distance), ry + 3, 0xFFAAAAAA);
			}
		}
	}

	private boolean inButton(double mouseX, double mouseY) {
		return mouseX >= panelX() + 8 && mouseX < panelX() + PANEL_W - 8 && mouseY >= dropdownY() && mouseY < dropdownY() + 16;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return super.mouseClicked(event, doubleClick);
		}
		if (inButton(event.x(), event.y())) {
			dropdownOpen = !dropdownOpen;
			return true;
		}
		if (dropdownOpen) {
			List<AbstractClientPlayer> players = InvseeFeature.players(this.minecraft);
			int x = panelX() + 8;
			double offset = event.y() - (dropdownY() + 17);
			if (event.x() >= x && event.x() < x + PANEL_W - 16 && offset >= 0 && offset < visibleRows(players.size()) * ROW_H) {
				int index = dropdownScroll + (int) (offset / ROW_H);
				if (index < players.size()) {
					select(players.get(index));
				}
			}
			dropdownOpen = false;
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (dropdownOpen) {
			dropdownScroll = Math.max(0, dropdownScroll - (int) Math.signum(scrollY)); // upper bound applied when drawing
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.minecraft.options.keyInventory.matches(event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
