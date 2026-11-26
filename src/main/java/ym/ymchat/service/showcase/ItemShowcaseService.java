package ym.ymchat.service.showcase;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ym.ymchat.config.showcase.ItemShowcaseSettings;

import ym.ymchat.service.text.RichText;
import java.util.Locale;
public final class ItemShowcaseService {

    private final SnapshotGateway snapshotGateway;
    private final Map<UUID, Map<ShowcaseType, Long>> lastShowcaseAt = new ConcurrentHashMap<>();

    public ItemShowcaseService() {
        this(SnapshotGateway.noop());
    }

    public ItemShowcaseService(SnapshotGateway snapshotGateway) {
        this.snapshotGateway = snapshotGateway == null ? SnapshotGateway.noop() : snapshotGateway;
    }

    public PreparedShowcase prepare(Player player, String visiblePlainText, ItemShowcaseSettings settings) {
        return prepare(ShowcaseSource.of(player), visiblePlainText, settings, System.currentTimeMillis());
    }

    public PreparedShowcase prepare(
        ShowcaseSource source,
        String visiblePlainText,
        ItemShowcaseSettings settings,
        long now
    ) {
        ItemShowcaseSettings effectiveSettings = settings == null ? ItemShowcaseSettings.defaults() : settings;
        String message = visiblePlainText == null ? "" : visiblePlainText;
        if (!effectiveSettings.enabled()) {
            return PreparedShowcase.none();
        }

        List<RequestedToken> requestedTokens = collectRequestedTokens(message, effectiveSettings);
        if (requestedTokens.isEmpty()) {
            return PreparedShowcase.none();
        }

        List<ShowcaseReplacement> replacements = new ArrayList<>();
        for (RequestedToken requestedToken : requestedTokens) {
            PreparedReplacement preparedReplacement = switch (requestedToken.type()) {
                case ITEM -> prepareItem(source, effectiveSettings.item(), requestedToken, now);
                case INVENTORY -> prepareInventory(source, effectiveSettings.inventory(), requestedToken, now);
                case ENDER_CHEST -> prepareEnderChest(source, effectiveSettings.enderChest(), requestedToken, now);
                case POSITION -> preparePosition(source, effectiveSettings.position(), requestedToken, now);
            };
            if (preparedReplacement.blockedMessage() != null) {
                return PreparedShowcase.blocked(preparedReplacement.blockedMessage());
            }
            if (preparedReplacement.replacement() != null) {
                replacements.add(preparedReplacement.replacement());
            }
        }
        return replacements.isEmpty() ? PreparedShowcase.none() : PreparedShowcase.ready(replacements);
    }

    public Component apply(Component component, PreparedShowcase showcase) {
        if (component == null || showcase == null || !showcase.ready()) {
            return component == null ? Component.empty() : component;
        }
        Component result = component;
        for (ShowcaseReplacement replacement : showcase.replacements()) {
            result = replaceAcrossTextComponents(result, replacement);
        }
        return result;
    }

    private Component replaceAcrossTextComponents(Component component, ShowcaseReplacement replacement) {
        StringBuilder visibleText = new StringBuilder();
        List<TextNode> textNodes = new ArrayList<>();
        collectTextNodes(component, visibleText, textNodes);

        Matcher matcher = replacement.tokenPattern().matcher(visibleText);
        List<TextMatch> matches = new ArrayList<>();
        while (matcher.find() && matches.size() < replacement.maxReplacements()) {
            if (matcher.end() > matcher.start()) {
                matches.add(new TextMatch(matcher.start(), matcher.end()));
            }
        }
        if (matches.isEmpty()) {
            return component;
        }

        Map<TextComponent, TextNode> nodesByComponent = new IdentityHashMap<>();
        for (TextNode textNode : textNodes) {
            nodesByComponent.put(textNode.component(), textNode);
        }
        return rewriteTextNodes(component, nodesByComponent, matches, replacement.replacement());
    }

    private void collectTextNodes(Component component, StringBuilder visibleText, List<TextNode> textNodes) {
        if (component instanceof TextComponent textComponent && !textComponent.content().isEmpty()) {
            int start = visibleText.length();
            visibleText.append(textComponent.content());
            textNodes.add(new TextNode(textComponent, start, visibleText.length()));
        }
        for (Component child : component.children()) {
            collectTextNodes(child, visibleText, textNodes);
        }
    }

    private Component rewriteTextNodes(
        Component component,
        Map<TextComponent, TextNode> nodesByComponent,
        List<TextMatch> matches,
        Component replacement
    ) {
        List<Component> rewrittenChildren = new ArrayList<>(component.children().size());
        for (Component child : component.children()) {
            rewrittenChildren.add(rewriteTextNodes(child, nodesByComponent, matches, replacement));
        }

        Component rewritten = component.children(rewrittenChildren);
        if (!(component instanceof TextComponent originalText)) {
            return rewritten;
        }
        TextNode textNode = nodesByComponent.get(originalText);
        if (textNode == null || !overlapsAny(textNode, matches)) {
            return rewritten;
        }

        List<Component> rebuiltChildren = rebuildTextContent(textNode, matches, replacement);
        rebuiltChildren.addAll(rewrittenChildren);
        return ((TextComponent) rewritten).content("").children(rebuiltChildren);
    }

    private boolean overlapsAny(TextNode textNode, List<TextMatch> matches) {
        for (TextMatch match : matches) {
            if (match.end() > textNode.start() && match.start() < textNode.end()) {
                return true;
            }
        }
        return false;
    }

    private List<Component> rebuildTextContent(TextNode textNode, List<TextMatch> matches, Component replacement) {
        List<Component> rebuilt = new ArrayList<>();
        String text = textNode.component().content();
        int cursor = 0;

        for (TextMatch match : matches) {
            if (match.end() <= textNode.start()) {
                continue;
            }
            if (match.start() >= textNode.end()) {
                break;
            }

            int localStart = Math.max(0, match.start() - textNode.start());
            int localEnd = Math.min(text.length(), match.end() - textNode.start());
            if (localStart > cursor) {
                rebuilt.add(Component.text(text.substring(cursor, localStart)));
            }
            if (match.start() >= textNode.start() && match.start() < textNode.end()) {
                rebuilt.add(replacement);
            }
            cursor = Math.max(cursor, localEnd);
        }

        if (cursor < text.length()) {
            rebuilt.add(Component.text(text.substring(cursor)));
        }
        return rebuilt;
    }

    public void markUsed(Player player, PreparedShowcase showcase) {
        if (player == null || showcase == null || !showcase.ready()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (ShowcaseReplacement replacement : showcase.replacements()) {
            markUsed(player.getUniqueId(), replacement.type(), now);
        }
    }

    public void markUsed(UUID playerId, long now) {
        markUsed(playerId, ShowcaseType.ITEM, now);
    }

    public void markUsed(UUID playerId, ShowcaseType showcaseType, long now) {
        lastShowcaseAt.computeIfAbsent(playerId, ignored -> new ConcurrentHashMap<>())
            .put(showcaseType, now);
    }

    public Component buildDisplayComponent(ItemStack itemStack, ItemShowcaseSettings settings) {
        ItemShowcaseSettings effectiveSettings = settings == null ? ItemShowcaseSettings.defaults() : settings;
        return buildItemComponent(itemStack, effectiveSettings.itemText());
    }

    public boolean containsAnyToken(String message, List<String> tokens) {
        if (message == null || message.isEmpty()) {
            return false;
        }
        List<String> effectiveTokens = tokens == null || tokens.isEmpty()
            ? ItemShowcaseSettings.defaults().tokens()
            : tokens;
        for (String token : effectiveTokens) {
            if (token != null && !token.isBlank() && message.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private PreparedReplacement prepareItem(
        ShowcaseSource source,
        ItemShowcaseSettings.ItemSection section,
        RequestedToken requestedToken,
        long now
    ) {
        if (!section.enabled()) {
            return PreparedReplacement.skip();
        }
        String blocked = validateAccess(source, requestedToken.type(), section.permission(), section.bypassCooldownPermission(), section.cooldownMillis(), section.noPermissionMessage(), section.cooldownMessage(), now);
        if (blocked != null) {
            return PreparedReplacement.blocked(blocked);
        }

        ItemStack itemStack = ShowcaseSnapshotCodec.cloneItem(source.mainHand());
        if (isEmpty(itemStack)) {
            return PreparedReplacement.blocked(section.emptyMessage());
        }

        String snapshotId = snapshotGateway.createItemSnapshot(source, now);
        return PreparedReplacement.ready(new ShowcaseReplacement(
            requestedToken.type(),
            requestedToken.tokenPattern(),
            withSnapshotCommand(buildItemComponent(itemStack, section.text()), snapshotId, "item"),
            section.maxPerMessage()
        ));
    }

    private PreparedReplacement prepareInventory(
        ShowcaseSource source,
        ItemShowcaseSettings.SnapshotSection section,
        RequestedToken requestedToken,
        long now
    ) {
        if (!section.enabled()) {
            return PreparedReplacement.skip();
        }
        String blocked = validateAccess(source, requestedToken.type(), section.permission(), section.bypassCooldownPermission(), section.cooldownMillis(), section.noPermissionMessage(), section.cooldownMessage(), now);
        if (blocked != null) {
            return PreparedReplacement.blocked(blocked);
        }

        ItemStack[] storage = ShowcaseSnapshotCodec.cloneArray(source.storageContents());
        ItemStack[] armor = ShowcaseSnapshotCodec.cloneArray(source.armorContents());
        ItemStack offHand = ShowcaseSnapshotCodec.cloneItem(source.offHand());
        if (isAllEmpty(storage) && isAllEmpty(armor) && isEmpty(offHand)) {
            return PreparedReplacement.blocked(section.emptyMessage());
        }

        String snapshotId = snapshotGateway.createInventorySnapshot(source, now);
        return PreparedReplacement.ready(new ShowcaseReplacement(
            requestedToken.type(),
            requestedToken.tokenPattern(),
            buildSnapshotComponent(source, section.text(), section.hover(), snapshotId, "inventory"),
            section.maxPerMessage()
        ));
    }

    private PreparedReplacement prepareEnderChest(
        ShowcaseSource source,
        ItemShowcaseSettings.SnapshotSection section,
        RequestedToken requestedToken,
        long now
    ) {
        if (!section.enabled()) {
            return PreparedReplacement.skip();
        }
        String blocked = validateAccess(source, requestedToken.type(), section.permission(), section.bypassCooldownPermission(), section.cooldownMillis(), section.noPermissionMessage(), section.cooldownMessage(), now);
        if (blocked != null) {
            return PreparedReplacement.blocked(blocked);
        }

        ItemStack[] contents = ShowcaseSnapshotCodec.cloneArray(source.enderChestContents());
        if (isAllEmpty(contents)) {
            return PreparedReplacement.blocked(section.emptyMessage());
        }

        String snapshotId = snapshotGateway.createEnderChestSnapshot(source, now);
        return PreparedReplacement.ready(new ShowcaseReplacement(
            requestedToken.type(),
            requestedToken.tokenPattern(),
            buildSnapshotComponent(source, section.text(), section.hover(), snapshotId, "ender-chest"),
            section.maxPerMessage()
        ));
    }

    private PreparedReplacement preparePosition(
        ShowcaseSource source,
        ItemShowcaseSettings.PositionSection section,
        RequestedToken requestedToken,
        long now
    ) {
        if (!section.enabled()) {
            return PreparedReplacement.skip();
        }
        String blocked = validateAccess(source, requestedToken.type(), section.permission(), section.bypassCooldownPermission(), section.cooldownMillis(), section.noPermissionMessage(), section.cooldownMessage(), now);
        if (blocked != null) {
            return PreparedReplacement.blocked(blocked);
        }

        Component component = RichText.applyClick(
            RichText.applyHover(RichText.deserialize(applyPlaceholders(section.text(), source)), buildHover(section.hover(), source)),
            ClickEvent.copyToClipboard(applyPlaceholders(section.copyText(), source))
        );
        return PreparedReplacement.ready(new ShowcaseReplacement(
            requestedToken.type(),
            requestedToken.tokenPattern(),
            component,
            section.maxPerMessage()
        ));
    }

    private Component buildSnapshotComponent(
        ShowcaseSource source,
        String text,
        List<String> hoverLines,
        String snapshotId,
        String snapshotType
    ) {
        Component base = RichText.deserialize(applyPlaceholders(text, source));
        if (hoverLines != null && !hoverLines.isEmpty()) {
            base = RichText.applyHover(base, buildHover(hoverLines, source));
        }
        return withSnapshotCommand(base, snapshotId, snapshotType);
    }

    private Component withSnapshotCommand(Component component, String snapshotId, String snapshotType) {
        if (snapshotId == null || snapshotId.isBlank()) {
            return component;
        }
        return RichText.applyClick(component, ClickEvent.runCommand("/ymchat showcase open " + snapshotType + " " + snapshotId));
    }

    private Component buildHover(List<String> hoverLines, ShowcaseSource source) {
        TextComponent.Builder builder = Component.text();
        for (int index = 0; index < hoverLines.size(); index++) {
            if (index > 0) {
                builder.append(Component.newline());
            }
            builder.append(RichText.deserialize(applyPlaceholders(hoverLines.get(index), source)));
        }
        return builder.build();
    }

    private String applyPlaceholders(String input, ShowcaseSource source) {
        String value = input == null ? "" : input;
        return value
            .replace("%player_name%", source.playerName())
            .replace("%world%", source.worldName())
            .replace("%x%", String.valueOf(source.blockX()))
            .replace("%y%", String.valueOf(source.blockY()))
            .replace("%z%", String.valueOf(source.blockZ()));
    }

    private String validateAccess(
        ShowcaseSource source,
        ShowcaseType showcaseType,
        String permission,
        String bypassPermission,
        long cooldownMillis,
        String noPermissionMessage,
        String cooldownMessage,
        long now
    ) {
        if (!hasPermission(source, permission)) {
            return noPermissionMessage;
        }
        if (!hasPermission(source, bypassPermission)) {
            long remainingMillis = remainingCooldown(source.playerId(), showcaseType, cooldownMillis, now);
            if (remainingMillis > 0L) {
                return formatCooldownMessage(cooldownMessage, remainingMillis);
            }
        }
        return null;
    }

    private List<RequestedToken> collectRequestedTokens(String message, ItemShowcaseSettings settings) {
        List<RequestedToken> requested = new ArrayList<>();
        collectRequestedToken(requested, message, ShowcaseType.ITEM, settings.item().tokens());
        collectRequestedToken(requested, message, ShowcaseType.INVENTORY, settings.inventory().tokens());
        collectRequestedToken(requested, message, ShowcaseType.ENDER_CHEST, settings.enderChest().tokens());
        collectRequestedToken(requested, message, ShowcaseType.POSITION, settings.position().tokens());
        requested.sort(Comparator.comparingInt(RequestedToken::firstIndex));
        return requested;
    }

    private void collectRequestedToken(List<RequestedToken> requested, String message, ShowcaseType type, List<String> tokens) {
        int firstIndex = firstTokenIndex(message, tokens);
        if (firstIndex >= 0) {
            requested.add(new RequestedToken(type, firstIndex, buildTokenPattern(tokens)));
        }
    }

    private int firstTokenIndex(String message, List<String> tokens) {
        int firstIndex = -1;
        if (message == null || tokens == null) {
            return firstIndex;
        }
        for (String token : tokens) {
            if (token == null || token.isBlank()) {
                continue;
            }
            int index = message.indexOf(token);
            if (index >= 0 && (firstIndex < 0 || index < firstIndex)) {
                firstIndex = index;
            }
        }
        return firstIndex;
    }

    private Component buildLabelComponent(ItemStack itemStack, String template) {
        String normalizedTemplate = (template == null || template.isBlank()
            ? ItemShowcaseSettings.defaults().itemText()
            : template).replace("{amount}", String.valueOf(Math.max(1, itemStack.getAmount())));
        Component itemName = displayName(itemStack);
        if (!normalizedTemplate.contains("{item_name}")) {
            return RichText.deserialize(normalizedTemplate);
        }

        TextComponent.Builder builder = Component.text();
        int cursor = 0;
        while (cursor < normalizedTemplate.length()) {
            int tokenIndex = normalizedTemplate.indexOf("{item_name}", cursor);
            if (tokenIndex < 0) {
                builder.append(RichText.deserialize(normalizedTemplate.substring(cursor)));
                break;
            }
            if (tokenIndex > cursor) {
                builder.append(RichText.deserialize(normalizedTemplate.substring(cursor, tokenIndex)));
            }
            builder.append(itemName);
            cursor = tokenIndex + "{item_name}".length();
        }
        return builder.build();
    }

    private Component buildItemComponent(ItemStack itemStack, String template) {
        ItemStack snapshot = itemStack == null ? new ItemStack(Material.AIR) : itemStack.clone();
        Component label = buildLabelComponent(snapshot, template);
        try {
            Object result = snapshot.getClass()
                .getMethod("asHoverEvent", UnaryOperator.class)
                .invoke(snapshot, UnaryOperator.identity());
            if (result instanceof HoverEvent<?> hoverEvent) {
                return RichText.applyHoverEvent(label, hoverEvent);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return label;
        }
        return label;
    }

    private Component displayName(ItemStack itemStack) {
        try {
            Object result = itemStack.getClass().getMethod("displayName").invoke(itemStack);
            if (result instanceof Component component) {
                return component;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Paper exposes the Adventure display name directly; Spigot-compatible servers may not.
        }

        ItemMeta itemMeta = null;
        try {
            itemMeta = itemStack.getItemMeta();
        } catch (RuntimeException | LinkageError ignored) {
            // A minimal Bukkit API test environment may not have an ItemFactory.
        }
        if (itemMeta != null && itemMeta.hasDisplayName()) {
            return RichText.deserialize(itemMeta.getDisplayName());
        }

        try {
            Object result = itemStack.getClass().getMethod("translationKey").invoke(itemStack);
            if (result instanceof String translationKey && !translationKey.isBlank()) {
                return Component.translatable(translationKey);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Fall back to a stable material name on Bukkit/Spigot implementations.
        }
        return Component.text(humanReadableMaterialName(itemStack.getType()));
    }

    private String humanReadableMaterialName(Material material) {
        return material == null ? "Item" : material.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private boolean isEmpty(ItemStack itemStack) {
        return itemStack == null
            || itemStack.getType() == Material.AIR
            || itemStack.getAmount() <= 0;
    }

    private boolean isAllEmpty(ItemStack[] contents) {
        if (contents == null || contents.length == 0) {
            return true;
        }
        for (ItemStack itemStack : contents) {
            if (!isEmpty(itemStack)) {
                return false;
            }
        }
        return true;
    }

    private boolean hasPermission(ShowcaseSource source, String permission) {
        return permission == null || permission.isBlank() || source.hasPermission(permission);
    }

    private long remainingCooldown(UUID playerId, ShowcaseType showcaseType, long cooldownMillis, long now) {
        if (cooldownMillis <= 0L) {
            return 0L;
        }
        Long lastUsed = lastShowcaseAt
            .getOrDefault(playerId, Map.of())
            .get(showcaseType);
        if (lastUsed == null) {
            return 0L;
        }
        return Math.max(0L, cooldownMillis - (now - lastUsed));
    }

    private String formatCooldownMessage(String message, long remainingMillis) {
        long remainingSeconds = Math.max(1L, (long) Math.ceil(remainingMillis / 1000D));
        return message
            .replace("%remaining_millis%", String.valueOf(remainingMillis))
            .replace("%remaining_seconds%", String.valueOf(remainingSeconds));
    }

    private Pattern buildTokenPattern(List<String> tokens) {
        List<String> effectiveTokens = tokens == null || tokens.isEmpty()
            ? ItemShowcaseSettings.defaults().tokens()
            : tokens;
        String pattern = effectiveTokens.stream()
            .filter(token -> token != null && !token.isBlank())
            .sorted(Comparator.comparingInt(String::length).reversed())
            .map(Pattern::quote)
            .collect(Collectors.joining("|"));
        if (pattern.isBlank()) {
            pattern = Pattern.quote("[item]") + "|" + Pattern.quote("[i]") + "|" + Pattern.quote(":i:");
        }
        return Pattern.compile(pattern);
    }

    private record RequestedToken(
        ShowcaseType type,
        int firstIndex,
        Pattern tokenPattern
    ) {
    }

    private record TextNode(TextComponent component, int start, int end) {
    }

    private record TextMatch(int start, int end) {
    }

    public void clearRuntime(UUID playerId) {
        lastShowcaseAt.remove(playerId);
    }

    private record PreparedReplacement(
        String blockedMessage,
        ShowcaseReplacement replacement
    ) {

        static PreparedReplacement blocked(String message) {
            return new PreparedReplacement(message, null);
        }

        static PreparedReplacement ready(ShowcaseReplacement replacement) {
            return new PreparedReplacement(null, replacement);
        }

        static PreparedReplacement skip() {
            return new PreparedReplacement(null, null);
        }
    }
}
