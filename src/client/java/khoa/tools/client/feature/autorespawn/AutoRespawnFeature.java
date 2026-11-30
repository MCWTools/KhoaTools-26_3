package khoa.tools.client.feature.autorespawn;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;

import khoa.api.util.Ticks;
import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.feature.KhoaFeature;
import khoa.tools.setting.Setting;

/** Presses "Respawn" for you after a delay plus a random extra delay. Not in hardcore worlds. */
public final class AutoRespawnFeature implements KhoaFeature {
	private static final String ID = "autorespawn";
	private static final double DEFAULT_DELAY = 0.5;
	private static final double DEFAULT_RANDOM = 1.0;
	/** The server did not answer: ask again after this many ticks. */
	private static final int RETRY_TICKS = 40;

	private boolean on;
	/** Ticks left until the next respawn request; -1 = not waiting. */
	private int wait = -1;

	@Override
	public String id() {
		return ID;
	}

	@Override
	public String displayName() {
		return "Auto Respawn";
	}

	@Override
	public String description() {
		return "Click the card to turn it on/off. When you die it respawns you after the delay plus a random extra delay. Does nothing in hardcore worlds.";
	}

	@Override
	public List<Setting> settings() {
		return List.of(
			Setting.decimal("delay", "Delay (seconds)", "Shortest wait before respawning. 0 = on the next tick.",
				0, 60, () -> KhoaConfig.getDouble(ID, "delay", DEFAULT_DELAY), v -> KhoaConfig.putDouble(ID, "delay", v)),
			Setting.decimal("random", "Random delay (seconds)", "A random extra wait from 0 up to this value is added at every death. 0 = always the same delay.",
				0, 60, () -> KhoaConfig.getDouble(ID, "random", DEFAULT_RANDOM), v -> KhoaConfig.putDouble(ID, "random", v)));
	}

	@Override
	public boolean isActive() {
		return on;
	}

	@Override
	public boolean persistEnabled() {
		return true;
	}

	@Override
	public void activate(Minecraft mc) {
		on = !on;
		wait = -1;
		KhoaFeature.say(mc, "Auto Respawn: " + (on ? "on" : "off"));
	}

	@Override
	public void onInit() {
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
	}

	private void tick(Minecraft mc) {
		if (!on || mc.player == null || mc.level == null || !mc.player.isDeadOrDying() || mc.level.getLevelData().isHardcore()) {
			wait = -1;
			return;
		}
		if (wait < 0) {
			int extra = ticks(KhoaConfig.getDouble(ID, "random", DEFAULT_RANDOM));
			// at least 1 tick, so everything that watches for the death (the death waypoint) sees it first
			wait = Math.max(1, ticks(KhoaConfig.getDouble(ID, "delay", DEFAULT_DELAY)) + ThreadLocalRandom.current().nextInt(extra + 1));
		}
		if (--wait <= 0) {
			wait = RETRY_TICKS;
			mc.player.respawn();
		}
	}

	private static int ticks(double seconds) {
		return seconds <= 0 ? 0 : Ticks.ofSeconds(seconds);
	}
}
