package ym.ymchat.service.color;

import java.util.LinkedHashSet;
import java.util.Set;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import ym.ymchat.config.ChatPluginConfig;
import ym.ymchat.config.color.ColorChatSettings;
import ym.ymchat.config.color.ColorPreset;
import ym.ymchat.config.color.FixedColorSettings;

public final class ColorPermissionRegistrar {

    private final PluginManager pluginManager;
    private final Set<String> registeredPermissions = new LinkedHashSet<>();

    public ColorPermissionRegistrar(PluginManager pluginManager) {
        this.pluginManager = pluginManager;
    }

    public void sync(ChatPluginConfig config) {
        unregister();
        if (config == null) {
            return;
        }

        for (String permission : collectColorPermissions(config)) {
            register(permission);
        }
    }

    public void unregister() {
        for (String permission : registeredPermissions) {
            pluginManager.removePermission(permission);
        }
        registeredPermissions.clear();
    }

    static Set<String> collectColorPermissions(ChatPluginConfig config) {
        if (config == null) {
            return Set.of();
        }
        return collectColorPermissions(config.colorChatSettings(), config.nameColorSettings());
    }

    static Set<String> collectColorPermissions(ColorChatSettings chatSettings, FixedColorSettings nameSettings) {
        Set<String> permissions = new LinkedHashSet<>();
        if (chatSettings != null) {
            collectFixedColorPermissions(chatSettings.fixedSettings(), permissions);
        }
        collectFixedColorPermissions(nameSettings, permissions);
        return permissions;
    }

    private static void collectFixedColorPermissions(FixedColorSettings settings, Set<String> permissions) {
        if (settings == null || !settings.enabled()) {
            return;
        }
        for (ColorPreset color : settings.rgbColors()) {
            if (color == null || color.permission() == null || color.permission().isBlank()) {
                continue;
            }
            permissions.add(color.permission().trim());
        }
    }

    private void register(String permission) {
        if (pluginManager.getPermission(permission) != null) {
            return;
        }
        pluginManager.addPermission(new Permission(permission, PermissionDefault.OP));
        registeredPermissions.add(permission);
    }
}
