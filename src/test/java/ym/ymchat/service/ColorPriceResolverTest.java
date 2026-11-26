package ym.ymchat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import ym.ymchat.config.color.ColorPreset;
import ym.ymchat.service.color.ColorPriceResolver;

class ColorPriceResolverTest {

    @Test
    void resolvesConfiguredPriceTiers() {
        YamlConfiguration configuration = pricing();

        assertEquals(580, ColorPriceResolver.resolve(configuration, preset("a", "&a", List.of())));
        assertEquals(780, ColorPriceResolver.resolve(configuration, preset("mint", "#98FF98", List.of())));
        assertEquals(980, ColorPriceResolver.resolve(configuration, preset(
            "aurora",
            "#55FFAA",
            List.of("#00F5A0", "#00D9F5", "#8B5CF6")
        )));
    }

    @Test
    void perColorOverrideHasPriorityOverGradientTier() {
        YamlConfiguration configuration = pricing();
        configuration.set("Prices.rainbow", 1280);

        assertEquals(1280, ColorPriceResolver.resolve(configuration, preset(
            "rainbow",
            "#FFFFFF",
            List.of("#FF5555", "#FFFF55", "#55FF55")
        )));
    }

    @Test
    void fallsBackAndClampsNegativeOverrides() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("Default-Price", 580);
        configuration.set("Prices.crimson", -10);

        assertEquals(580, ColorPriceResolver.resolve(configuration, preset("unknown", "#123456", List.of())));
        assertEquals(0, ColorPriceResolver.resolve(configuration, preset("crimson", "#DC143C", List.of())));
    }

    private YamlConfiguration pricing() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("Default-Price", 580);
        configuration.set("Price-Tiers.Legacy", 580);
        configuration.set("Price-Tiers.RGB", 780);
        configuration.set("Price-Tiers.Gradient", 980);
        return configuration;
    }

    private ColorPreset preset(String id, String value, List<String> gradient) {
        return new ColorPreset(id, id, "ymchat.color." + id, value, gradient);
    }
}
