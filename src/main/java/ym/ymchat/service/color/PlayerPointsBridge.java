package ym.ymchat.service.color;

import java.lang.reflect.Method;
import java.util.UUID;
import org.bukkit.plugin.Plugin;
import ym.ymchat.YmChatPlugin;

final class PlayerPointsBridge {

    private final YmChatPlugin plugin;

    PlayerPointsBridge(YmChatPlugin plugin) {
        this.plugin = plugin;
    }

    boolean available() {
        Plugin points = plugin.getServer().getPluginManager().getPlugin("PlayerPoints");
        return points != null && points.isEnabled();
    }

    int balance(UUID playerId) throws ReflectiveOperationException {
        Object api = api();
        Object value = api.getClass().getMethod("look", UUID.class).invoke(api, playerId);
        return value instanceof Number number ? Math.max(0, number.intValue()) : 0;
    }

    boolean take(UUID playerId, int amount) throws ReflectiveOperationException {
        Object api = api();
        Object value = method(api, "take").invoke(api, playerId, Math.max(0, amount));
        return !(value instanceof Boolean result) || result;
    }

    boolean give(UUID playerId, int amount) throws ReflectiveOperationException {
        Object api = api();
        Object value = method(api, "give").invoke(api, playerId, Math.max(0, amount));
        return !(value instanceof Boolean result) || result;
    }

    private Object api() throws ReflectiveOperationException {
        Plugin points = plugin.getServer().getPluginManager().getPlugin("PlayerPoints");
        if (points == null || !points.isEnabled()) {
            throw new IllegalStateException("PlayerPoints is unavailable");
        }
        return points.getClass().getMethod("getAPI").invoke(points);
    }

    private Method method(Object api, String name) throws NoSuchMethodException {
        return api.getClass().getMethod(name, UUID.class, int.class);
    }
}
