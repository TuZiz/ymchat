package ym.ymchat.service.chat;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;
import ym.ymchat.config.chat.AntiSpamSettings;

public final class AntiSpamService {

    private final Map<StateKey, SpamState> states = new ConcurrentHashMap<>();

    public CheckResult check(Player player, String rawMessage, AntiSpamSettings settings) {
        return check(player, rawMessage, settings, "public");
    }

    public CheckResult check(Player player, String rawMessage, AntiSpamSettings settings, String scope) {
        return check(player.getUniqueId(), player.hasPermission(settings.bypassPermission()), rawMessage, settings, scope);
    }

    CheckResult check(UUID playerId, boolean bypass, String rawMessage, AntiSpamSettings settings) {
        return check(playerId, bypass, rawMessage, settings, "public");
    }

    CheckResult check(UUID playerId, boolean bypass, String rawMessage, AntiSpamSettings settings, String scope) {
        if (!settings.enabled() || bypass) {
            return CheckResult.pass();
        }

        String message = rawMessage == null ? "" : rawMessage.trim();
        if (settings.maxLength() > 0 && message.length() > settings.maxLength()) {
            return CheckResult.blocked(settings.tooLongMessage(), "max-length");
        }

        long now = System.currentTimeMillis();
        StateKey key = new StateKey(playerId, scope == null ? "public" : scope);
        SpamState previous = states.get(key);
        if (previous != null) {
            if (settings.blockDuplicate()
                && settings.duplicateWindowMillis() > 0
                && now - previous.lastMessageAt() < settings.duplicateWindowMillis()
                && previous.normalizedMessage().equals(normalize(message))) {
                return CheckResult.blocked(settings.duplicateMessage(), "duplicate");
            }
            if (settings.cooldownMillis() > 0 && now - previous.lastMessageAt() < settings.cooldownMillis()) {
                return CheckResult.blocked(settings.tooFastMessage(), "cooldown");
            }
        }

        states.put(key, new SpamState(now, normalize(message)));
        return CheckResult.pass();
    }

    public void clear(UUID playerId) {
        states.keySet().removeIf(key -> key.playerId().equals(playerId));
    }

    private String normalize(String message) {
        return message.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private record SpamState(long lastMessageAt, String normalizedMessage) {
    }

    private record StateKey(UUID playerId, String scope) {
    }

    public record CheckResult(boolean allowed, String message, String reason) {

        public static CheckResult pass() {
            return new CheckResult(true, null, "allowed");
        }

        public static CheckResult blocked(String message, String reason) {
            return new CheckResult(false, message, reason);
        }
    }
}
