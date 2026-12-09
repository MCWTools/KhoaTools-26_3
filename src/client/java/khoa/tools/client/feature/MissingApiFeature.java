package khoa.tools.client.feature;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import khoa.tools.client.KhoaApiStatus;

/**
 * Stands in for a feature that needs KhoaAPILibs when the API is missing, too old or broken. It keeps the same id and name, so
 * the card, the command name and the saved config entries stay where they are, but all it does is tell the player what to do.
 * The real feature class is never loaded in that case (loading it would fail on its first call into the API).
 */
public final class MissingApiFeature implements KhoaFeature {
	private final String id;
	private final String name;

	public MissingApiFeature(String id, String name) {
		this.id = id;
		this.name = name;
	}

	@Override
	public String id() {
		return id;
	}

	@Override
	public String displayName() {
		return name;
	}

	@Override
	public String description() {
		return KhoaApiStatus.featureMessage() + ".";
	}

	@Override
	public void activate(Minecraft mc) {
		if (mc.player != null) {
			mc.player.sendSystemMessage(Component.literal("[KhoaTools] " + name + ": " + KhoaApiStatus.featureMessage() + ".")
				.withStyle(ChatFormatting.RED));
		}
	}
}
