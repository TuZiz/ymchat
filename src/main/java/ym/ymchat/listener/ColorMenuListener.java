package ym.ymchat.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import ym.ymchat.YmChatPlugin;

public final class ColorMenuListener implements Listener {

    private final YmChatPlugin plugin;

    public ColorMenuListener(YmChatPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)
            || !plugin.getColorMenuService().isColorMenu(event.getView().getTopInventory())) {
            return;
        }
        event.setCancelled(true);
        if (event.getRawSlot() >= 0 && event.getRawSlot() < event.getView().getTopInventory().getSize()) {
            plugin.getColorMenuService().handleClick(player, event.getView().getTopInventory(), event.getRawSlot());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (plugin.getColorMenuService().isColorMenu(event.getView().getTopInventory())) {
            event.setCancelled(true);
        }
    }
}
