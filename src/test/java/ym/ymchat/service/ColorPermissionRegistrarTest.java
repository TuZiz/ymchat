package ym.ymchat.service.color;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import ym.ymchat.config.color.ColorChatSettings;
import ym.ymchat.config.color.ColorPreset;
import ym.ymchat.config.color.FixedColorSettings;
import ym.ymchat.config.color.InlineColorSettings;

class ColorPermissionRegistrarTest {

    @Test
    void collectsEnabledChatAndNameColorPermissions() {
        ColorChatSettings chatSettings = new ColorChatSettings(
            InlineColorSettings.defaults(),
            new FixedColorSettings(
                true,
                List.of(
                    new ColorPreset("mint", "Mint", "ymchat.color.mint", "#98FF98"),
                    new ColorPreset("blank", "Blank", " ", "#FFFFFF"),
                    new ColorPreset("duplicate", "Duplicate", "ymchat.color.mint", "#98FF98")
                )
            )
        );
        FixedColorSettings nameSettings = new FixedColorSettings(
            true,
            List.of(new ColorPreset("mint", "Mint", "ymchat.namecolor.mint", "#98FF98"))
        );

        Set<String> permissions = ColorPermissionRegistrar.collectColorPermissions(chatSettings, nameSettings);

        assertEquals(Set.of("ymchat.color.mint", "ymchat.namecolor.mint"), permissions);
    }

    @Test
    void skipsDisabledFixedColorSettings() {
        ColorChatSettings chatSettings = new ColorChatSettings(
            InlineColorSettings.defaults(),
            new FixedColorSettings(
                false,
                List.of(new ColorPreset("mint", "Mint", "ymchat.color.mint", "#98FF98"))
            )
        );
        FixedColorSettings nameSettings = new FixedColorSettings(
            false,
            List.of(new ColorPreset("mint", "Mint", "ymchat.namecolor.mint", "#98FF98"))
        );

        assertTrue(ColorPermissionRegistrar.collectColorPermissions(chatSettings, nameSettings).isEmpty());
    }
}
