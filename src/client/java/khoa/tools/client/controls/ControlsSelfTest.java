package khoa.tools.client.controls;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

import khoa.tools.client.mixin.KeyMappingAccessor;

/**
 * Dev only ({@code gradlew runClient -Pcontrolstest}): feeds synthetic key events straight into {@link KhoaControls} (the same entry
 * points the mixin calls) and checks the control states, then opens the controls screen for a screenshot and closes the game.
 * Log: run/config/khoatools-controlstest.log.
 */
public final class ControlsSelfTest {
	private static final boolean AUTO = System.getProperty("khoatools.controlstest") != null;
	private static int ticks;
	private static int passes;
	private static int failures;
	private static Path log;

	private ControlsSelfTest() {
	}

	public static void init() {
		if (AUTO) {
			ClientTickEvents.END_CLIENT_TICK.register(ControlsSelfTest::tick);
		}
	}

	private static void write(String line) {
		try {
			Files.writeString(log, line + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (IOException ignored) {
		}
	}

	private static void check(String name, boolean ok) {
		if (ok) {
			passes++;
		} else {
			failures++;
		}
		write((ok ? "PASS " : "FAIL ") + name);
	}

	private static InputConstants.Key kb(String name) {
		return InputConstants.getKey("key.keyboard." + name);
	}

	private static InputConstants.Key mouse(int n) {
		return InputConstants.Type.MOUSE.getOrCreate(n);
	}

	private static void tick(Minecraft mc) {
		if (log == null) {
			log = FabricLoader.getInstance().getConfigDir().resolve("khoatools-controlstest.log");
			try {
				Files.deleteIfExists(log);
			} catch (IOException ignored) {
			}
		}
		if (mc.player == null) {
			return;
		}
		ticks++;
		if (ticks == 100) {
			run(mc);
			mc.gui.setScreen(new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(null, mc.options));
		} else if (ticks == 110) {
			vanillaPlus(mc);
			mc.gui.setScreen(null);
			sprintFeature(mc, 0);
		} else if (ticks == 114) {
			sprintFeature(mc, 1);
		} else if (ticks == 118) {
			sprintFeature(mc, 2);
		} else if (ticks == 122) {
			sprintFeature(mc, 3);
			sprintFeature(mc, 4);
		} else if (ticks == 126) {
			sprintFeature(mc, 5);
		} else if (ticks == 130 - 1) {
			sprintFeature(mc, 6);
			sprintFeature(mc, 7);
		} else if (ticks == 130) {
			Screenshot.grab(mc.gameDirectory, "controlstest.png", mc.gameRenderer.mainRenderTarget(), 1, c -> write("screenshot saved"));
		} else if (ticks == 160) {
			write("RESULT passes=" + passes + " failures=" + failures);
			mc.stop();
		}
	}

	/** The "+" extension on the vanilla Key Binds screen: add an extra key through the same entry points the button and the screen use. */
	private static void vanillaPlus(Minecraft mc) {
		var screen = mc.gui.screen();
		check("vanilla KeyBindsScreen is open", screen instanceof net.minecraft.client.gui.screens.options.controls.KeyBindsScreen);
		net.minecraft.client.gui.screens.options.controls.KeyBindsList list = null;
		for (var child : screen.children()) {
			if (child instanceof net.minecraft.client.gui.screens.options.controls.KeyBindsList l) {
				list = l;
			}
		}
		check("key list found", list != null);
		if (list == null) {
			return;
		}
		KeyMapping use = mc.options.keyUse;
		KhoaControls.reset(use);
		list.resetMappingAndUpdateButtons();
		long before = list.children().stream().filter(e -> e instanceof ExtraKeyEntry).count();
		KhoaExtraKeys.beginNew(list, use);
		check("placeholder row appears", list.children().stream().filter(e -> e instanceof ExtraKeyEntry).count() == before + 1);
		check("listening", KhoaExtraKeys.isListening(use, KhoaControls.bindings(use).size()));
		KhoaExtraKeys.addKey(kb("f9"));
		KhoaExtraKeys.tick();
		check("f9 added as extra key", KhoaControls.bindings(use).stream().anyMatch(b -> b.size() == 1 && b.get(0).equals(kb("f9"))));
		check("not listening any more", !KhoaExtraKeys.listening());
		check("extra row now permanent", list.children().stream().filter(e -> e instanceof ExtraKeyEntry).count() == before + 1);
	}

	private static khoa.tools.client.feature.KhoaFeature feature(String id) {
		for (var f : khoa.tools.client.feature.KhoaFeatures.all()) {
			if (f.id().equals(id)) {
				return f;
			}
		}
		throw new IllegalStateException("no feature " + id);
	}

	/** Auto Sprint keeps the sprint key down (hold mode and toggle mode); Auto Reconnect now saves its state. */
	private static void sprintFeature(Minecraft mc, int step) {
		var sprint = feature("autosprint");
		var reconnect = feature("autoreconnect");
		var toggleOpt = mc.options.toggleSprint();
		var key = mc.options.keySprint;
		if (step == 0 || step == 4) {
			toggleOpt.set(step == 4); // 0 = hold mode, 4 = toggle mode
			KhoaControls.clearActive();
			key.setDown(false);
			if (key.isDown()) {
				key.setDown(true); // a toggle key that was left on: flip it off
			}
			if (!sprint.isActive()) {
				sprint.activate(mc);
			}
			return;
		}
		String mode = step < 4 ? "hold" : "toggle";
		switch (step) {
			case 1, 5 -> {
				check("auto sprint holds the key (" + mode + ")", key.isDown());
				key.setDown(toggleOpt.get()); // the player presses (toggle) / lets go (hold) of the sprint key
				check("the player's own release really turned it off (" + mode + ")", !key.isDown());
			}
			case 2, 6 -> {
				check("auto sprint takes it back after the player stops it (" + mode + ")", key.isDown());
				sprint.activate(mc);
				check("auto sprint off releases the key (" + mode + ")", !key.isDown());
				check("auto sprint card is off (" + mode + ")", !sprint.isActive());
				if (step == 2) {
					check("auto sprint is registered", khoa.tools.client.feature.KhoaFeatures.all().contains(sprint));
					check("auto reconnect persists its state", reconnect.persistEnabled());
					if (!reconnect.isActive()) {
						reconnect.activate(mc);
					}
				}
			}
			case 3 -> {
				check("auto reconnect state saved as enabled", khoa.tools.client.config.KhoaConfig.getBool("autoreconnect", "enabled", false));
				reconnect.activate(mc);
			}
			case 7 -> toggleOpt.set(true);
		}
	}

	private static int clicks(KeyMapping m) {
		return ((KeyMappingAccessor) m).khoa$getClickCount();
	}

	private static void run(Minecraft mc) {
		KeyMapping attack = mc.options.keyAttack;
		KeyMapping use = mc.options.keyUse;
		KeyMapping jump = mc.options.keyJump;
		KeyMapping sprint = mc.options.keySprint;
		for (KeyMapping m : mc.options.keyMappings) {
			if (KhoaControls.bindings(m).stream().anyMatch(b -> b.get(b.size() - 1).equals(kb("a")))) {
				write("INFO key A is bound to " + m.getName());
			}
		}
		for (KeyMapping m : new KeyMapping[] {attack, use, jump, sprint}) {
			KhoaControls.reset(m);
		}
		KhoaControls.clearActive();

		// 1. an extra plain binding (Tab) for Attack, next to the left click
		KhoaControls.setBinding(attack, 1, List.of(kb("tab")));
		check("attack has 2 bindings", KhoaControls.bindings(attack).size() == 2);
		KhoaControls.onSet(kb("tab"), true);
		KhoaControls.onClick(kb("tab"));
		check("tab presses attack", attack.isDown() && clicks(attack) >= 1);
		KhoaControls.onSet(kb("tab"), false);
		check("tab release lets go", !attack.isDown());

		// 2. the vanilla key still works while the extra exists, and holding both keeps it down until both are up
		InputConstants.Key left = mouse(InputConstants.MOUSE_BUTTON_LEFT);
		KhoaControls.onSet(left, true);
		KhoaControls.onSet(kb("tab"), true);
		KhoaControls.onSet(left, false);
		check("still down while tab is held", attack.isDown());
		KhoaControls.onSet(kb("tab"), false);
		check("up after both released", !attack.isDown());

		// 3. two controls on one key both run
		KhoaControls.setBinding(attack, 2, List.of(kb("g")));
		KhoaControls.setBinding(use, 1, List.of(kb("g")));
		KhoaControls.onSet(kb("g"), true);
		check("same key runs both controls", attack.isDown() && use.isDown());
		KhoaControls.onSet(kb("g"), false);
		check("same key releases both", !attack.isDown() && !use.isDown());

		// 4. a chord with a modifier: mouse button 4 + K for Jump (mouse 4 is tracked from events, so it can be faked here)
		KhoaControls.setBinding(jump, 1, List.of(mouse(InputConstants.MOUSE_BUTTON_4), kb("k")));
		KhoaControls.onSet(kb("k"), true);
		check("chord does not fire without its modifier", !jump.isDown());
		KhoaControls.onSet(kb("k"), false);
		KhoaControls.onSet(mouse(InputConstants.MOUSE_BUTTON_4), true);
		KhoaControls.onSet(kb("k"), true);
		check("chord fires with the modifier held", jump.isDown());
		KhoaControls.onSet(kb("k"), false);
		check("chord releases", !jump.isDown());

		// 5. the more specific chord wins over a plain binding on the same trigger
		KhoaControls.setBinding(sprint, 1, List.of(kb("k")));
		KhoaControls.onSet(kb("k"), true);
		check("modifier + K fires jump, not the plain K (sprint)", jump.isDown() && !sprint.isDown());
		KhoaControls.onSet(kb("k"), false);
		KhoaControls.onSet(mouse(InputConstants.MOUSE_BUTTON_4), false);
		KhoaControls.onSet(kb("k"), true);
		check("plain K fires sprint without the modifier", sprint.isDown() && !jump.isDown());
		KhoaControls.onSet(kb("k"), false);

		// 6. a chord as the first (vanilla) binding keeps the vanilla key as the trigger
		KhoaControls.setBinding(use, 0, List.of(kb("left.shift"), kb("j")));
		check("vanilla key is the last key of the chord", KhoaControls.vanillaKey(use).equals(kb("j")));
		check("chord text", KhoaControls.chordText(KhoaControls.bindings(use).get(0)).contains("+"));

		for (KeyMapping m : new KeyMapping[] {attack, use, jump, sprint}) {
			KhoaControls.reset(m);
		}
		check("reset restores defaults", KhoaControls.isDefault(attack) && KhoaControls.bindings(attack).size() == 1);
	}
}
