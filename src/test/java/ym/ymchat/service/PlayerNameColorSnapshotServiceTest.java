package ym.ymchat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ym.ymchat.config.color.ColorPreset;
import ym.ymchat.service.color.ColorGradientUtil;
import ym.ymchat.service.color.PlayerColorService;
import ym.ymchat.service.color.PlayerNameColorSnapshotService;

class PlayerNameColorSnapshotServiceTest {

    @Test
    void rendersSolidRgbNameAndReset() {
        PlayerNameColorSnapshotService service = new PlayerNameColorSnapshotService();
        UUID playerId = UUID.randomUUID();

        service.update(playerId, "Steve", resolved("&#FF55FF", null));

        assertEquals("&#FF55FFSteve&r", service.resolve(playerId, "fallback"));
    }

    @Test
    void rendersGradientAcrossPlayerName() {
        PlayerNameColorSnapshotService service = new PlayerNameColorSnapshotService();
        UUID playerId = UUID.randomUUID();
        ColorPreset rainbow = new ColorPreset(
            "rainbow",
            "Rainbow",
            "ymchat.namecolor.rainbow",
            "#FFFFFF",
            List.of("#FF0000", "#0000FF")
        );

        service.update(playerId, "Alex", resolved("&#FF0000", rainbow));

        assertEquals(
            ColorGradientUtil.applyGradientCodes("Alex", rainbow.gradientColors()) + "&r",
            service.resolve(playerId, "fallback")
        );
    }

    @Test
    void fallsBackWhenSnapshotIsMissingOrCleared() {
        PlayerNameColorSnapshotService service = new PlayerNameColorSnapshotService();
        UUID playerId = UUID.randomUUID();

        assertEquals("Alex", service.resolve(playerId, "Alex"));
        service.update(playerId, "Alex", resolved("&a", null));
        service.clear(playerId);
        assertEquals("Alex", service.resolve(playerId, "Alex"));
    }

    @Test
    void usesGrayDefaultWhenNoNameColorIsSelected() {
        PlayerNameColorSnapshotService service = new PlayerNameColorSnapshotService();
        UUID playerId = UUID.randomUUID();

        service.update(playerId, "Alex", null);

        assertEquals(
            PlayerColorService.DEFAULT_NAME_COLOR + "Alex&r",
            service.resolve(playerId, "fallback")
        );
    }

    private PlayerColorService.ResolvedColor resolved(String color, ColorPreset preset) {
        return new PlayerColorService.ResolvedColor(
            color,
            PlayerColorService.ColorSource.MANUAL_RGB,
            null,
            preset
        );
    }
}
