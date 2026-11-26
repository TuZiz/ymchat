package ym.ymchat.service.color;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ColorMenuShapeTest {

    @Test
    void parsesProductionShapeAndActionSlots() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("Shape", List.of(
            "####i###r",
            "#vvvvvvv#",
            "#vvvvvvv#",
            "#vvvvvvv#",
            "#vvvvvvv#",
            "p##ox###n"
        ));

        ColorMenuService.MenuShape shape = ColorMenuService.MenuShape.parse(configuration);

        assertEquals(54, shape.size());
        assertEquals(List.of(
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
        ), shape.slots(ColorMenuService.Action.COLOR));
        assertEquals(List.of(4), shape.slots(ColorMenuService.Action.INFO));
        assertEquals(List.of(8), shape.slots(ColorMenuService.Action.RESET));
        assertEquals(List.of(45), shape.slots(ColorMenuService.Action.PREVIOUS));
        assertEquals(List.of(48), shape.slots(ColorMenuService.Action.OFF));
        assertEquals(List.of(53), shape.slots(ColorMenuService.Action.NEXT));
        assertEquals(List.of(49), shape.slots(ColorMenuService.Action.BACK));
    }

    @Test
    void resolvesConfiguredConsoleCommandForPlayer() {
        assertEquals(
            "trmenu open 菜单 Tu_Zi",
            ColorMenuService.resolveConsoleCommand("/trmenu open 菜单 %player_name%", "Tu_Zi")
        );
        assertEquals(
            "custom return Tu_Zi",
            ColorMenuService.resolveConsoleCommand("custom return %player%", "Tu_Zi")
        );
    }

    @Test
    void bundledMenuConfigUsesBackButtonAndConsoleCommand() throws Exception {
        try (var stream = ColorMenuShapeTest.class.getClassLoader().getResourceAsStream("gui/color-menu.yml")) {
            assertNotNull(stream);
            YamlConfiguration configuration = YamlConfiguration.loadConfiguration(
                new InputStreamReader(stream, StandardCharsets.UTF_8)
            );

            assertEquals("back", configuration.getString("Key-Bindings.x"));
            assertFalse(configuration.contains("Buttons.Close"));
            assertEquals(
                List.of("trmenu open 菜单 %player_name%"),
                configuration.getStringList("Buttons.Back.Console-Commands")
            );
            assertEquals("&#F2CC60&l✦ %color% &#F2CC60&l✦", configuration.getString("Item.Name"));
            assertTrue(configuration.getStringList("Lore.Owned").stream()
                .anyMatch(line -> line.contains("%color_type%")));
            assertTrue(configuration.getStringList("Lore.Locked").stream()
                .anyMatch(line -> line.contains("%scope_name%") && line.contains("适用位置")));
            assertTrue(configuration.getStringList("Buttons.Info.Lore").stream()
                .anyMatch(line -> line.contains("%price_rainbow%")));

            ColorMenuService.ResetFeedback feedback = ColorMenuService.resetFeedback(
                configuration,
                ColorScope.NAME,
                ColorMenuService.View.SHOP
            );
            assertEquals("&#55E690&l重置成功", feedback.title());
            assertEquals("&#F0F6FC名字颜色已恢复为默认值", feedback.subtitle());
            assertEquals(List.of("&#55E690✔ &#F0F6FC已将名字颜色恢复为默认值。"), feedback.tell());
            assertEquals(10, feedback.fadeInTicks());
            assertEquals(40, feedback.stayTicks());
            assertEquals(10, feedback.fadeOutTicks());
        }
    }

    @Test
    void recognizesPreviousBundledLoreAndInfoForSafeMigration() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("Lore.Owned", List.of(
            "",
            " &#7B8496▪ &#B9C0CC当前状态: &#55E690&l已拥有",
            "",
            " &#B9C0CC&n点击立即使用该颜色&r "
        ));
        configuration.set("Lore.Locked", List.of(
            "",
            " &#7B8496▪ &#B9C0CC当前状态: &#FF6B6B&l未解锁",
            " &#7B8496▪ &#B9C0CC解锁价格: &#FFD166%price% &#FFD166✦ 星辰",
            "",
            " &#B9C0CC&n点击消耗星辰购买&r "
        ));
        configuration.set("Buttons.Info.Name", "&#58A6FF&l✦ %scope_name%%view_name% ✦");
        configuration.set("Buttons.Info.Lore", List.of(
            " &#7B8496&m━━━━━━━━━━━━━━━━━━━━━",
            " &#7B8496▪ &#B9C0CC商品区域: &#F8FAFC7 × 4",
            " &#7B8496▪ &#B9C0CC当前页数: &#FFD166%page% &#7B8496/ &#F8FAFC%pages%",
            " &#7B8496&m━━━━━━━━━━━━━━━━━━━━━"
        ));

        assertTrue(ColorMenuService.hasPreviousBundledLore(configuration));
        assertTrue(ColorMenuService.hasPreviousBundledInfo(configuration));

        configuration.set("Lore.Owned", List.of("自定义介绍"));
        configuration.set("Buttons.Info.Name", "自定义说明");

        assertFalse(ColorMenuService.hasPreviousBundledLore(configuration));
        assertFalse(ColorMenuService.hasPreviousBundledInfo(configuration));
    }

    @Test
    void normalizesRowsAndFallsBackWhenNoColorSlotExists() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("Shape", List.of("x"));

        ColorMenuService.MenuShape shape = ColorMenuService.MenuShape.parse(configuration);

        assertEquals(54, shape.size());
        assertEquals(28, shape.slots(ColorMenuService.Action.COLOR).size());
    }

    @Test
    void recognizesOldBundledShapesWithoutMatchingCurrentOrCustomLayouts() {
        assertTrue(ColorMenuService.isBundledDefaultShape(List.of(
            "#########", "#ctb###i#", "#vvv###h#", "#       #", "####x####"
        )));
        assertTrue(ColorMenuService.isBundledDefaultShape(List.of(
            "####i####", "#vvvvvvv#", "#vvvvvvv#", "#vvvvvvv#", "#vvvvvvv#", "p###x###n"
        )));
        assertTrue(ColorMenuService.isBundledDefaultShape(List.of(
            "c#t#i#b##", "#vvvvvvv#", "#vvvvvvv#", "#vvvvvvv#", "#vvvvvvv#", "p##oxr##n"
        )));
        assertFalse(ColorMenuService.isBundledDefaultShape(List.of(
            "####i###r", "#vvvvvvv#", "#vvvvvvv#", "#vvvvvvv#", "#vvvvvvv#", "p##ox###n"
        )));
        assertFalse(ColorMenuService.isBundledDefaultShape(List.of(
            "r###i####", "#vvvvvvv#", "#vvvvvvv#", "#vvvvvvv#", "#vvvvvvv#", "p###x###n"
        )));
    }
}
