package khoa.tools.client.feature.autoreconnect;

import java.util.List;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.feature.KhoaFeature;
import khoa.api.util.Ticks;
import khoa.tools.setting.Setting;

/** Reconnects to the last multiplayer server after a kick/connection loss (only from the "Disconnected" screen). */
public final class AutoReconnectFeature implements KhoaFeature {
	private static boolean on;
	private static ServerData last;
	private static int wait = -1;
	private static int total = 1;

	/** PolyPlus (OneClient) swaps the vanilla screen for its own one, which does not extend DisconnectedScreen. */
	private static final String POLYPLUS_SCREEN = "org.polyfrost.polyplus.client.gui.screens.connection.DisconnectedShellScreen";

	private static boolean isDisconnected(Screen screen) {
		return screen instanceof DisconnectedScreen || screen != null && screen.getClass().getName().equals(POLYPLUS_SCREEN);
	}

	@Override
	public String id() {
		return "autoreconnect";
	}

	@Override
	public String displayName() {
		return "Auto Reconnect";
	}

	@Override
	public String description() {
		return "When you get disconnected from a server, joins it again after the interval. Keeps retrying while the server is down. "
			+ "Leaving with the Disconnect button does not trigger it.";
	}

	@Override
	public List<Setting> settings() {
		return List.of(Setting.decimal("interval", "Interval (seconds)", "Wait before each reconnect attempt. Converted to ticks: seconds x 20, rounded up.",
			0.05, 3600, () -> KhoaConfig.getDouble(id(), "interval", 5), v -> KhoaConfig.putDouble(id(), "interval", v)));
	}

	@Override
	public boolean isActive() {
		return on;
	}

	/** Saved in config/khoatools.json: it used to switch itself off on every game start. */
	@Override
	public boolean persistEnabled() {
		return true;
	}

	@Override
	public void activate(Minecraft mc) {
		on = !on;
		wait = -1;
		KhoaFeature.say(mc, "Auto Reconnect: " + (on ? "on" : "off"));
	}

	@Override
	public void onInit() {
		// Countdown on the Disconnected screen: "Auto reconnect in 5s" ... 1s, with a progress bar.
		ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (isDisconnected(screen)) {
				ScreenEvents.afterExtract(screen).register((scr, g, mouseX, mouseY, partial) -> {
					if (!on || last == null || wait < 0) {
						return;
					}
					int seconds = (wait + 19) / 20;
					String text = "Auto reconnect in " + seconds + "s";
					int cx = scr.width / 2;
					int tw = client.font.width(text);
					g.text(client.font, text, cx - tw / 2, 14, 0xFFFFCC33);
					int barW = 120;
					int x1 = cx - barW / 2;
					int filled = barW - (int) (barW * (wait / (double) Math.max(1, total)));
					g.fill(x1, 28, x1 + barW, 31, 0x80000000);
					g.fill(x1, 28, x1 + filled, 31, 0xFFFFCC33);
				});
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			ServerData current = mc.getCurrentServer();
			if (mc.level != null && current != null) {
				// Keep a snapshot; launchers / server-transfer mods can mutate Minecraft's live ServerData object.
				last = new ServerData(current.name, current.ip, current.type());
				wait = -1;
				return;
			}
			if (!on || last == null || !isDisconnected(mc.gui.screen())) {
				wait = -1;
				return;
			}
			if (wait < 0) {
				wait = Math.max(1, Ticks.ofSeconds(KhoaConfig.getDouble(id(), "interval", 5)));
				total = wait;
			}
			if (--wait <= 0) {
				wait = -1;
				ConnectScreen.startConnecting(new JoinMultiplayerScreen(new TitleScreen()), mc, ServerAddress.parseString(last.ip), last, false, null);
			}
		});
	}
}
