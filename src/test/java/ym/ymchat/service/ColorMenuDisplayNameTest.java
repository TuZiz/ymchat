package ym.ymchat.service.color;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import ym.ymchat.config.color.ColorPreset;

class ColorMenuDisplayNameTest {

    @Test
    void keepsSingleColorDisplayUnchanged() {
        ColorPreset preset = new ColorPreset(
            "mint",
            "&#98FF98薄荷绿",
            "ymchat.color.mint",
            "#98FF98"
        );

        assertEquals("&#98FF98薄荷绿", ColorMenuService.displayName(preset));
    }

    @Test
    void rendersGradientDisplayAcrossNameCharacters() {
        List<String> colors = List.of("#FFF200", "#A8E600", "#22C55E");
        ColorPreset preset = new ColorPreset(
            "lemon_lime",
            "&#C7F000青柠渐变",
            "ymchat.color.lemon_lime",
            "#C7F000",
            colors
        );

        assertEquals(
            ColorGradientUtil.applyGradientCodes("青柠渐变", colors),
            ColorMenuService.displayName(preset)
        );
    }

    @Test
    void classifiesColorTypesForConfiguredLore() {
        assertEquals("legacy", ColorMenuService.colorTypeKey(
            new ColorPreset("b", "青色", "permission", "&b")
        ));
        assertEquals("rgb", ColorMenuService.colorTypeKey(
            new ColorPreset("sky", "基础蓝", "permission", "#55CCFF")
        ));
        assertEquals("gradient", ColorMenuService.colorTypeKey(
            new ColorPreset("aurora", "极光渐变", "permission", "#55FFAA", List.of("#00F5A0", "#8B5CF6"))
        ));
        assertEquals("rainbow", ColorMenuService.colorTypeKey(
            new ColorPreset("rainbow", "彩虹渐变", "permission", "#FFFFFF", List.of("#FF5555", "#55FFFF"))
        ));
    }
}
