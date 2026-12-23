package khoa.tools.client.feature.reload;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandBuildContext;

import khoa.tools.client.feature.KhoaFeature;

/** A card that opens a screen of buttons, each of which reads one file (or cache) from disk again. */
public final class ReloadConfigFeature implements KhoaFeature {
	/** Set by the command; the screen is opened on the next tick so the closing chat screen can't close it again. */
	private static boolean openNextTick;

	@Override
	public String id() {
		return "reloadconfig";
	}

	@Override
	public String displayName() {
		return "Reload Config";
	}

	@Override
	public String description() {
		return "Click the card for a screen of reload buttons: options.txt, saved hotbars, resource packs, KhoaTools config, waypoints and more, without restarting the game.";
	}

	@Override
	public void activate(Minecraft mc) {
		mc.gui.setScreen(new ReloadConfigScreen(mc.gui.screen()));
	}

	@Override
	public void onInit() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (openNextTick) {
				openNextTick = false;
				mc.gui.setScreen(new ReloadConfigScreen(null));
			}
		});
	}

	@Override
	public void registerCommands(LiteralArgumentBuilder<FabricClientCommandSource> root, CommandBuildContext context) {
		root.then(ClientCommands.literal(id()).executes(ctx -> {
			openNextTick = true;
			return 1;
		}));
	}
}
