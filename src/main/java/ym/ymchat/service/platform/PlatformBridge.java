package ym.ymchat.service.platform;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import ym.ymchat.YmChatPlugin;
import ym.ymchat.config.chat.TargetMode;
import ym.ymchat.listener.MegaphoneBalanceLifecycleListener;
import ym.ymchat.listener.PlayerColorLifecycleListener;
import ym.ymchat.listener.ShowcasePreviewListener;
import ym.ymchat.listener.SpigotChatListener;
import ym.ymchat.listener.ColorMenuListener;
import ym.ymchat.listener.PlayerSessionLifecycleListener;

import ym.ymchat.service.text.RichText;
import ym.ymchat.service.text.ComponentTextCodec;
import ym.ymchat.service.text.ConsoleChatText;
public final class PlatformBridge {

    private final YmChatPlugin plugin;
    private final boolean folia;

    public PlatformBridge(YmChatPlugin plugin) {
        this.plugin = plugin;
        this.folia = hasClass("io.papermc.paper.threadedregions.RegionizedServer");
    }

    public void registerChatListeners() {
        plugin.getServer().getPluginManager().registerEvents(new SpigotChatListener(plugin), plugin);
        plugin.getServer().getPluginManager().registerEvents(new PlayerColorLifecycleListener(plugin), plugin);
        plugin.getServer().getPluginManager().registerEvents(new MegaphoneBalanceLifecycleListener(plugin), plugin);
        plugin.getServer().getPluginManager().registerEvents(new ShowcasePreviewListener(plugin), plugin);
        plugin.getServer().getPluginManager().registerEvents(new ColorMenuListener(plugin), plugin);
        plugin.getServer().getPluginManager().registerEvents(new PlayerSessionLifecycleListener(plugin), plugin);
        plugin.getLogger().info("YmChat registered chat, player data lifecycle, and showcase preview listeners.");
    }

    public void runGlobal(Runnable task) {
        if (!folia) {
            Bukkit.getScheduler().runTask(plugin, task);
            return;
        }

        try {
            Object scheduler = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
            invokeScheduler(scheduler, "run", plugin, callback(task));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            plugin.getLogger().severe("Failed to schedule Folia global task: " + exception.getMessage());
        }
    }

    public TaskHandle runAsync(Runnable task) {
        if (!folia) {
            var scheduled = Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
            return scheduled::cancel;
        }
        try {
            Object scheduler = Bukkit.class.getMethod("getAsyncScheduler").invoke(null);
            Object scheduled = invokeScheduler(scheduler, "runNow", plugin, callback(task));
            return reflectiveTaskHandle(scheduled);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            plugin.getLogger().severe("Failed to schedule Folia async task: " + exception.getMessage());
            return TaskHandle.noop();
        }
    }

    public TaskHandle runAsyncRepeating(Runnable task, long initialDelayTicks, long periodTicks) {
        long safeInitial = Math.max(1L, initialDelayTicks);
        long safePeriod = Math.max(1L, periodTicks);
        if (!folia) {
            var scheduled = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, task, safeInitial, safePeriod);
            return scheduled::cancel;
        }
        try {
            Object scheduler = Bukkit.class.getMethod("getAsyncScheduler").invoke(null);
            Object scheduled = invokeScheduler(
                scheduler,
                "runAtFixedRate",
                plugin,
                callback(task),
                safeInitial * 50L,
                safePeriod * 50L,
                TimeUnit.MILLISECONDS
            );
            return reflectiveTaskHandle(scheduled);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            plugin.getLogger().severe("Failed to schedule Folia repeating async task: " + exception.getMessage());
            return TaskHandle.noop();
        }
    }

    public void runForPlayer(Player player, Runnable task) {
        if (!folia) {
            Bukkit.getScheduler().runTask(plugin, task);
            return;
        }

        try {
            Object scheduler = player.getClass().getMethod("getScheduler").invoke(player);
            invokeScheduler(scheduler, "run", plugin, callback(task), null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            plugin.getLogger().warning("Failed to schedule Folia player task for " + player.getUniqueId() + ": " + exception.getMessage());
        }
    }

    public void runForPlayerLater(Player player, Runnable task, long delayTicks) {
        long safeDelay = Math.max(1L, delayTicks);
        if (!folia) {
            Bukkit.getScheduler().runTaskLater(plugin, task, safeDelay);
            return;
        }

        try {
            Object scheduler = player.getClass().getMethod("getScheduler").invoke(player);
            invokeScheduler(scheduler, "runDelayed", plugin, callback(task), null, safeDelay);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            plugin.getLogger().warning("Failed to schedule delayed Folia player task for " + player.getUniqueId() + ": " + exception.getMessage());
        }
    }

    public List<Player> snapshotRecipients(TargetMode targetMode, Player sender) {
        List<Player> recipients = new ArrayList<>(targetMode.selectRecipients(sender));
        recipients.removeIf(player -> player == null || !player.isOnline());
        return recipients;
    }

    public void sendMessage(Player player, Component component) {
        if (plugin.getChatConfig() != null && plugin.getChatConfig().forceLegacy()) {
            player.sendMessage(RichText.serializeToSection(component));
            return;
        }
        if (invokeAdventureSend(player, component)) {
            return;
        }
        if (invokeSpigotComponentSend(player, component)) {
            return;
        }
        player.sendMessage(RichText.serializeToSection(component));
    }

    public void sendConsoleMessage(Component component) {
        component = ConsoleChatText.sanitize(component);
        CommandSender console = Bukkit.getConsoleSender();
        if (plugin.getChatConfig() != null && plugin.getChatConfig().forceLegacy()) {
            console.sendMessage(RichText.serializeToSection(component));
            return;
        }
        if (!invokeAdventureSend(console, component)) {
            console.sendMessage(RichText.serializeToSection(component));
        }
    }

    public void sendActionbar(Player player, Component component) {
        try {
            player.getClass().getMethod("sendActionBar", Component.class).invoke(player, component);
            return;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Paper Adventure API is optional; Arclight and Spigot use the bridge below.
        }
        if (invokeSpigotActionbar(player, component)) {
            return;
        }
        invokeLegacyActionbar(player, component);
    }

    private boolean invokeAdventureSend(CommandSender sender, Component component) {
        try {
            sender.getClass().getMethod("sendMessage", Component.class).invoke(sender, component);
            return true;
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    private boolean invokeSpigotComponentSend(Player player, Component component) {
        try {
            Object spigot = player.getClass().getMethod("spigot").invoke(player);
            Class<?> baseComponentArrayClass = Class.forName("[Lnet.md_5.bungee.api.chat.BaseComponent;");
            Class<?> serializerClass = Class.forName("net.md_5.bungee.chat.ComponentSerializer");
            String json = ComponentTextCodec.toJson(component);
            Object baseComponents = serializerClass.getMethod("parse", String.class).invoke(null, json);
            spigot.getClass().getMethod("sendMessage", baseComponentArrayClass).invoke(spigot, baseComponents);
            return true;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return false;
        }
    }

    private boolean hasClass(String className) {
        try {
            Class.forName(className, false, Bukkit.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    private boolean invokeSpigotActionbar(Player player, Component component) {
        try {
            Object spigot = player.getClass().getMethod("spigot").invoke(player);
            Class<?> chatMessageTypeClass = Class.forName("net.md_5.bungee.api.ChatMessageType");
            Class<?> baseComponentArrayClass = Class.forName("[Lnet.md_5.bungee.api.chat.BaseComponent;");
            Class<?> serializerClass = Class.forName("net.md_5.bungee.chat.ComponentSerializer");
            Object actionBar = chatMessageTypeClass.getField("ACTION_BAR").get(null);
            String json = ComponentTextCodec.toJson(component);
            Object baseComponents = serializerClass.getMethod("parse", String.class).invoke(null, json);
            spigot.getClass()
                .getMethod("sendMessage", chatMessageTypeClass, baseComponentArrayClass)
                .invoke(spigot, actionBar, baseComponents);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    private boolean invokeLegacyActionbar(Player player, Component component) {
        try {
            player.getClass()
                .getMethod("sendActionBar", String.class)
                .invoke(player, RichText.serializeToSection(component));
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    private Consumer<Object> callback(Runnable task) {
        return ignored -> task.run();
    }

    private Object invokeScheduler(Object scheduler, String methodName, Object... arguments)
        throws ReflectiveOperationException {
        Method method = findCompatibleMethod(scheduler.getClass(), methodName, arguments.length);
        if (method == null) {
            throw new NoSuchMethodException(methodName + " with " + arguments.length + " parameters");
        }
        return method.invoke(scheduler, arguments);
    }

    private Method findCompatibleMethod(Class<?> schedulerClass, String methodName, int parameterCount) {
        for (Method method : schedulerClass.getMethods()) {
            if (method.getName().equals(methodName) && method.getParameterCount() == parameterCount) {
                return method;
            }
        }
        return null;
    }

    private TaskHandle reflectiveTaskHandle(Object scheduled) {
        if (scheduled == null) {
            return TaskHandle.noop();
        }
        return () -> {
            try {
                scheduled.getClass().getMethod("cancel").invoke(scheduled);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
                plugin.getLogger().warning("Failed to cancel Folia task: " + exception.getMessage());
            }
        };
    }

    @FunctionalInterface
    public interface TaskHandle {

        void cancel();

        static TaskHandle noop() {
            return () -> { };
        }
    }
}
