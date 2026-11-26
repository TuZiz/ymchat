package ym.ymchat.service.color;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.node.Node;
import org.bukkit.entity.Player;
import ym.ymchat.YmChatPlugin;

public final class ColorPurchaseService {

    private final YmChatPlugin plugin;
    private final PlayerPointsBridge points;
    private final ConcurrentMap<UUID, Boolean> pending = new ConcurrentHashMap<>();

    public ColorPurchaseService(YmChatPlugin plugin) {
        this.plugin = plugin;
        this.points = new PlayerPointsBridge(plugin);
    }

    public CompletableFuture<PurchaseResult> purchase(Player player, String permission, int price) {
        if (player == null || permission == null || permission.isBlank()) {
            return CompletableFuture.completedFuture(PurchaseResult.failed());
        }
        if (player.hasPermission(permission)) {
            return CompletableFuture.completedFuture(PurchaseResult.owned());
        }
        UUID playerId = player.getUniqueId();
        if (pending.putIfAbsent(playerId, Boolean.TRUE) != null) {
            return CompletableFuture.completedFuture(PurchaseResult.pending());
        }

        int safePrice = Math.max(0, price);
        try {
            LuckPerms luckPerms = plugin.getServer().getServicesManager().load(LuckPerms.class);
            if (!points.available() || luckPerms == null) {
                pending.remove(playerId);
                return CompletableFuture.completedFuture(PurchaseResult.unavailable());
            }
            int balance = points.balance(playerId);
            if (balance < safePrice || !points.take(playerId, safePrice)) {
                pending.remove(playerId);
                return CompletableFuture.completedFuture(PurchaseResult.insufficient(balance));
            }

            CompletableFuture<PurchaseResult> result = new CompletableFuture<>();
            luckPerms.getUserManager().modifyUser(playerId, user ->
                user.data().add(Node.builder(permission).value(true).build())
            ).whenComplete((ignored, throwable) -> {
                pending.remove(playerId);
                if (throwable == null) {
                    result.complete(PurchaseResult.success(Math.max(0, balance - safePrice)));
                    return;
                }
                plugin.getLogger().warning("Failed to grant color permission " + permission + " to " + playerId + ": " + throwable.getMessage());
                plugin.getPlatformBridge().runGlobal(() -> {
                    try {
                        if (!points.give(playerId, safePrice)) {
                            plugin.getLogger().severe("PlayerPoints refund was rejected for " + playerId + " amount=" + safePrice);
                        }
                    } catch (ReflectiveOperationException refundFailure) {
                        plugin.getLogger().severe("Failed to refund PlayerPoints for " + playerId + ": " + refundFailure.getMessage());
                    }
                    result.complete(PurchaseResult.failed());
                });
            });
            return result;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            pending.remove(playerId);
            plugin.getLogger().warning("Failed to start color purchase for " + playerId + ": " + exception.getMessage());
            return CompletableFuture.completedFuture(PurchaseResult.unavailable());
        }
    }

    public record PurchaseResult(Status status, int balance) {

        static PurchaseResult success(int balance) { return new PurchaseResult(Status.SUCCESS, balance); }
        static PurchaseResult insufficient(int balance) { return new PurchaseResult(Status.INSUFFICIENT, balance); }
        static PurchaseResult owned() { return new PurchaseResult(Status.OWNED, -1); }
        static PurchaseResult pending() { return new PurchaseResult(Status.PENDING, -1); }
        static PurchaseResult unavailable() { return new PurchaseResult(Status.UNAVAILABLE, -1); }
        static PurchaseResult failed() { return new PurchaseResult(Status.FAILED, -1); }
    }

    public enum Status {
        SUCCESS,
        INSUFFICIENT,
        OWNED,
        PENDING,
        UNAVAILABLE,
        FAILED
    }
}
