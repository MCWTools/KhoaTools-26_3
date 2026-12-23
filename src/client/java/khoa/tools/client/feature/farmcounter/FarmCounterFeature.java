package khoa.tools.client.feature.farmcounter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.nbt.IntTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;

import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.feature.KhoaFeature;
import khoa.tools.setting.Setting;

/**
 * Measures a farm between start and stop: mobs that die nearby, items picked up and experience gained, with rates per second,
 * minute and hour. The feature's Keybind (or its card) starts and stops; stopping puts a clickable link to the report in chat.
 */
public final class FarmCounterFeature implements KhoaFeature {
	private static final String ID = "farmcounter";
	/** Click event of the chat link, handled by ChatScreenMixin (never sent to the server). */
	public static final Identifier OPEN_EVENT = Identifier.fromNamespaceAndPath("khoatools", "farm_stats");
	private static final List<String> DEATHS = List.of("Every mob dying near me", "Only mobs I hit");
	private static final int KEPT_REPORTS = 20;
	/** Ticks after a respawn or dimension change in which XP is only re-read: the server sends it again. */
	private static final int SETTLE_TICKS = 40;

	private static boolean recording;
	private static long runningNanos;
	private static long lastNanos;
	private static final Map<String, FarmReport.Line> MOBS = new LinkedHashMap<>();
	private static final Map<String, FarmReport.Line> ITEMS = new LinkedHashMap<>();
	private static final Set<Integer> DEAD = new HashSet<>();
	private static LocalPlayer lastPlayer;
	private static int settle;
	private static long lastXp;
	private static int lastLevel;
	private static long xp;
	private static long orbXp;
	private static int levels;
	private static int reportCount;
	private static final Map<Integer, FarmReport> REPORTS = new LinkedHashMap<>();

	@Override
	public String id() {
		return ID;
	}

	@Override
	public String displayName() {
		return "Farm Counter";
	}

	@Override
	public String description() {
		return "Records a farm: mobs killed, items picked up and XP gained, per second / minute / hour. "
			+ "Start and stop with this card or its Keybind; stopping gives a link in chat that opens the report.";
	}

	@Override
	public boolean isActive() {
		return recording;
	}

	@Override
	public List<Setting> settings() {
		return List.of(
			Setting.dropdown("deaths", "Which deaths count", "A farm usually kills without you, so every death nearby is the default.", DEATHS,
				() -> KhoaConfig.getInt(ID, "deaths", 0), v -> KhoaConfig.put(ID, "deaths", v)),
			Setting.slider("radius", "Mob radius", "Deaths farther than this many blocks are ignored.", 8, 128,
				() -> KhoaConfig.getInt(ID, "radius", 64), v -> KhoaConfig.put(ID, "radius", v)),
			Setting.bool("sound", "Sounds", "Play a sound when recording starts and stops.",
				() -> KhoaConfig.getBool(ID, "sound", true), v -> KhoaConfig.put(ID, "sound", v)),
			Setting.action("open", "Last report", "Opens the report of the last recording.", "Open", () -> openReport(reportCount)));
	}

	@Override
	public void activate(Minecraft mc) {
		if (recording) {
			stop(mc);
		} else if (mc.player != null) {
			start(mc);
		}
	}

	private static void start(Minecraft mc) {
		MOBS.clear();
		ITEMS.clear();
		DEAD.clear();
		runningNanos = 0;
		lastNanos = System.nanoTime();
		xp = 0;
		orbXp = 0;
		levels = 0;
		settle = 0;
		baseline(mc.player);
		recording = true;
		sound(mc, 1.6F);
		KhoaFeature.say(mc, "Farm Counter: recording started.");
	}

	private static void stop(Minecraft mc) {
		recording = false;
		double seconds = Math.max(1.0, runningNanos / 1e9);
		FarmReport report = new FarmReport(++reportCount, seconds, FarmReport.sorted(MOBS.values()), FarmReport.sorted(ITEMS.values()), xp, orbXp, levels);
		REPORTS.put(report.number(), report);
		while (REPORTS.size() > KEPT_REPORTS) {
			REPORTS.remove(REPORTS.keySet().iterator().next());
		}
		sound(mc, 0.8F);
		if (mc.player != null) { // sent even when feature messages are off: it is the way to the report
			Style link = Style.EMPTY.withColor(ChatFormatting.AQUA).withBold(true).withUnderlined(true)
				.withClickEvent(new ClickEvent.Custom(OPEN_EVENT, Optional.of(IntTag.valueOf(report.number()))))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Open the report")));
			mc.player.sendSystemMessage(Component.literal("Farm Counter: stopped after " + time(seconds) + ". ")
				.append(Component.literal("Click here to view farm stats").setStyle(link)));
		}
	}

	public static void openReport(int number) {
		Minecraft mc = Minecraft.getInstance();
		FarmReport report = REPORTS.get(number);
		if (report != null) {
			mc.gui.setScreen(new FarmStatsScreen(report));
		} else if (mc.player != null) {
			mc.player.sendSystemMessage(Component.literal("Farm Counter: no report to show. Record a farm first."));
		}
	}

	static String time(double seconds) {
		long s = Math.round(seconds);
		return s >= 3600 ? "%dh %02dm %02ds".formatted(s / 3600, s / 60 % 60, s % 60) : s >= 60 ? "%dm %02ds".formatted(s / 60, s % 60) : s + "s";
	}

	private static void sound(Minecraft mc, float pitch) {
		if (KhoaConfig.getBool(ID, "sound", true)) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, pitch));
		}
	}

	@Override
	public void onInit() {
		ClientTickEvents.END_CLIENT_TICK.register(FarmCounterFeature::tick);
	}

	private static void tick(Minecraft mc) {
		if (!recording) {
			return;
		}
		if (mc.player == null || mc.level == null) { // left the world
			stop(mc);
			return;
		}
		long now = System.nanoTime();
		if (!mc.isPaused()) {
			runningNanos += now - lastNanos;
		}
		lastNanos = now;
		tickXp(mc.player);
		boolean onlyMine = KhoaConfig.getInt(ID, "deaths", 0) == 1;
		double radius = KhoaConfig.getInt(ID, "radius", 64);
		for (Entity e : mc.level.entitiesForRendering()) {
			// a dying mob stays for 20 ticks, so every death is seen at least once
			if (e instanceof Mob mob && mob.isDeadOrDying() && mob.distanceToSqr(mc.player) <= radius * radius && !DEAD.contains(mob.getId())) {
				if (onlyMine && (mob.getLastDamageSource() == null || mob.getLastDamageSource().getEntity() != mc.player)) {
					continue;
				}
				DEAD.add(mob.getId());
				add(MOBS, mob.getType().getDescription().getString(), mobIcon(mob.getType()), 1);
			}
		}
		// ids are reused after a world change; forget the ones that are gone
		DEAD.removeIf(id -> mc.level.getEntity(id) == null);
	}

	private static ItemStack mobIcon(EntityType<?> type) {
		return SpawnEggItem.byId(type).map(item -> new ItemStack(item)).orElseGet(() -> new ItemStack(Items.SKELETON_SKULL));
	}

	private static void baseline(LocalPlayer player) {
		lastPlayer = player;
		lastLevel = player.experienceLevel;
		lastXp = XpPoints.total(player.experienceLevel, player.experienceProgress);
	}

	/** Adds only what was gained: spending levels (enchanting, anvil) or dying is not counted against the farm. */
	private static void tickXp(LocalPlayer player) {
		if (player != lastPlayer) {
			settle = SETTLE_TICKS;
		}
		if (settle > 0) {
			settle--;
			baseline(player);
			return;
		}
		long total = XpPoints.total(player.experienceLevel, player.experienceProgress);
		if (total > lastXp) {
			xp += total - lastXp;
			levels += Math.max(0, player.experienceLevel - lastLevel);
		}
		baseline(player);
	}

	/** From the pickup packet (see ClientPacketListenerPickupMixin), before the entity shrinks. */
	public static void onPickup(Entity entity, int amount) {
		if (!recording) {
			return;
		}
		if (entity instanceof ItemEntity item && !item.getItem().isEmpty()) {
			ItemStack stack = item.getItem();
			add(ITEMS, stack.getHoverName().getString(), stack.copyWithCount(1), amount);
		} else if (entity instanceof ExperienceOrb orb) {
			orbXp += (long) orb.getValue() * Math.max(1, amount);
		}
	}

	private static void add(Map<String, FarmReport.Line> map, String name, ItemStack icon, long count) {
		map.merge(name, new FarmReport.Line(name, icon, count), (a, b) -> new FarmReport.Line(a.name(), a.icon(), a.count() + b.count()));
	}

	@Override
	public void registerCommands(LiteralArgumentBuilder<FabricClientCommandSource> root, CommandBuildContext context) {
		root.then(ClientCommands.literal(ID).executes(ctx -> {
			activate(ctx.getSource().getClient());
			return 1;
		}).then(ClientCommands.literal("gui").executes(ctx -> {
			Minecraft mc = ctx.getSource().getClient();
			mc.execute(() -> openReport(reportCount)); // after the chat screen closed
			return 1;
		})));
	}
}
