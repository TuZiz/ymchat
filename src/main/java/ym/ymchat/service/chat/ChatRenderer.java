package ym.ymchat.service.chat;

import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;
import ym.ymchat.config.chat.ChatChannel;
import ym.ymchat.config.ChatPluginConfig;
import ym.ymchat.config.chat.FormatRule;
import ym.ymchat.config.chat.MessageOptions;
import ym.ymchat.config.chat.SectionStyle;
import ym.ymchat.service.color.ColorGradientUtil;
import ym.ymchat.service.color.PlayerColorService;
import ym.ymchat.service.platform.DependencyBridge;
import ym.ymchat.service.text.RichText;
public final class ChatRenderer {

    private static final List<String> CROSS_SERVER_LOCAL_ONLY_TOKENS = List.of(
        "%multiverse-core_alias%",
        "%multiverse_alias%",
        "%world_alias%",
        "%world_name%",
        "%player_world%",
        "%origin_server%",
        "%origin_id%"
    );

    private final DependencyBridge dependencyBridge;
    private final BiFunction<Player, String, String> placeholderResolver;
    private final NameColorProvider nameColorProvider;

    public ChatRenderer(DependencyBridge dependencyBridge) {
        this(dependencyBridge, (player, config, defaultColor) -> null);
    }

    public ChatRenderer(DependencyBridge dependencyBridge, NameColorProvider nameColorProvider) {
        this.dependencyBridge = dependencyBridge;
        this.placeholderResolver = dependencyBridge == null
            ? (player, input) -> input
            : dependencyBridge::resolvePlaceholders;
        this.nameColorProvider = nameColorProvider == null ? (player, config, defaultColor) -> null : nameColorProvider;
    }

    ChatRenderer(
        BiFunction<Player, String, String> placeholderResolver,
        NameColorProvider nameColorProvider
    ) {
        this.dependencyBridge = null;
        this.placeholderResolver = placeholderResolver == null ? (player, input) -> input : placeholderResolver;
        this.nameColorProvider = nameColorProvider == null ? (player, config, defaultColor) -> null : nameColorProvider;
    }

    public RenderedChat render(Player sender, ChatChannel channel, Component messageComponent, ChatPluginConfig config) {
        String formatId = channel.format() == null ? "" : channel.format();
        FormatRule rule = config.firstMatching(sender, channel.id(), formatId);
        String nameDefaultColor = effectiveNameDefaultColor(sender, config, rule);
        Component result = Component.empty();

        if (config.showChannelDisplay() && channel.display() != null && !channel.display().isBlank()) {
            result = result.append(RichText.deserialize(resolve(sender, channel.display())));
        }

        SectionStyle prefixSection = rule.firstPrefixVariant(sender);
        if (prefixSection.hasText()) {
            result = result.append(buildStaticSection(sender, prefixSection, config, false, nameDefaultColor));
        }

        SectionStyle nameSection = rule.firstNameVariant(sender);
        if (nameSection.hasText()) {
            result = result.append(buildStaticSection(sender, nameSection, config, true, nameDefaultColor));
        }

        result = result.append(buildMessageSection(sender, messageComponent, rule.messageOptions(), rule.firstMessageVariant(sender)));
        return new RenderedChat(result, rule);
    }

    public Component renderCrossServer(Player sender, ChatChannel channel, Component messageComponent, ChatPluginConfig config) {
        String formatId = channel.format() == null ? "" : channel.format();
        FormatRule rule = config.firstMatching(sender, channel.id(), formatId);
        String nameDefaultColor = effectiveNameDefaultColor(sender, config, rule);
        Component result = Component.empty();

        SectionStyle prefixSection = rule.firstPrefixVariant(sender);
        if (shouldIncludeCrossServerPrefix(prefixSection)) {
            result = result.append(buildStaticSection(sender, prefixSection, config, false, nameDefaultColor));
        }

        SectionStyle nameSection = rule.firstNameVariant(sender);
        if (nameSection.hasText()) {
            result = result.append(buildStaticSection(sender, nameSection, config, true, nameDefaultColor));
        }

        return result.append(buildMessageSection(sender, messageComponent, rule.messageOptions(), rule.firstMessageVariant(sender)));
    }

    public Component plainMessageComponent(String rawMessage, String defaultColor) {
        return RichText.applyStyle(Component.text(rawMessage), defaultColor);
    }

    private Component buildStaticSection(
        Player player,
        SectionStyle section,
        ChatPluginConfig config,
        boolean nameSection,
        String nameDefaultColor
    ) {
        Component component = RichText.deserialize(resolveSectionText(player, section.text(), config, nameSection, nameDefaultColor));

        if (section.hover() != null && !section.hover().isBlank()) {
            component = RichText.applyHover(component, RichText.deserialize(resolve(player, section.hover())));
        }

        ClickEvent clickEvent = createClickEvent(player, section.command(), section.suggest(), section.url(), section.copy());
        if (clickEvent != null) {
            component = RichText.applyClick(component, clickEvent);
        }
        return component;
    }

    private Component buildMessageSection(Player player, Component messageComponent, MessageOptions messageOptions, SectionStyle selectedVariant) {
        String template = selectedVariant.text() == null || selectedVariant.text().isBlank() ? "{message}" : selectedVariant.text();
        String hover = firstNonBlank(selectedVariant.hover(), messageOptions.hover());
        ClickEvent clickEvent = createClickEvent(
            player,
            firstNonBlank(selectedVariant.command(), messageOptions.command()),
            firstNonBlank(selectedVariant.suggest(), messageOptions.suggest()),
            firstNonBlank(selectedVariant.url(), messageOptions.url()),
            firstNonBlank(selectedVariant.copy(), messageOptions.copy())
        );

        Component resolvedMessage = messageComponent;
        if (hover != null) {
            resolvedMessage = RichText.applyHover(resolvedMessage, RichText.deserialize(resolve(player, hover)));
        }
        if (clickEvent != null) {
            resolvedMessage = RichText.applyClick(resolvedMessage, clickEvent);
        }

        if (!template.contains("{message}")) {
            Component rendered = RichText.deserialize(resolve(player, template));
            return applyInteractive(rendered, hover, clickEvent, player);
        }

        TextComponent.Builder builder = Component.text();
        int cursor = 0;
        while (cursor < template.length()) {
            int tokenIndex = template.indexOf("{message}", cursor);
            if (tokenIndex < 0) {
                builder.append(RichText.deserialize(resolve(player, template.substring(cursor))));
                break;
            }
            if (tokenIndex > cursor) {
                builder.append(RichText.deserialize(resolve(player, template.substring(cursor, tokenIndex))));
            }
            builder.append(resolvedMessage);
            cursor = tokenIndex + "{message}".length();
        }
        return builder.build();
    }

    private Component applyInteractive(Component component, String hover, ClickEvent clickEvent, Player player) {
        Component result = component;
        if (hover != null) {
            result = RichText.applyHover(result, RichText.deserialize(resolve(player, hover)));
        }
        if (clickEvent != null) {
            result = RichText.applyClick(result, clickEvent);
        }
        return result;
    }

    private ClickEvent createClickEvent(Player player, String command, String suggest, String url, String copy) {
        if (command != null && !command.isBlank()) {
            return ClickEvent.runCommand(resolve(player, command));
        }
        if (suggest != null && !suggest.isBlank()) {
            return ClickEvent.suggestCommand(resolve(player, suggest));
        }
        if (url != null && !url.isBlank()) {
            return ClickEvent.openUrl(resolve(player, url));
        }
        if (copy != null && !copy.isBlank()) {
            return ClickEvent.copyToClipboard(resolve(player, copy));
        }
        return null;
    }

    private String resolve(Player player, String input) {
        return placeholderResolver.apply(player, input);
    }

    private String resolveSectionText(
        Player player,
        String input,
        ChatPluginConfig config,
        boolean nameSection,
        String nameDefaultColor
    ) {
        if (!nameSection || input == null || (!input.contains("{name_color}") && !input.contains("{name_reset}"))) {
            return resolve(player, input);
        }
        PlayerColorService.ResolvedColor resolvedColor = nameColorProvider.resolve(player, config, nameDefaultColor);
        return ColorGradientUtil.applyNameColorTokens(
            resolve(player, input),
            resolvedColor,
            nameDefaultColor
        );
    }

    private String effectiveNameDefaultColor(Player player, ChatPluginConfig config, FormatRule rule) {
        String configured = rule.nameDefaultColor();
        return configured == null || configured.isBlank() ? config.defaultNameColor(player) : configured;
    }

    static boolean shouldIncludeCrossServerPrefix(SectionStyle section) {
        if (section == null || !section.hasText()) {
            return false;
        }
        String lowered = section.text().toLowerCase(Locale.ROOT);
        for (String token : CROSS_SERVER_LOCAL_ONLY_TOKENS) {
            if (lowered.contains(token)) {
                return false;
            }
        }
        return true;
    }

    private String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        return second;
    }

    public record RenderedChat(Component component, FormatRule rule) {
    }

    @FunctionalInterface
    public interface NameColorProvider {

        PlayerColorService.ResolvedColor resolve(Player player, ChatPluginConfig config, String defaultColor);
    }
}
