package ym.ymchat.service.chat;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ym.ymchat.YmChatPlugin;

/** Stores temporary player mutes independently from chat rendering and filters. */
public final class ChatMuteService {

    private final File file;
    private final Consumer<Runnable> asyncScheduler;
    private final Consumer<String> warningLogger;
    private final Map<UUID, MuteEntry> mutes = new ConcurrentHashMap<>();
    private final AtomicLong version = new AtomicLong();
    private final Object saveLock = new Object();

    public ChatMuteService(YmChatPlugin plugin) {
        this(
            new File(plugin.getDataFolder(), "muted-players.yml"),
            task -> {
                if (plugin.getPlatformBridge() == null) {
                    task.run();
                } else {
                    plugin.getPlatformBridge().runAsync(task);
                }
            },
            plugin.getLogger()::warning
        );
    }

    ChatMuteService(File file) {
        this(file, Runnable::run, message -> { });
    }

    ChatMuteService(File file, Consumer<Runnable> asyncScheduler, Consumer<String> warningLogger) {
        this.file = file;
        this.asyncScheduler = asyncScheduler == null ? Runnable::run : asyncScheduler;
        this.warningLogger = warningLogger == null ? message -> { } : warningLogger;
        load();
    }

    public Optional<MuteEntry> find(UUID playerId) {
        if (playerId == null) {
            return Optional.empty();
        }
        MuteEntry entry = mutes.get(playerId);
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.untilEpochMillis() <= System.currentTimeMillis()) {
            if (mutes.remove(playerId, entry)) {
                scheduleSave();
            }
            return Optional.empty();
        }
        return Optional.of(entry);
    }

    public boolean isMuted(UUID playerId) {
        return find(playerId).isPresent();
    }

    public MuteEntry mute(UUID playerId, String playerName, long durationMillis, String reason, String operator) {
        if (playerId == null || durationMillis <= 0) {
            throw new IllegalArgumentException("Mute duration must be positive");
        }
        long now = System.currentTimeMillis();
        long until;
        try {
            until = Math.addExact(now, durationMillis);
        } catch (ArithmeticException exception) {
            until = Long.MAX_VALUE;
        }
        MuteEntry entry = new MuteEntry(
            playerId,
            playerName == null ? "" : playerName,
            until,
            reason == null ? "" : reason.trim(),
            operator == null ? "" : operator
        );
        mutes.put(playerId, entry);
        version.incrementAndGet();
        scheduleSave();
        return entry;
    }

    public boolean unmute(UUID playerId) {
        if (playerId == null || mutes.remove(playerId) == null) {
            return false;
        }
        version.incrementAndGet();
        scheduleSave();
        return true;
    }

    public Optional<MuteEntry> findByName(String playerName) {
        if (playerName == null || playerName.isBlank()) {
            return Optional.empty();
        }
        String target = playerName.trim();
        return mutes.values().stream()
            .filter(entry -> entry.playerName().equalsIgnoreCase(target))
            .filter(entry -> find(entry.playerId()).isPresent())
            .findFirst();
    }

    public void close() {
        purgeExpired();
        saveSnapshot(version.get(), snapshot());
    }

    public static String formatRemaining(long untilEpochMillis) {
        long seconds = Math.max(1L, (untilEpochMillis - System.currentTimeMillis() + 999L) / 1000L);
        if (seconds % 86400L == 0) {
            return (seconds / 86400L) + "d";
        }
        if (seconds % 3600L == 0) {
            return (seconds / 3600L) + "h";
        }
        if (seconds % 60L == 0) {
            return (seconds / 60L) + "m";
        }
        return seconds + "s";
    }

    private void load() {
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration configuration = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection players = configuration.getConfigurationSection("players");
        if (players == null) {
            return;
        }
        for (String rawId : players.getKeys(false)) {
            try {
                UUID playerId = UUID.fromString(rawId);
                long until = players.getLong(rawId + ".until", 0L);
                if (until <= System.currentTimeMillis()) {
                    continue;
                }
                mutes.put(
                    playerId,
                    new MuteEntry(
                        playerId,
                        players.getString(rawId + ".name", ""),
                        until,
                        players.getString(rawId + ".reason", ""),
                        players.getString(rawId + ".operator", "")
                    )
                );
            } catch (IllegalArgumentException exception) {
                warningLogger.accept("Ignoring invalid mute UUID in " + file.getName() + ": " + rawId);
            }
        }
    }

    private void scheduleSave() {
        long snapshotVersion = version.get();
        List<MuteEntry> snapshot = snapshot();
        asyncScheduler.accept(() -> saveSnapshot(snapshotVersion, snapshot));
    }

    private List<MuteEntry> snapshot() {
        return new ArrayList<>(mutes.values());
    }

    private void purgeExpired() {
        long now = System.currentTimeMillis();
        mutes.entrySet().removeIf(entry -> entry.getValue().untilEpochMillis() <= now);
    }

    private void saveSnapshot(long snapshotVersion, List<MuteEntry> snapshot) {
        if (snapshotVersion != version.get()) {
            return;
        }
        synchronized (saveLock) {
            if (snapshotVersion != version.get()) {
                return;
            }
            YamlConfiguration configuration = new YamlConfiguration();
            for (MuteEntry entry : snapshot) {
                String path = "players." + entry.playerId();
                configuration.set(path + ".name", entry.playerName());
                configuration.set(path + ".until", entry.untilEpochMillis());
                configuration.set(path + ".reason", entry.reason());
                configuration.set(path + ".operator", entry.operator());
            }
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
                warningLogger.accept("Failed to create mute data folder: " + parent);
                return;
            }
            File temporary = new File(file.getPath() + ".tmp");
            try {
                configuration.save(temporary);
                try {
                    Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException exception) {
                warningLogger.accept("Failed to save mute data: " + exception.getMessage());
            } finally {
                if (temporary.isFile() && !temporary.delete()) {
                    temporary.deleteOnExit();
                }
            }
        }
    }

    public record MuteEntry(UUID playerId, String playerName, long untilEpochMillis, String reason, String operator) {
    }
}
