package ym.ymchat.service.text;

import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConsoleChatTextTest {

    @Test
    void removesImagesWithQuotedShadowArgumentsAndTheirBrackets() {
        Component original = Component.text("[<image:foila_ranks:world_survival_2:0:0:'shadow:#00000000'>]")
            .append(Component.text("<image:foila_ranks:mengxin:0:0:'<!shadow>'>Tu_Zi: ee"));
        assertEquals("Tu_Zi: ee", ComponentTextCodec.toPlainText(ConsoleChatText.sanitize(original)));
        assertTrue(ComponentTextCodec.toPlainText(original).contains("<image:"));
    }

    @Test
    void keepsNormalMessagesAndUnrelatedMarkupUnchanged() {
        Component original = Component.text("[world] Tu_Zi: ee <other:value> [i]");
        assertSame(original, ConsoleChatText.sanitize(original));
    }

    @Test
    void handlesImagesSplitAcrossComponentsAndDoubleQuotedArguments() {
        Component original = Component.text("[world] [<ima")
            .append(Component.text("ge:ranks:test:0:0:\"<!shadow>\">]Tu_Zi: hello"));
        assertEquals("[world] Tu_Zi: hello", ComponentTextCodec.toPlainText(ConsoleChatText.sanitize(original)));
    }
}
