package ym.ymchat.service.platform;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;

class ChatBubbleBridgeTest {
    public interface Presentation extends Plugin {
        Component decorateAcceptedChat(Player source, String channel, Component message);
        boolean canViewBubbles(Player viewer);
        void showAcceptedHead(Player source, String channel, String permission,
                              Component message, Collection<UUID> viewers);
    }

    @Test void preservesOriginalWhenAbsentOrPresentationFails() {
        var installed = new AtomicReference<Plugin>();
        ChatBubbleBridge bridge = bridge(installed);
        Component original = Component.text("accepted message");
        assertSame(original, bridge.decorate(null, "global", original));
        assertFalse(bridge.canView(null));
        installed.set(proxy(Presentation.class, (method, args) -> switch (method) {
            case "isEnabled" -> true;
            case "decorateAcceptedChat" -> throw new IllegalStateException("presentation failure");
            default -> null;
        }));
        assertSame(original, bridge.decorate(null, "global", original));
        assertFalse(bridge.canView(null));
    }

    @Test void forwardsOnlyAcceptedRecipientsAndFindsReplacementInstance() {
        var installed = new AtomicReference<Plugin>();
        var delivered = new AtomicReference<List<?>>();
        Component original = Component.text("accepted");
        Component framed = Component.text("framed");
        installed.set(proxy(Presentation.class, (method, args) -> switch (method) {
            case "isEnabled", "canViewBubbles" -> true;
            case "decorateAcceptedChat" -> framed;
            case "showAcceptedHead" -> { delivered.set(List.of(args[1], args[2], args[3], args[4])); yield null; }
            default -> null;
        }));
        ChatBubbleBridge bridge = bridge(installed);
        assertSame(framed, bridge.decorate(null, "world", original));
        assertTrue(bridge.canView(null));
        List<UUID> recipients = List.of(UUID.randomUUID());
        bridge.showHead(null, "world", "channel.world", original, recipients);
        assertEquals(List.of("world", "channel.world", original, recipients), delivered.get());
        installed.set(proxy(Presentation.class, (method, args) -> switch (method) {
            case "isEnabled" -> true;
            case "decorateAcceptedChat" -> original;
            default -> null;
        }));
        assertSame(original, bridge.decorate(null, "world", original));
    }

    private static ChatBubbleBridge bridge(AtomicReference<Plugin> installed) {
        PluginManager manager = proxy(PluginManager.class, (method, args) ->
            method.equals("getPlugin") ? installed.get() : null);
        Server server = proxy(Server.class, (method, args) -> method.equals("getPluginManager") ? manager : null);
        Plugin owner = proxy(Plugin.class, (method, args) -> switch (method) {
            case "getServer" -> server;
            case "getLogger" -> Logger.getLogger("ChatBubbleBridgeTest");
            default -> null;
        });
        return new ChatBubbleBridge(owner);
    }

    private interface Invocation { Object invoke(String method, Object[] args); }
    private static <T> T proxy(Class<T> type, Invocation invocation) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
            (instance, method, args) -> invocation.invoke(method.getName(), args)));
    }
}
