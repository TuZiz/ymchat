package ym.ymchat.service.text;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;

/** Serializer-independent text bridge for Arclight's isolated plugin class loaders. */
public final class ComponentTextCodec {

    private static final Pattern TEXT_FIELD = Pattern.compile("\\\"text\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"");
    private static final Pattern EXTRA_STRING = Pattern.compile("\\\"extra\\\"\\s*:\\s*\\[(.*?)\\]", Pattern.DOTALL);
    private static final Pattern ARRAY_STRING = Pattern.compile("(?:^|,)\\s*\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"");

    private ComponentTextCodec() {
    }

    public static String toPlainText(Component component) {
        if (component == null) {
            return "";
        }
        StringBuilder result = new StringBuilder();
        appendPlainText(component, result);
        return normalize(result.toString());
    }

    public static String toPlainText(String jsonOrText) {
        if (jsonOrText == null || jsonOrText.isBlank()) {
            return "";
        }
        String input = jsonOrText.trim();
        if (input.startsWith("\"") && input.endsWith("\"")) {
            return normalize(unescapeJson(input.substring(1, input.length() - 1)));
        }
        Matcher matcher = TEXT_FIELD.matcher(input);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            result.append(unescapeJson(matcher.group(1)));
        }
        Matcher extraMatcher = EXTRA_STRING.matcher(input);
        while (extraMatcher.find()) {
            Matcher childMatcher = ARRAY_STRING.matcher(extraMatcher.group(1));
            while (childMatcher.find()) {
                result.append(unescapeJson(childMatcher.group(1)));
            }
        }
        return normalize(result.length() == 0 ? input : result.toString());
    }

    public static String toJson(Component component) {
        String value = toPlainText(component);
        StringBuilder result = new StringBuilder(value.length() + 2).append('"');
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '\\' -> result.append("\\\\");
                case '"' -> result.append("\\\"");
                case '\n' -> result.append("\\n");
                case '\r' -> result.append("\\r");
                case '\t' -> result.append("\\t");
                default -> result.append(character);
            }
        }
        return result.append('"').toString();
    }

    private static void appendPlainText(Component component, StringBuilder result) {
        if (component instanceof TextComponent text) {
            result.append(text.content());
        }
        for (Component child : component.children()) {
            appendPlainText(child, result);
        }
    }

    private static String unescapeJson(String value) {
        StringBuilder result = new StringBuilder(value.length());
        boolean escaped = false;
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (!escaped) {
                if (character == '\\') {
                    escaped = true;
                } else {
                    result.append(character);
                }
                continue;
            }
            escaped = false;
            switch (character) {
                case 'n' -> result.append('\n');
                case 'r' -> result.append('\r');
                case 't' -> result.append('\t');
                case 'b' -> result.append('\b');
                case 'f' -> result.append('\f');
                default -> result.append(character);
            }
        }
        if (escaped) {
            result.append('\\');
        }
        return result.toString();
    }

    private static String normalize(String value) {
        return value.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ').replaceAll("\\s+", " ").trim();
    }
}
