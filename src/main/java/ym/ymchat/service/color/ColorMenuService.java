package ym.ymchat.service.color;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ym.ymchat.YmChatPlugin;
import ym.ymchat.command.CommandMessages;
import ym.ymchat.config.color.ColorPreset;
import ym.ymchat.config.color.FixedColorSettings;
import ym.ymchat.service.text.RichText;
import ym.ymchat.service.text.ComponentTextCodec;

public final class ColorMenuService {

    private static final List<String> LEGACY_SHAPE = List.of(
        "#########",
        "#ctb###i#",
        "#vvv###h#",
        "#       #",
        "####x####"
    );
    private static final List<String> PREVIOUS_DEFAULT_SHAPE = List.of(
        "####i####",
        "#vvvvvvv#",
        "#vvvvvvv#",
        "#vvvvvvv#",
        "#vvvvvvv#",
        "p###x###n"
    );
    private static final List<String> NAVIGATION_SHAPE = List.of(
        "c#t#i#b##",
        "#vvvvvvv#",
        "#vvvvvvv#",
        "#vvvvvvv#",
        "#vvvvvvv#",
        "p##oxr##n"
    );
    private static final List<String> DEFAULT_SHAPE = List.of(
        "####i###r",
        "#vvvvvvv#",
        "#vvvvvvv#",
        "#vvvvvvv#",
        "#vvvvvvv#",
        "p##ox###n"
    );
    private static final List<String> PREVIOUS_OWNED_LORE = List.of(
        "",
        " &#7B8496▪ &#B9C0CC当前状态: &#55E690&l已拥有",
        "",
        " &#B9C0CC&n点击立即使用该颜色&r "
    );
    private static final List<String> PREVIOUS_LOCKED_LORE = List.of(
        "",
        " &#7B8496▪ &#B9C0CC当前状态: &#FF6B6B&l未解锁",
        " &#7B8496▪ &#B9C0CC解锁价格: &#FFD166%price% &#FFD166✦ 星辰",
        "",
        " &#B9C0CC&n点击消耗星辰购买&r "
    );
    private static final String PREVIOUS_INFO_NAME = "&#58A6FF&l✦ %scope_name%%view_name% ✦";
    private static final List<String> PREVIOUS_INFO_LORE = List.of(
        " &#7B8496&m━━━━━━━━━━━━━━━━━━━━━",
        " &#7B8496▪ &#B9C0CC商品区域: &#F8FAFC7 × 4",
        " &#7B8496▪ &#B9C0CC当前页数: &#FFD166%page% &#7B8496/ &#F8FAFC%pages%",
        " &#7B8496&m━━━━━━━━━━━━━━━━━━━━━"
    );
    private final YmChatPlugin plugin;
    private final ColorPurchaseService purchases;
    private volatile YamlConfiguration layout = new YamlConfiguration();
    private volatile MenuShape menuShape = MenuShape.defaults();

    public ColorMenuService(YmChatPlugin plugin) {
        this.plugin = plugin;
        this.purchases = new ColorPurchaseService(plugin);
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "gui/color-menu.yml");
        YamlConfiguration loaded = YamlConfiguration.loadConfiguration(file);
        List<String> configuredShape = loaded.getStringList("Shape");
        boolean bundledDefaultShape = isBundledDefaultShape(configuredShape);
        boolean legacyCloseBinding = "close".equalsIgnoreCase(loaded.getString("Key-Bindings.x", ""));
        boolean previousBundledLore = hasPreviousBundledLore(loaded);
        boolean previousBundledInfo = hasPreviousBundledInfo(loaded);
        if (bundledDefaultShape) {
            loaded.set("Shape", DEFAULT_SHAPE);
            loaded.set("Key-Bindings.i", "info");
            loaded.set("Key-Bindings.p", "previous");
            loaded.set("Key-Bindings.n", "next");
            loaded.set("Key-Bindings.r", "reset");
            loaded.set("Key-Bindings.o", "off");
            loaded.set("Key-Bindings.x", "back");
            loaded.set("Key-Bindings.c", null);
            loaded.set("Key-Bindings.t", null);
            loaded.set("Key-Bindings.b", null);
            loaded.set("Buttons.Switch-Scope", null);
            loaded.set("Buttons.Shop", null);
            loaded.set("Buttons.Wardrobe", null);
        }
        if (legacyCloseBinding) {
            loaded.set("Key-Bindings.x", "back");
            loaded.set("Buttons.Close", null);
        }
        if (previousBundledLore) {
            loaded.set("Lore.Owned", null);
            loaded.set("Lore.Locked", null);
        }
        if (previousBundledInfo) {
            loaded.set("Buttons.Info", null);
        }
        boolean needsMigration = !loaded.contains("Shape")
            || !loaded.contains("Key-Bindings")
            || !loaded.contains("Buttons.Previous")
            || !loaded.contains("Buttons.Next")
            || !loaded.contains("Buttons.Info")
            || !loaded.contains("Buttons.Back")
            || !loaded.contains("Buttons.Reset.Feedback")
            || !loaded.contains("Item.Name")
            || !loaded.contains("Labels.Color-Type")
            || bundledDefaultShape
            || legacyCloseBinding
            || previousBundledLore
            || previousBundledInfo;
        try (var stream = plugin.getResource("gui/color-menu.yml")) {
            if (stream != null) {
                YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8)
                );
                loaded.setDefaults(defaults);
                loaded.options().copyDefaults(true);
            }
        } catch (IOException exception) {
            plugin.getLogger().warning("Failed to read default color menu layout: " + exception.getMessage());
        }
        if (needsMigration) {
            try {
                loaded.save(file);
            } catch (IOException exception) {
                plugin.getLogger().warning("Failed to migrate color menu layout: " + exception.getMessage());
            }
        }
        layout = loaded;
        menuShape = MenuShape.parse(layout);
    }

    static boolean isBundledDefaultShape(List<String> shape) {
        return shape.equals(LEGACY_SHAPE)
            || shape.equals(PREVIOUS_DEFAULT_SHAPE)
            || shape.equals(NAVIGATION_SHAPE);
    }

    static boolean hasPreviousBundledLore(YamlConfiguration configuration) {
        return configuration.getStringList("Lore.Owned").equals(PREVIOUS_OWNED_LORE)
            && configuration.getStringList("Lore.Locked").equals(PREVIOUS_LOCKED_LORE);
    }

    static boolean hasPreviousBundledInfo(YamlConfiguration configuration) {
        return PREVIOUS_INFO_NAME.equals(configuration.getString("Buttons.Info.Name"))
            && configuration.getStringList("Buttons.Info.Lore").equals(PREVIOUS_INFO_LORE);
    }

    public boolean isColorMenu(Inventory inventory) {
        return inventory != null && inventory.getHolder() instanceof ColorMenuHolder;
    }

    public void open(Player player, ColorScope scope, View view) {
        open(player, scope, view, 0);
    }

    private void open(Player player, ColorScope scope, View view, int requestedPage) {
        FixedColorSettings settings = settings(scope);
        if (settings == null || !settings.enabled()) {
            return;
        }
        String title = text("Titles." + view.key + "." + scope.storageKey(), view == View.SHOP ? "&#111827Color Shop" : "&#111827Color Wardrobe");
        List<ColorPreset> presets = configuredPresets(settings).stream()
            .filter(preset -> view == View.SHOP || player.hasPermission(preset.permission()))
            .toList();
        List<Integer> contentSlots = menuShape.slots(Action.COLOR);
        int pageSize = Math.max(1, contentSlots.size());
        int totalPages = Math.max(1, (int) Math.ceil(presets.size() / (double) pageSize));
        int page = Math.max(0, Math.min(requestedPage, totalPages - 1));

        ColorMenuHolder holder = new ColorMenuHolder(scope, view, page, totalPages, menuShape.actionsBySlot());
        Inventory inventory = Bukkit.createInventory(holder, menuShape.size(), RichText.toLegacySectionString(title));
        holder.inventory = inventory;
        renderStaticSlots(inventory, holder);

        int start = page * pageSize;
        int end = Math.min(presets.size(), start + pageSize);
        for (int index = start; index < end; index++) {
            ColorPreset preset = presets.get(index);
            boolean owned = player.hasPermission(preset.permission());
            int slot = contentSlots.get(index - start);
            holder.colors.put(slot, preset.id());
            inventory.setItem(slot, colorItem(preset, owned, price(preset), view, scope));
        }
        player.openInventory(inventory);
    }

    public void handleClick(Player player, Inventory inventory, int slot) {
        if (!(inventory.getHolder() instanceof ColorMenuHolder holder)) {
            return;
        }
        Action action = holder.actions.getOrDefault(slot, Action.EMPTY);
        switch (action) {
            case RESET -> {
                plugin.getPlayerColorService().reset(player, holder.scope);
                player.closeInventory();
                sendResetFeedback(player, holder);
                return;
            }
            case OFF -> {
                plugin.getPlayerColorService().setOff(player, holder.scope);
                player.closeInventory();
                return;
            }
            case PREVIOUS -> {
                open(player, holder.scope, holder.view, holder.page - 1);
                return;
            }
            case NEXT -> {
                open(player, holder.scope, holder.view, holder.page + 1);
                return;
            }
            case BACK, CLOSE -> {
                returnToMainMenu(player);
                return;
            }
            case FILL, INFO, EMPTY -> { return; }
            case COLOR -> { }
        }
        String colorId = holder.colors.get(slot);
        if (colorId == null) {
            return;
        }
        FixedColorSettings settings = settings(holder.scope);
        ColorPreset preset = settings.findRgbColor(colorId);
        if (preset == null) {
            return;
        }
        if (player.hasPermission(preset.permission())) {
            plugin.getPlayerColorService().setRgb(player, holder.scope, settings, preset.id());
            player.closeInventory();
            CommandMessages.sendKey(plugin, player, "commands.ymchat.color-menu.selected", "color", preset.display());
            return;
        }
        if (holder.view != View.SHOP) {
            return;
        }
        purchases.purchase(player, preset.permission(), price(preset)).whenComplete((result, throwable) ->
            plugin.getPlatformBridge().runForPlayer(player, () -> finishPurchase(player, holder, preset, result, throwable))
        );
    }

    private void finishPurchase(Player player, ColorMenuHolder holder, ColorPreset preset, ColorPurchaseService.PurchaseResult result, Throwable throwable) {
        if (!player.isOnline()) {
            return;
        }
        if (throwable != null || result == null || result.status() == ColorPurchaseService.Status.FAILED) {
            CommandMessages.sendKey(plugin, player, "commands.ymchat.color-menu.failed");
        } else if (result.status() == ColorPurchaseService.Status.SUCCESS) {
            CommandMessages.sendKey(plugin, player, "commands.ymchat.color-menu.purchased", "color", preset.display(), "balance", String.valueOf(result.balance()));
        } else if (result.status() == ColorPurchaseService.Status.INSUFFICIENT) {
            CommandMessages.sendKey(plugin, player, "commands.ymchat.color-menu.insufficient", "price", String.valueOf(price(preset)), "balance", String.valueOf(result.balance()));
        } else if (result.status() == ColorPurchaseService.Status.UNAVAILABLE) {
            CommandMessages.sendKey(plugin, player, "commands.ymchat.color-menu.unavailable");
        } else if (result.status() == ColorPurchaseService.Status.PENDING) {
            CommandMessages.sendKey(plugin, player, "commands.ymchat.color-menu.pending");
        }
        open(player, holder.scope, holder.view, holder.page);
    }

    private FixedColorSettings settings(ColorScope scope) {
        return scope == ColorScope.NAME ? plugin.getChatConfig().nameColorSettings() : plugin.getChatConfig().colorChatSettings().fixedSettings();
    }

    private int price(ColorPreset preset) {
        return ColorPriceResolver.resolve(layout, preset);
    }

    private void renderStaticSlots(Inventory inventory, ColorMenuHolder holder) {
        for (Map.Entry<Integer, Action> entry : holder.actions.entrySet()) {
            ItemStack item = switch (entry.getValue()) {
                case FILL -> button("Fill", Material.BLACK_STAINED_GLASS_PANE, " ", holder);
                case INFO -> button("Buttons.Info", Material.BOOK, "&#58A6FFMenu Info", holder);
                case PREVIOUS -> button("Buttons.Previous", Material.ARROW, "&#FFD166Previous", holder);
                case NEXT -> button("Buttons.Next", Material.ARROW, "&#FFD166Next", holder);
                case RESET -> button("Buttons.Reset", Material.PAPER, "&#FFD166Reset", holder);
                case OFF -> button("Buttons.Off", Material.BARRIER, "&#FF6B6BDisable", holder);
                case BACK, CLOSE -> button("Buttons.Back", Material.DARK_OAK_DOOR, "&#58A6FFBack to Main Menu", holder);
                case COLOR, EMPTY -> null;
            };
            if (item != null) {
                inventory.setItem(entry.getKey(), item);
            }
        }
    }

    private List<ColorPreset> configuredPresets(FixedColorSettings settings) {
        List<String> configuredIds = layout.getStringList("Color-Ids");
        if (configuredIds.isEmpty()) {
            return settings.rgbColors();
        }
        List<ColorPreset> result = new ArrayList<>();
        for (String id : configuredIds) {
            ColorPreset preset = settings.findRgbColor(id);
            if (preset != null) {
                result.add(preset);
            }
        }
        return List.copyOf(result);
    }

    private ItemStack colorItem(ColorPreset preset, boolean owned, int price, View view, ColorScope scope) {
        Material material = parseMaterial(layout.getString("Materials." + preset.id()), owned ? Material.LIME_DYE : Material.GRAY_DYE);
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(RichText.toLegacySectionString(
            replace(text("Item.Name", "%color%"), preset, price, view, scope)
        ));
        List<String> lore = layout.getStringList(owned ? "Lore.Owned" : "Lore.Locked");
        meta.setLore(lore.stream()
            .map(line -> RichText.toLegacySectionString(replace(line, preset, price, view, scope)))
            .toList());
        if (owned) {
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        item.setItemMeta(meta);
        return item;
    }

    static String displayName(ColorPreset preset) {
        List<String> gradientColors = ColorGradientUtil.normalizeGradientColors(preset.gradientColors());
        if (gradientColors.isEmpty()) {
            return preset.display();
        }
        String plainDisplay = ComponentTextCodec.toPlainText(RichText.deserialize(preset.display()));
        return ColorGradientUtil.applyGradientCodes(plainDisplay, gradientColors);
    }

    private ItemStack button(String path, Material fallbackMaterial, String fallbackName, ColorMenuHolder holder) {
        Material material = parseMaterial(layout.getString(path + ".Material"), fallbackMaterial);
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(RichText.toLegacySectionString(replaceMenuPlaceholders(text(path + ".Name", fallbackName), holder)));
        meta.setLore(layout.getStringList(path + ".Lore").stream()
            .map(line -> RichText.toLegacySectionString(replaceMenuPlaceholders(line, holder)))
            .toList());
        item.setItemMeta(meta);
        return item;
    }

    private String replace(String value, ColorPreset preset, int price, View view, ColorScope scope) {
        String typeKey = colorTypeKey(preset);
        return value.replace("%color%", displayName(preset)).replace("%id%", preset.id())
            .replace("%price%", String.valueOf(price)).replace("%view%", view.key)
            .replace("%scope%", scope.storageKey())
            .replace("%scope_name%", text("Labels.Scope." + scope.storageKey(), scope.storageKey()))
            .replace("%view_name%", text("Labels.View." + view.key, view.key))
            .replace("%color_type%", text("Labels.Color-Type." + typeKey, typeKey));
    }

    static String colorTypeKey(ColorPreset preset) {
        if (preset != null && "rainbow".equalsIgnoreCase(preset.id())) {
            return "rainbow";
        }
        if (preset != null && preset.hasGradient()) {
            return "gradient";
        }
        return preset != null && PlayerColorService.normalizeLegacyCode(preset.value()) != null ? "legacy" : "rgb";
    }

    private String text(String path, String fallback) {
        String value = layout.getString(path);
        return value == null || value.isBlank() ? fallback : value;
    }

    private Material parseMaterial(String raw, Material fallback) {
        Material material = raw == null ? null : Material.matchMaterial(raw);
        return material == null ? fallback : material;
    }

    private String replaceMenuPlaceholders(String value, ColorMenuHolder holder) {
        return value.replace("%page%", String.valueOf(holder.page + 1))
            .replace("%pages%", String.valueOf(holder.totalPages))
            .replace("%scope%", holder.scope.storageKey())
            .replace("%view%", holder.view.key)
            .replace("%scope_name%", text("Labels.Scope." + holder.scope.storageKey(), holder.scope.storageKey()))
            .replace("%view_name%", text("Labels.View." + holder.view.key, holder.view.key))
            .replace("%price_legacy%", String.valueOf(configuredPrice("Price-Tiers.Legacy", 580)))
            .replace("%price_rgb%", String.valueOf(configuredPrice("Price-Tiers.RGB", 780)))
            .replace("%price_gradient%", String.valueOf(configuredPrice("Price-Tiers.Gradient", 980)))
            .replace("%price_rainbow%", String.valueOf(configuredPrice("Prices.rainbow", 1280)));
    }

    private int configuredPrice(String path, int fallback) {
        return Math.max(0, layout.getInt(path, fallback));
    }

    private void sendResetFeedback(Player player, ColorMenuHolder holder) {
        if (!player.isOnline()) {
            return;
        }
        ResetFeedback feedback = resetFeedback(layout, holder.scope, holder.view);
        if (!feedback.title().isBlank() || !feedback.subtitle().isBlank()) {
            player.sendTitle(
                RichText.toLegacySectionString(feedback.title()),
                RichText.toLegacySectionString(feedback.subtitle()),
                feedback.fadeInTicks(),
                feedback.stayTicks(),
                feedback.fadeOutTicks()
            );
        }
        for (String line : feedback.tell()) {
            plugin.getPlatformBridge().sendMessage(player, RichText.deserialize(line));
        }
    }

    static ResetFeedback resetFeedback(YamlConfiguration configuration, ColorScope scope, View view) {
        YamlConfiguration source = configuration == null ? new YamlConfiguration() : configuration;
        ColorScope effectiveScope = scope == null ? ColorScope.CHAT : scope;
        View effectiveView = view == null ? View.SHOP : view;
        String scopeName = source.getString("Labels.Scope." + effectiveScope.storageKey(), effectiveScope.storageKey());
        String viewName = source.getString("Labels.View." + effectiveView.key, effectiveView.key);
        java.util.function.UnaryOperator<String> replace = value -> (value == null ? "" : value)
            .replace("%scope%", effectiveScope.storageKey())
            .replace("%view%", effectiveView.key)
            .replace("%scope_name%", scopeName)
            .replace("%view_name%", viewName);
        String path = "Buttons.Reset.Feedback.";
        return new ResetFeedback(
            replace.apply(source.getString(path + "Title", "")),
            replace.apply(source.getString(path + "Subtitle", "")),
            source.getStringList(path + "Tell").stream().map(replace).toList(),
            Math.max(0, source.getInt(path + "Fade-In-Ticks", 10)),
            Math.max(0, source.getInt(path + "Stay-Ticks", 40)),
            Math.max(0, source.getInt(path + "Fade-Out-Ticks", 10))
        );
    }

    private void returnToMainMenu(Player player) {
        String playerName = player.getName();
        List<String> commands = layout.getStringList("Buttons.Back.Console-Commands").stream()
            .map(command -> resolveConsoleCommand(command, playerName))
            .filter(command -> !command.isBlank())
            .toList();
        player.closeInventory();
        if (commands.isEmpty()) {
            return;
        }
        plugin.getPlatformBridge().runGlobal(() -> {
            if (!plugin.isEnabled()) {
                return;
            }
            Player onlinePlayer = Bukkit.getPlayerExact(playerName);
            if (onlinePlayer == null || !onlinePlayer.isOnline()) {
                return;
            }
            for (String command : commands) {
                try {
                    if (!Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command)) {
                        plugin.getLogger().warning("Return-menu console command was not handled: " + command);
                    }
                } catch (RuntimeException exception) {
                    plugin.getLogger().warning("Failed to run return-menu console command: " + exception.getMessage());
                }
            }
        });
    }

    static String resolveConsoleCommand(String command, String playerName) {
        String resolved = command == null ? "" : command.trim();
        while (resolved.startsWith("/")) {
            resolved = resolved.substring(1).stripLeading();
        }
        String safePlayerName = playerName == null ? "" : playerName;
        return resolved.replace("%player_name%", safePlayerName).replace("%player%", safePlayerName);
    }

    enum Action {
        FILL,
        COLOR,
        INFO,
        PREVIOUS,
        NEXT,
        RESET,
        OFF,
        BACK,
        CLOSE,
        EMPTY;

        static Action parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return EMPTY;
            }
            try {
                return valueOf(raw.trim().replace('-', '_').toUpperCase());
            } catch (IllegalArgumentException ignored) {
                return EMPTY;
            }
        }
    }

    record MenuShape(List<String> rows, Map<Integer, Action> actionsBySlot) {

        static MenuShape defaults() {
            YamlConfiguration configuration = new YamlConfiguration();
            configuration.set("Shape", DEFAULT_SHAPE);
            configuration.set("Key-Bindings.#", "fill");
            configuration.set("Key-Bindings.v", "color");
            configuration.set("Key-Bindings.i", "info");
            configuration.set("Key-Bindings.p", "previous");
            configuration.set("Key-Bindings.n", "next");
            configuration.set("Key-Bindings.r", "reset");
            configuration.set("Key-Bindings.o", "off");
            configuration.set("Key-Bindings.x", "back");
            return parse(configuration);
        }

        static MenuShape parse(YamlConfiguration configuration) {
            List<String> configuredRows = configuration.getStringList("Shape");
            List<String> source = configuredRows.isEmpty() ? DEFAULT_SHAPE : configuredRows.stream().limit(6).toList();
            List<String> rows = source.stream().map(MenuShape::normalizeRow).toList();
            Map<Character, Action> bindings = defaultBindings();
            ConfigurationSection section = configuration.getConfigurationSection("Key-Bindings");
            if (section != null) {
                for (String key : section.getKeys(false)) {
                    if (!key.isEmpty()) {
                        bindings.put(key.charAt(0), Action.parse(section.getString(key)));
                    }
                }
            }
            Map<Integer, Action> actions = new LinkedHashMap<>();
            for (int row = 0; row < rows.size(); row++) {
                for (int column = 0; column < 9; column++) {
                    char token = rows.get(row).charAt(column);
                    actions.put(row * 9 + column, token == ' ' ? Action.EMPTY : bindings.getOrDefault(token, Action.EMPTY));
                }
            }
            if (actions.values().stream().noneMatch(action -> action == Action.COLOR)) {
                return defaults();
            }
            return new MenuShape(List.copyOf(rows), Map.copyOf(actions));
        }

        private static Map<Character, Action> defaultBindings() {
            Map<Character, Action> bindings = new HashMap<>();
            bindings.put('#', Action.FILL);
            bindings.put('v', Action.COLOR);
            bindings.put('i', Action.INFO);
            bindings.put('p', Action.PREVIOUS);
            bindings.put('n', Action.NEXT);
            bindings.put('r', Action.RESET);
            bindings.put('o', Action.OFF);
            bindings.put('x', Action.BACK);
            return bindings;
        }

        private static String normalizeRow(String raw) {
            String value = raw == null ? "" : raw;
            return (value + "         ").substring(0, 9);
        }

        int size() {
            return Math.max(9, rows.size() * 9);
        }

        List<Integer> slots(Action action) {
            return actionsBySlot.entrySet().stream()
                .filter(entry -> entry.getValue() == action)
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
        }
    }

    public enum View {
        SHOP("shop"),
        WARDROBE("wardrobe");

        private final String key;

        View(String key) {
            this.key = key;
        }
    }

    record ResetFeedback(
        String title,
        String subtitle,
        List<String> tell,
        int fadeInTicks,
        int stayTicks,
        int fadeOutTicks
    ) {

        ResetFeedback {
            title = title == null ? "" : title;
            subtitle = subtitle == null ? "" : subtitle;
            tell = tell == null ? List.of() : List.copyOf(tell);
        }
    }

    public static final class ColorMenuHolder implements InventoryHolder {
        private final ColorScope scope;
        private final View view;
        private final int page;
        private final int totalPages;
        private final Map<Integer, Action> actions;
        private final Map<Integer, String> colors = new HashMap<>();
        private Inventory inventory;

        private ColorMenuHolder(ColorScope scope, View view, int page, int totalPages, Map<Integer, Action> actions) {
            this.scope = scope;
            this.view = view;
            this.page = page;
            this.totalPages = totalPages;
            this.actions = actions;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
