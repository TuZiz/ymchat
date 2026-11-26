package ym.ymchat.service.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.junit.jupiter.api.Test;

class GradientTextTest {
    @Test
    void rendersWorldAliasEndpointsAndRestoresOuterColor() {
        assertEquals(List.of("[:&#A5ABB4", "石:&#66C4B1", "址:&#E7BE72", "]:&#A5ABB4"),
            visible(RichText.deserialize("<#A5ABB4>[<gradient:#66C4B1:#E7BE72>石址</gradient>]")));
    }

    @Test
    void interpolatesMultipleStopsAndUnicodeCodePoints() {
        assertEquals(List.of("家:&#123456", "😀:&#456789", "园:&#ABCDEF"),
            visible(RichText.deserialize("<gradient:#123456:#456789:#ABCDEF>家😀园</gradient>")));
        assertEquals(List.of("a:&#000000", "b:&#808080", "c:&#FFFFFF"),
            visible(RichText.deserialize("<gradient:#000000:#FFFFFF>abc</gradient>")));
    }

    @Test
    void keepsExplicitRgbOverridesAndNestedGradients() {
        assertEquals(List.of("a:&#123456", "b:&#112233", "c:&#445566", "d:&#ABCDEF"),
            visible(RichText.deserialize("<gradient:#123456:#ABCDEF>a<gradient:#112233:#445566>bc</gradient>d</gradient>")));
        assertEquals(List.of("a:&#123456", "b:&#778899", "c:&#ABCDEF"),
            visible(RichText.deserialize("<gradient:#123456:#ABCDEF>a<#778899>b</#778899>c</gradient>")));
    }

    @Test
    void handlesEmptySingleCharacterUnclosedAndAdjacentTags() {
        assertEquals(List.of(), visible(RichText.deserialize("<gradient:#123456:#ABCDEF></gradient>")));
        assertEquals(List.of("家:&#123456"), visible(RichText.deserialize("<GRADIENT:#123456:#ABCDEF>家")));
        assertEquals(List.of("a:&#123456", "b:&#112233"), visible(RichText.deserialize(
            "<gradient:#123456:#ABCDEF>a</gradient><gradient:#112233:#445566>b</gradient>")));
    }

    @Test
    void keepsLegacyFormattingInsideAndOutsideGradient() {
        Component parsed = RichText.deserialize("&l<gradient:#123456:#ABCDEF>ab</gradient>");
        assertTrue(RichText.decorationEnabled(parsed.children().getFirst(), "BOLD"));
        Component inside = RichText.deserialize("<gradient:#123456:#ABCDEF>&lab</gradient>");
        assertTrue(RichText.serializeToSection(inside).contains("§l"));
        assertEquals(List.of("a:&#123456", "b:&#ABCDEF"), visible(inside));
    }

    @Test
    void preservesInvalidTagsAndExistingRgbInput() {
        String invalid = "<gradient:#ZZZZZZ:#ABCDEF>家园</gradient>";
        assertEquals(List.of(invalid + ":null"), visible(RichText.deserialize(invalid)));
        assertEquals(List.of("家园:&#8DD9F3"), visible(RichText.deserialize("<#8DD9F3>家园</#8DD9F3>")));
        assertEquals(List.of("石:&#66C4B1", "址:&#E7BE72"), visible(RichText.deserialize("&#66C4B1石&#E7BE72址")));
    }

    private List<String> visible(Component component) {
        List<String> result = new ArrayList<>();
        collect(component, null, result);
        return result;
    }

    private void collect(Component component, String inherited, List<String> output) {
        String own = RichText.componentColorValue(component);
        String color = own == null ? inherited : own;
        if (component instanceof TextComponent text && !text.content().isEmpty()) {
            output.add(text.content() + ":" + color);
        }
        for (Component child : component.children()) {
            collect(child, color, output);
        }
    }
}
