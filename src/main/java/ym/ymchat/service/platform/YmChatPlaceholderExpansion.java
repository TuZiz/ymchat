package ym.ymchat.service.platform;

import java.util.Objects;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ym.ymchat.service.color.PlayerNameColorSnapshotService;

public final class YmChatPlaceholderExpansion extends PlaceholderExpansion {

    private static final String COLORED_NAME = "colored_name";

    private final PlayerNameColorSnapshotService coloredNames;
    private final String author;
    private final String version;

    public YmChatPlaceholderExpansion(PlayerNameColorSnapshotService coloredNames, String author, String version) {
        this.coloredNames = Objects.requireNonNull(coloredNames, "coloredNames");
        this.author = author == null || author.isBlank() ? "YmChat" : author;
        this.version = version == null || version.isBlank() ? "unknown" : version;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "ymchat";
    }

    @Override
    public @NotNull String getAuthor() {
        return author;
    }

    @Override
    public @NotNull String getVersion() {
        return version;
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (!COLORED_NAME.equalsIgnoreCase(params)) {
            return null;
        }
        if (player == null) {
            return "";
        }
        return coloredNames.resolve(player.getUniqueId(), player.getName());
    }
}
