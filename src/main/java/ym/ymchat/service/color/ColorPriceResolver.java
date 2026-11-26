package ym.ymchat.service.color;

import org.bukkit.configuration.ConfigurationSection;
import ym.ymchat.config.color.ColorPreset;

public final class ColorPriceResolver {

    private static final int DEFAULT_PRICE = 580;

    private ColorPriceResolver() {
    }

    public static int resolve(ConfigurationSection configuration, ColorPreset preset) {
        if (configuration == null) {
            return DEFAULT_PRICE;
        }
        int fallback = nonNegative(configuration.getInt("Default-Price", DEFAULT_PRICE));
        if (preset == null || preset.id() == null || preset.id().isBlank()) {
            return fallback;
        }

        String overridePath = "Prices." + preset.id();
        if (configuration.contains(overridePath)) {
            return nonNegative(configuration.getInt(overridePath, fallback));
        }

        String tier = preset.hasGradient()
            ? "Gradient"
            : PlayerColorService.normalizeLegacyCode(preset.value()) != null ? "Legacy" : "RGB";
        return nonNegative(configuration.getInt("Price-Tiers." + tier, fallback));
    }

    private static int nonNegative(int value) {
        return Math.max(0, value);
    }
}
