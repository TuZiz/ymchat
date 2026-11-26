package ym.ymchat.config.showcase;

import java.util.ArrayList;
import java.util.List;

public record ItemShowcaseLayout(
    String title,
    int size,
    int itemSlot,
    List<StaticItemConfig> staticItems
) {

    public ItemShowcaseLayout {
        title = title == null || title.isBlank() ? "Item Showcase" : title;
        size = 27;
        itemSlot = itemSlot < 0 || itemSlot >= size ? 13 : itemSlot;
        staticItems = staticItems == null ? List.of() : List.copyOf(staticItems);
    }

    public static ItemShowcaseLayout defaults() {
        List<StaticItemConfig> staticItems = new ArrayList<>();
        for (int slot = 0; slot < 27; slot++) {
            if (slot != 13) {
                staticItems.add(new StaticItemConfig(slot, "GRAY_STAINED_GLASS_PANE", " ", List.of()));
            }
        }
        return new ItemShowcaseLayout("Item Showcase", 27, 13, staticItems);
    }

    public record StaticItemConfig(
        int slot,
        String material,
        String name,
        List<String> lore
    ) {

        public StaticItemConfig {
            material = material == null || material.isBlank() ? "GRAY_STAINED_GLASS_PANE" : material;
            name = name == null ? " " : name;
            lore = lore == null ? List.of() : List.copyOf(lore);
        }
    }
}
