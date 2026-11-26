package ym.ymchat.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ColorCatalogResourceTest {

    private static final Set<String> NEW_GRADIENT_IDS = Set.of(
        "aurora",
        "galaxy",
        "flame",
        "glacier",
        "neon",
        "candy",
        "emerald_wave",
        "amethyst_dream",
        "rose_gold",
        "twilight",
        "lemon_lime",
        "abyss"
    );

    @Test
    void colorMenuReferencesCompleteCatalogWithMaterialsAndGradients() {
        YamlConfiguration colors = load("colors.yml");
        YamlConfiguration menu = load("gui/color-menu.yml");
        Map<String, Map<?, ?>> catalog = new LinkedHashMap<>();
        for (Map<?, ?> entry : colors.getMapList("Colors.rgb-colors")) {
            catalog.put(String.valueOf(entry.get("id")), entry);
        }

        List<String> menuIds = menu.getStringList("Color-Ids");
        assertEquals(43, menuIds.size());
        assertEquals(catalog.keySet(), new LinkedHashSet<>(menuIds));
        for (String id : menuIds) {
            assertFalse(menu.getString("Materials." + id, "").isBlank(), "Missing material for " + id);
        }
        for (String id : NEW_GRADIENT_IDS) {
            Map<?, ?> entry = catalog.get(id);
            assertNotNull(entry, "Missing gradient color " + id);
            Object gradientValue = entry.get("gradient");
            assertTrue(gradientValue instanceof Map<?, ?>, "Missing gradient section for " + id);
            Object colorsValue = ((Map<?, ?>) gradientValue).get("colors");
            assertTrue(colorsValue instanceof List<?> list && list.size() >= 2, "Missing gradient stops for " + id);
        }
    }

    private YamlConfiguration load(String resource) {
        InputStream stream = getClass().getClassLoader().getResourceAsStream(resource);
        assertNotNull(stream, "Missing resource " + resource);
        return YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }
}
