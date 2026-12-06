package khoa.tools.api;

import khoa.tools.client.config.KhoaCategories;
import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.feature.KhoaFeature;
import khoa.tools.client.feature.KhoaFeatures;

/**
 * What an addon gets in {@link KhoaToolsAddon#register}. A registered feature is a full KhoaTools feature: card in the GUI, config screen
 * ({@link KhoaFeature#settings()}), keybind and command-bind rows, /khoatoolsclient subcommand, saved on/off state, cheat switch.
 */
public final class KhoaFeatureRegistry {
	/** Adds the feature (ignored when a feature with the same id exists). It lands in the category "Other" until the user or {@link #register(KhoaFeature, String)} puts it elsewhere. */
	public void register(KhoaFeature feature) {
		KhoaFeatures.register(feature);
	}

	/**
	 * Adds the feature and puts it in the category (created when it does not exist). The placement happens only the first time this feature id
	 * is seen, so a category the user later moved it to (or removed it from) is respected.
	 */
	public void register(KhoaFeature feature, String category) {
		KhoaFeatures.register(feature);
		place(feature.id(), category);
	}

	/** Creates the category when it does not exist yet (case-insensitive match). */
	public void ensureCategory(String category) {
		for (String existing : KhoaCategories.names()) {
			if (existing.equalsIgnoreCase(category.trim())) {
				return;
			}
		}
		KhoaCategories.create(category);
	}

	private static void place(String featureId, String category) {
		String key = "placed:" + featureId;
		if (KhoaConfig.getBool("addons", key, false)) {
			return;
		}
		KhoaConfig.put("addons", key, true);
		if (KhoaCategories.categoryOf(featureId) != null) {
			return;
		}
		new KhoaFeatureRegistry().ensureCategory(category);
		KhoaCategories.add(featureId, category);
	}
}
