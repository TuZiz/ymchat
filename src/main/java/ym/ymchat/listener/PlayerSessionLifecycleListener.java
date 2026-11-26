package ym.ymchat.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import ym.ymchat.YmChatPlugin;

public final class PlayerSessionLifecycleListener implements Listener {

    private final YmChatPlugin plugin;

    public PlayerSessionLifecycleListener(YmChatPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.clearPlayerRuntime(event.getPlayer().getUniqueId());
    }
}
