package khoa.tools.client.feature.invsee;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import khoa.tools.client.feature.KhoaFeature;

/**
 * Client-side invsee: shows what another player visibly carries (main hand, off hand, armor). The server never sends other
 * players' inventories to a client, so there is nothing more to show.
 */
public final class InvseeFeature implements KhoaFeature {
	/** The screen is opened on the next tick, so the closing chat screen / KhoaTools GUI cannot close it again. */
	private static InvseeScreen pending;

	@Override
	public String id() {
		return "invsee";
	}

	@Override
	public String displayName() {
		return "Invsee";
	}

	@Override
	public String description() {
		return "See a nearby player's main hand, off hand and armor (with enchantments, trim, count and durability), updated live. "
			+ "Look only, nothing can be moved. Only players inside your render distance. Command: /khoatoolsclient invsee <player>.";
	}

	@Override
	public void activate(Minecraft mc) {
		if (mc.level != null) {
			pending = new InvseeScreen(null);
		}
	}

	@Override
	public void onInit() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (pending != null) {
				InvseeScreen screen = pending;
				pending = null;
				if (mc.level != null) {
					mc.gui.setScreen(screen);
				}
			}
		});
	}

	@Override
	public void registerCommands(LiteralArgumentBuilder<FabricClientCommandSource> root, CommandBuildContext context) {
		root.then(ClientCommands.literal(id())
			.executes(ctx -> {
				activate(ctx.getSource().getClient());
				return 1;
			})
			.then(ClientCommands.argument("player", StringArgumentType.greedyString())
				.suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
					players(ctx.getSource().getClient()).stream().map(InvseeFeature::name), builder))
				.executes(ctx -> open(ctx.getSource(), StringArgumentType.getString(ctx, "player").trim()))));
	}

	private static int open(FabricClientCommandSource source, String wanted) {
		for (AbstractClientPlayer player : players(source.getClient())) {
			if (name(player).equalsIgnoreCase(wanted)) {
				pending = new InvseeScreen(player);
				return 1;
			}
		}
		source.sendError(Component.literal("Invsee: no player \"" + wanted + "\" in your render distance"));
		return 0;
	}

	/** The online players (they have a tab list entry, so most NPCs are left out) whose entity is loaded right now, by name. */
	static List<AbstractClientPlayer> players(Minecraft mc) {
		List<AbstractClientPlayer> out = new ArrayList<>();
		if (mc.level == null || mc.getConnection() == null) {
			return out;
		}
		for (AbstractClientPlayer player : mc.level.players()) {
			if (player != mc.player && mc.getConnection().getPlayerInfo(player.getUUID()) != null) {
				out.add(player);
			}
		}
		out.sort((a, b) -> name(a).compareToIgnoreCase(name(b)));
		return out;
	}

	static String name(AbstractClientPlayer player) {
		return player.getGameProfile().name();
	}
}
