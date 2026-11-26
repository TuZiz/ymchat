package ym.ymchat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import ym.ymchat.config.showcase.ItemShowcaseLayout;
import ym.ymchat.config.showcase.ItemShowcaseLayoutLoader;

class ItemShowcaseLayoutTest {

    @Test
    void bundledLayoutIsThreeRowsWithCenteredItemAndGlassBorder() throws Exception {
        try (var stream = ItemShowcaseLayoutTest.class.getClassLoader().getResourceAsStream("gui/item-showcase.yml")) {
            assertNotNull(stream);
            YamlConfiguration configuration = YamlConfiguration.loadConfiguration(
                new InputStreamReader(stream, StandardCharsets.UTF_8)
            );
            List<String> shape = configuration.getStringList("Shape");

            assertEquals(3, shape.size());
            assertTrue(shape.stream().allMatch(row -> row.length() == 9));
            assertEquals("####i####", shape.get(1));

            Set<String> usedSymbols = new LinkedHashSet<>();
            shape.forEach(row -> row.chars()
                .mapToObj(value -> String.valueOf((char) value))
                .filter(symbol -> !" ".equals(symbol))
                .forEach(usedSymbols::add));
            ConfigurationSection keys = configuration.getConfigurationSection("Key");
            assertNotNull(keys);
            assertEquals(usedSymbols, keys.getKeys(false));

            ItemShowcaseLayout layout = new ItemShowcaseLayoutLoader().load(configuration, null);
            assertEquals(27, layout.size());
            assertEquals(13, layout.itemSlot());
            assertEquals(26, layout.staticItems().size());
            assertTrue(layout.staticItems().stream()
                .allMatch(item -> "GRAY_STAINED_GLASS_PANE".equals(item.material())));
        }
    }
}
