package ym.ymchat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import ym.ymchat.config.chat.MentionSettings;
import ym.ymchat.service.chat.MentionService;
import ym.ymchat.service.color.PlayerColorService;
import ym.ymchat.service.color.PublicChatColorService;
import ym.ymchat.service.text.RichText;

class MentionServiceTest {

    private final MentionService mentionService = new MentionService();
    private final PublicChatColorService colorService = new PublicChatColorService();

    @Test
    void extractsMentionsFromVisiblePlainText() {
        MentionSettings settings = new MentionSettings(true, "@", "&b", "ENTITY_EXPERIENCE_ORB_PICKUP", true, true, "ymchat.mention.everyone", "all", true);

        MentionService.MentionResult result = mentionService.extractMentions(
            "&e@Alice hello @all",
            settings,
            name -> name.equalsIgnoreCase("Alice"),
            true
        );

        assertEquals(List.of("Alice"), result.mentionedNames());
        assertTrue(result.everyoneMentioned());
        assertEquals(2, result.highlightRanges().size());
    }

    @Test
    void appliesHighlightColorOnTopOfPreparedMessage() {
        MentionSettings settings = new MentionSettings(true, "@", "&b", "ENTITY_EXPERIENCE_ORB_PICKUP", true, true, "ymchat.mention.everyone", "all", true);
        PublicChatColorService.PreparedPublicChatMessage prepared = colorService.prepare(
            "&e@Alice hello",
            "&f",
            new PlayerColorService.ResolvedColor("&f", PlayerColorService.ColorSource.RULE_DEFAULT, null, null),
            new PublicChatColorService.PermissionAccess(true, false, false)
        );

        MentionService.MentionResult result = mentionService.extractMentions(
            prepared.visiblePlainText(),
            settings,
            name -> name.equalsIgnoreCase("Alice"),
            false
        );

        String serialized = RichText.serializeToSection(mentionService.applyHighlights(prepared, settings, result));
        assertEquals("\u00a7b@Alice\u00a7e hello", serialized);
    }

    @Test
    void extractsPlainOnlinePlayerNamesAsMentions() {
        MentionSettings settings = new MentionSettings(true, "@", "&b", "ENTITY_EXPERIENCE_ORB_PICKUP", true, true, "ymchat.mention.everyone", "all", true);

        MentionService.MentionResult result = mentionService.extractMentions(
            "Alice hello @Bob",
            settings,
            name -> name.equalsIgnoreCase("Alice") || name.equalsIgnoreCase("Bob"),
            false
        );

        assertEquals(List.of("Alice", "Bob"), result.mentionedNames());
        assertFalse(result.everyoneMentioned());
        assertEquals(2, result.highlightRanges().size());
        assertEquals(0, result.highlightRanges().getFirst().start());
    }

    @Test
    void extractsUnicodePlayerNamesFromPrefixedMentions() {
        MentionSettings settings = MentionSettings.defaults();

        MentionService.MentionResult result = mentionService.extractMentions(
            "你好 @玩家一号 和 @日本語",
            settings,
            name -> name.equals("玩家一号") || name.equals("日本語"),
            false
        );

        assertEquals(List.of("玩家一号", "日本語"), result.mentionedNames());
        assertEquals(2, result.highlightRanges().size());
    }

    @Test
    void canDisablePlainOnlinePlayerNameMentions() {
        MentionSettings settings = new MentionSettings(true, "@", "&b", "ENTITY_EXPERIENCE_ORB_PICKUP", true, true, "ymchat.mention.everyone", "all", false);

        MentionService.MentionResult result = mentionService.extractMentions(
            "Alice hello",
            settings,
            name -> name.equalsIgnoreCase("Alice"),
            false
        );

        assertTrue(result.mentionedNames().isEmpty());
        assertTrue(result.highlightRanges().isEmpty());
    }

    @Test
    void addsConfiguredPrefixToPlainOnlinePlayerNames() {
        MentionSettings settings = MentionSettings.defaults();

        String result = mentionService.addPrefixesToPlainNames(
            "Tu_Zi 你发条信息看看 Bob",
            settings,
            name -> name.equalsIgnoreCase("Tu_Zi") || name.equalsIgnoreCase("Bob")
        );

        assertEquals("@Tu_Zi 你发条信息看看 @Bob", result);
    }

    @Test
    void addsConfiguredPrefixToUnicodePlainOnlinePlayerNames() {
        MentionSettings settings = MentionSettings.defaults();

        String result = mentionService.addPrefixesToPlainNames(
            "玩家一号 日本語",
            settings,
            name -> name.equals("玩家一号") || name.equals("日本語")
        );

        assertEquals("@玩家一号 @日本語", result);
    }

    @Test
    void doesNotDuplicateExistingMentionPrefix() {
        MentionSettings settings = MentionSettings.defaults();

        String result = mentionService.addPrefixesToPlainNames(
            "@Alice Alice",
            settings,
            name -> name.equalsIgnoreCase("Alice")
        );

        assertEquals("@Alice @Alice", result);
    }

    @Test
    void keepsPlainNamesWhenAutomaticMatchingIsDisabled() {
        MentionSettings settings = new MentionSettings(
            true,
            "@",
            "&b",
            "ENTITY_EXPERIENCE_ORB_PICKUP",
            true,
            true,
            "ymchat.mention.everyone",
            "all",
            false
        );

        String result = mentionService.addPrefixesToPlainNames(
            "Alice",
            settings,
            name -> true
        );

        assertEquals("Alice", result);
    }
}
