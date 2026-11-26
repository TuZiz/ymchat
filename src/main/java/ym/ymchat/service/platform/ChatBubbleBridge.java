package ym.ymchat.service.platform;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Optional presentation bridge; absence/failure must preserve YmChat's accepted message. */
public final class ChatBubbleBridge {
    private final Plugin owner;
    private Plugin cached;
    private Method decorate;
    private Method canView;
    private Method showHead;
    private boolean broken;

    public ChatBubbleBridge(Plugin owner) { this.owner = owner; }

    public Component decorate(Player source, String channel, Component message) {
        if (!available()) return message;
        try {
            Object result = decorate.invoke(cached, source, channel, message);
            return result instanceof Component component ? component : message;
        } catch (ReflectiveOperationException | LinkageError exception) { failed(exception); return message; }
    }
    public boolean canView(Player viewer) {
        if (!available()) return false;
        try { return Boolean.TRUE.equals(canView.invoke(cached, viewer)); }
        catch (ReflectiveOperationException | LinkageError exception) { failed(exception); return false; }
    }
    public void showHead(Player source, String channel, String permission, Component message, Collection<UUID> viewers) {
        if (!available()) return;
        try { showHead.invoke(cached, source, channel, permission, message, viewers); }
        catch (ReflectiveOperationException | LinkageError exception) { failed(exception); }
    }
    private boolean available() {
        Plugin candidate = owner.getServer().getPluginManager().getPlugin("ChatPao");
        if (candidate == null || !candidate.isEnabled()) return false;
        if (candidate != cached) {
            cached = candidate;
            broken = false;
            try {
                decorate = candidate.getClass().getMethod("decorateAcceptedChat", Player.class, String.class, Component.class);
                canView = candidate.getClass().getMethod("canViewBubbles", Player.class);
                showHead = candidate.getClass().getMethod("showAcceptedHead", Player.class, String.class, String.class,
                    Component.class, Collection.class);
            } catch (ReflectiveOperationException exception) { failed(exception); }
        }
        return !broken;
    }
    private void failed(Throwable exception) {
        if (!broken) owner.getLogger().log(Level.WARNING,
            "ChatPao presentation bridge unavailable; preserving ordinary chat", exception);
        broken = true;
    }
}
