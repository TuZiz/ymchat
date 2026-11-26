package ym.ymchat.config.showcase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import ym.ymchat.service.language.LanguageService;

public final class ItemShowcaseLayoutLoader {

    private static final List<String> DEFAULT_SHAPE = List.of(
        "#########",
        "####i####",
        "#########"
    );

    public ItemShowcaseLayout load(FileConfiguration configuration, LanguageService languageService) {
        if (configuration == null) {
            return ItemShowcaseLayout.defaults();
        }

        ItemShowcaseLayout defaults = ItemShowcaseLayout.defaults();
        List<String> shape = normalizeShape(configuration.getStringList("Shape"));
        Map<String, KeyDefinition> definitions = parseKeyDefinitions(
            configuration.getConfigurationSection("Key"),
            languageService
        );
        List<ItemShowcaseLayout.StaticItemConfig> staticItems = new ArrayList<>();
        int itemSlot = -1;

        for (int row = 0; row < shape.size(); row++) {
            String line = shape.get(row);
            for (int column = 0; column < 9; column++) {
                String symbol = String.valueOf(line.charAt(column));
                if (" ".equals(symbol)) {
                    continue;
                }
                KeyDefinition definition = definitions.get(symbol);
                if (definition == null) {
                    continue;
                }
                int slot = row * 9 + column;
                if ("item".equals(definition.action()) && itemSlot < 0) {
                    itemSlot = slot;
                    continue;
                }
                staticItems.add(new ItemShowcaseLayout.StaticItemConfig(
                    slot,
                    definition.material(),
                    definition.name(),
                    definition.lore()
                ));
            }
        }

        if (itemSlot < 0 || staticItems.isEmpty()) {
            return defaults;
        }
        String title = resolveString(
            languageService,
            configuration.getString("Title", defaults.title())
        );
        return new ItemShowcaseLayout(title, 27, itemSlot, staticItems);
    }

    private List<String> normalizeShape(List<String> configured) {
        if (configured == null || configured.size() != 3) {
            return DEFAULT_SHAPE;
        }
        for (String line : configured) {
            if (line == null || line.length() != 9) {
                return DEFAULT_SHAPE;
            }
        }
        return List.copyOf(configured);
    }

    private Map<String, KeyDefinition> parseKeyDefinitions(
        ConfigurationSection section,
        LanguageService languageService
    ) {
        Map<String, KeyDefinition> definitions = new LinkedHashMap<>();
        if (section == null) {
            definitions.put("#", new KeyDefinition("static", "GRAY_STAINED_GLASS_PANE", " ", List.of()));
            definitions.put("i", new KeyDefinition("item", "STONE", " ", List.of()));
            return definitions;
        }

        for (String rawSymbol : section.getKeys(false)) {
            if (rawSymbol == null || rawSymbol.isBlank()) {
                continue;
            }
            ConfigurationSection definition = section.getConfigurationSection(rawSymbol);
            if (definition == null) {
                continue;
            }
            definitions.put(rawSymbol.substring(0, 1), new KeyDefinition(
                definition.getString("action", "static"),
                definition.getString("material", "GRAY_STAINED_GLASS_PANE"),
                resolveString(languageService, definition.getString("name", " ")),
                resolveList(languageService, readStringList(definition, "lore"))
            ));
        }
        return definitions;
    }

    private String resolveString(LanguageService languageService, String value) {
        return languageService == null ? value : languageService.resolveConfigured(value);
    }

    private List<String> resolveList(LanguageService languageService, List<String> values) {
        return languageService == null ? List.copyOf(values) : languageService.resolveConfiguredList(values);
    }

    private List<String> readStringList(ConfigurationSection section, String path) {
        Object raw = section.get(path);
        if (raw instanceof List<?> list) {
            List<String> values = new ArrayList<>();
            for (Object value : list) {
                if (value != null) {
                    values.add(value.toString());
                }
            }
            return List.copyOf(values);
        }
        if (raw instanceof String string) {
            return List.of(string);
        }
        return List.of();
    }

    private record KeyDefinition(
        String action,
        String material,
        String name,
        List<String> lore
    ) {

        private KeyDefinition {
            action = action == null || action.isBlank() ? "static" : action.trim().toLowerCase(Locale.ROOT);
            material = material == null || material.isBlank() ? "GRAY_STAINED_GLASS_PANE" : material;
            name = name == null ? " " : name;
            lore = lore == null ? List.of() : List.copyOf(lore);
        }
    }
}
