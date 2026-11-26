package ym.ymchat.service.platform;

import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import ym.ymchat.YmChatPlugin;
import ym.ymchat.service.color.PlayerNameColorSnapshotService;
import ym.ymchat.service.text.PlaceholderResolver;
public final class DependencyBridge {

    private final YmChatPlugin plugin;
    private Runnable placeholderUnregister = () -> { };

    public DependencyBridge(YmChatPlugin plugin) {
        this.plugin = plugin;
    }

    public void refresh() {
        PluginManager pluginManager = plugin.getServer().getPluginManager();
        plugin.getLogger().info("YmChat hooks: PlaceholderAPI=" + pluginManager.isPluginEnabled("PlaceholderAPI")
            + ", LuckPerms=" + pluginManager.isPluginEnabled("LuckPerms")
            + ", PlayerPoints=" + pluginManager.isPluginEnabled("PlayerPoints"));
    }

    public void registerColoredNamePlaceholder(PlayerNameColorSnapshotService coloredNames) {
        PluginManager pluginManager = plugin.getServer().getPluginManager();
        if (!pluginManager.isPluginEnabled("PlaceholderAPI")) {
            return;
        }
        try {
            String author = String.join(", ", plugin.getDescription().getAuthors());
            YmChatPlaceholderExpansion expansion = new YmChatPlaceholderExpansion(
                coloredNames,
                author,
                plugin.getDescription().getVersion()
            );
            if (!expansion.register()) {
                plugin.getLogger().warning("Failed to register PlaceholderAPI expansion: ymchat");
                return;
            }
            placeholderUnregister = expansion::unregister;
            plugin.getLogger().info("YmChat PlaceholderAPI expansion registered: %ymchat_colored_name%");
        } catch (RuntimeException | LinkageError exception) {
            plugin.getLogger().warning("Failed to register YmChat PlaceholderAPI expansion: " + exception.getMessage());
        }
    }

    public void close() {
        try {
            placeholderUnregister.run();
        } catch (RuntimeException | LinkageError exception) {
            plugin.getLogger().warning("Failed to unregister YmChat PlaceholderAPI expansion: " + exception.getMessage());
        } finally {
            placeholderUnregister = () -> { };
        }
    }

    public String resolvePlaceholders(Player player, String input) {
        return PlaceholderResolver.resolve(player, input);
    }
}
