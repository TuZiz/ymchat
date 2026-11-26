package ym.ymchat.service.text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;

/** RGB gradient tags for trusted format/placeholder text, without platform API calls. */
final class GradientText {
    private static final Pattern OPEN = Pattern.compile(
        "(?i)<gradient:((?:#[0-9a-f]{6}:)+#[0-9a-f]{6})>"
    );
    private static final String CLOSE = "</gradient>";

    private GradientText() {
    }

    static Match match(String input, int start) {
        Matcher opening = OPEN.matcher(input).region(start, input.length());
        if (!opening.lookingAt()) {
            return null;
        }
        // Bound recursive parsing of nested tags from external placeholders.
        int depth = 1;
        int maxDepth = 1;
        int cursor = opening.end();
        int end = input.length();
        int bodyEnd = end;
        while (cursor < input.length()) {
            int tag = input.indexOf('<', cursor);
            if (tag < 0) {
                break;
            }
            if (input.regionMatches(true, tag, CLOSE, 0, CLOSE.length())) {
                if (--depth == 0) {
                    bodyEnd = tag;
                    end = tag + CLOSE.length();
                    break;
                }
            } else if (OPEN.matcher(input).region(tag, input.length()).lookingAt()) {
                maxDepth = Math.max(maxDepth, ++depth);
            }
            cursor = tag + 1;
        }
        if (maxDepth > 32) {
            return null;
        }
        int[] colors = java.util.Arrays.stream(opening.group(1).split(":"))
            .mapToInt(hex -> Integer.parseInt(hex.substring(1), 16)).toArray();
        Component body = RichText.deserialize(input.substring(opening.end(), bodyEnd));
        return new Match(new Painter(colors, length(body)).paint(body, false), end);
    }

    private static int length(Component component) {
        int length = component instanceof TextComponent text
            ? text.content().codePointCount(0, text.content().length()) : 0;
        for (Component child : component.children()) {
            length += length(child);
        }
        return length;
    }

    private static final class Painter {
        private final int[] colors;
        private final int length;
        private int index;

        private Painter(int[] colors, int length) {
            this.colors = colors;
            this.length = length;
        }

        private Component paint(Component component, boolean inheritedColor) {
            boolean explicitColor = inheritedColor || RichText.componentColorValue(component) != null;
            List<Component> children = new ArrayList<>();
            Component result = component.children(List.of());
            if (component instanceof TextComponent text) {
                result = ((TextComponent) result).content("");
                for (int offset = 0; offset < text.content().length();) {
                    int point = text.content().codePointAt(offset);
                    Component character = Component.text(new String(Character.toChars(point)));
                    children.add(explicitColor ? character : RichText.applyStyle(character, color(index)));
                    index++;
                    offset += Character.charCount(point);
                }
            }
            for (Component child : component.children()) {
                children.add(paint(child, explicitColor));
            }
            return result.children(children);
        }

        private String color(int position) {
            double scaled = length <= 1 ? 0 : (double) position * (colors.length - 1) / (length - 1);
            int segment = Math.min((int) scaled, colors.length - 2);
            double fraction = scaled - segment;
            int rgb = 0;
            for (int shift : new int[]{16, 8, 0}) {
                int from = (colors[segment] >> shift) & 255;
                int to = (colors[segment + 1] >> shift) & 255;
                rgb |= (int) Math.round(from + (to - from) * fraction) << shift;
            }
            return String.format(Locale.ROOT, "&#%06X", rgb);
        }
    }

    record Match(Component component, int end) {
    }
}
