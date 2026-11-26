package ym.ymchat.service.color;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerNameColorSnapshotService {

    private static final String NAME_TEMPLATE = "{name_color}%s{name_reset}";

    private final Map<UUID, String> coloredNames = new ConcurrentHashMap<>();

    public void update(UUID playerId, String playerName, PlayerColorService.ResolvedColor resolvedColor) {
        if (playerId == null) {
            return;
        }
        String safeName = playerName == null ? "" : playerName;
        String coloredName = ColorGradientUtil.applyNameColorTokens(
            NAME_TEMPLATE.formatted(safeName),
            resolvedColor,
            PlayerColorService.DEFAULT_NAME_COLOR
        );
        coloredNames.put(playerId, coloredName == null ? safeName : coloredName);
    }

    public String resolve(UUID playerId, String fallbackName) {
        String fallback = fallbackName == null ? "" : fallbackName;
        if (playerId == null) {
            return fallback;
        }
        return coloredNames.getOrDefault(playerId, fallback);
    }

    public void clear(UUID playerId) {
        if (playerId != null) {
            coloredNames.remove(playerId);
        }
    }

    public void clear() {
        coloredNames.clear();
    }
}
