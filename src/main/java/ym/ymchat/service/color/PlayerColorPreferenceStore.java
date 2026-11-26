package ym.ymchat.service.color;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;
import ym.ymchat.YmChatPlugin;

public final class PlayerColorPreferenceStore implements PlayerColorPreferenceRepository {

    private final File file;
    private final YamlConfiguration configuration;

    public PlayerColorPreferenceStore(YmChatPlugin plugin) {
        this(new File(plugin.getDataFolder(), "player-colors.yml"));
    }

    PlayerColorPreferenceStore(File file) {
        this.file = file;
        this.configuration = YamlConfiguration.loadConfiguration(file);
    }

    @Override
    public synchronized PlayerColorPreference get(UUID playerId, ColorScope scope) {
        ColorScope effectiveScope = scope == null ? ColorScope.CHAT : scope;
        String path = path(playerId, effectiveScope);
        String mode = configuration.getString(path + ".mode", "");
        String value = configuration.getString(path + ".value", "");
        if (mode.isBlank() && effectiveScope == ColorScope.CHAT) {
            String legacyPath = legacyPath(playerId);
            mode = configuration.getString(legacyPath + ".mode", "");
            value = configuration.getString(legacyPath + ".value", "");
        }
        if (mode.isBlank()) {
            return null;
        }
        return new PlayerColorPreference(PlayerColorPreference.Mode.parse(mode), value);
    }

    @Override
    public synchronized void save(UUID playerId, ColorScope scope, PlayerColorPreference preference) {
        ColorScope effectiveScope = scope == null ? ColorScope.CHAT : scope;
        String path = path(playerId, effectiveScope);
        configuration.set(path + ".mode", preference.mode().name().toLowerCase());
        configuration.set(path + ".value", preference.value());
        if (effectiveScope == ColorScope.CHAT) {
            clearLegacyChatPath(playerId);
        }
        flush();
    }

    @Override
    public synchronized void remove(UUID playerId, ColorScope scope) {
        ColorScope effectiveScope = scope == null ? ColorScope.CHAT : scope;
        configuration.set(path(playerId, effectiveScope), null);
        if (effectiveScope == ColorScope.CHAT) {
            clearLegacyChatPath(playerId);
        }
        flush();
    }

    private String legacyPath(UUID playerId) {
        return "players." + playerId;
    }

    private String path(UUID playerId, ColorScope scope) {
        return legacyPath(playerId) + "." + scope.storageKey();
    }

    private void clearLegacyChatPath(UUID playerId) {
        String legacyPath = legacyPath(playerId);
        configuration.set(legacyPath + ".mode", null);
        configuration.set(legacyPath + ".value", null);
    }

    private void flush() {
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IllegalStateException("Failed to create player color data folder: " + parent);
        }
        File temporary = new File(file.getPath() + ".tmp");
        try {
            configuration.save(temporary);
            if (file.isFile()) {
                Files.copy(file.toPath(), new File(file.getPath() + ".bak").toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to save player color preferences", exception);
        } finally {
            if (temporary.isFile() && !temporary.delete()) {
                temporary.deleteOnExit();
            }
        }
    }
}
