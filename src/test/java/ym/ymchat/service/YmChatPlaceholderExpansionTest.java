package ym.ymchat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.UUID;
import org.bukkit.OfflinePlayer;
import org.junit.jupiter.api.Test;
import ym.ymchat.service.color.PlayerColorService;
import ym.ymchat.service.color.PlayerNameColorSnapshotService;
import ym.ymchat.service.platform.YmChatPlaceholderExpansion;

class YmChatPlaceholderExpansionTest {

    @Test
    void exposesColoredNameAndRejectsUnknownParameters() {
        UUID playerId = UUID.randomUUID();
        PlayerNameColorSnapshotService coloredNames = new PlayerNameColorSnapshotService();
        coloredNames.update(
            playerId,
            "Alex",
            new PlayerColorService.ResolvedColor(
                "&#55CCFF",
                PlayerColorService.ColorSource.MANUAL_RGB,
                null,
                null
            )
        );
        YmChatPlaceholderExpansion expansion = new YmChatPlaceholderExpansion(coloredNames, "Codex", "1.0.0");
        OfflinePlayer player = offlinePlayer(playerId, "Alex");

        assertEquals("ymchat", expansion.getIdentifier());
        assertEquals("Codex", expansion.getAuthor());
        assertEquals("1.0.0", expansion.getVersion());
        assertTrue(expansion.persist());
        assertEquals("&#55CCFFAlex&r", expansion.onRequest(player, "colored_name"));
        assertNull(expansion.onRequest(player, "missing"));
    }

    private OfflinePlayer offlinePlayer(UUID playerId, String playerName) {
        return (OfflinePlayer) Proxy.newProxyInstance(
            OfflinePlayer.class.getClassLoader(),
            new Class<?>[]{OfflinePlayer.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "getUniqueId" -> playerId;
                case "getName" -> playerName;
                default -> defaultValue(method.getReturnType());
            }
        );
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == double.class) {
            return 0D;
        }
        if (type == float.class) {
            return 0F;
        }
        if (type == short.class) {
            return (short) 0;
        }
        if (type == byte.class) {
            return (byte) 0;
        }
        if (type == char.class) {
            return '\0';
        }
        return null;
    }
}
