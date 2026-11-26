package ym.ymchat.service.color;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class ColorCodeUtil {

    private static final Pattern RGB = Pattern.compile("(?i)#?[0-9a-f]{6}");
    private static final Pattern SECTION_RGB = Pattern.compile("(?i)\\u00a7#[0-9a-f]{6}");
    private static final Pattern SECTION_COLOR = Pattern.compile("(?i)\\u00a7[0-9a-f]");
    private static final Pattern SECTION_HEX_SEQUENCE = Pattern.compile("(?i)\\u00a7x(?:\\u00a7[0-9a-f]){6}");
    private static final Pattern PREFIXED_RGB = Pattern.compile("(?i)[&§]#[0-9a-f]{6}");
    private static final Pattern LEGACY_COLOR = Pattern.compile("(?i)[&§][0-9a-f]");
    private static final Pattern LEGACY_HEX_SEQUENCE = Pattern.compile("(?i)[&§]x(?:[&§][0-9a-f]){6}");
    private static final Pattern MINI_HEX = Pattern.compile("(?i)<(?:color:)?#([0-9a-f]{6})>");
    private static final Map<String, Character> NAMED_COLORS = Map.ofEntries(
        Map.entry("black", '0'),
        Map.entry("dark_blue", '1'),
        Map.entry("dark_green", '2'),
        Map.entry("dark_aqua", '3'),
        Map.entry("dark_red", '4'),
        Map.entry("dark_purple", '5'),
        Map.entry("gold", '6'),
        Map.entry("gray", '7'),
        Map.entry("grey", '7'),
        Map.entry("dark_gray", '8'),
        Map.entry("dark_grey", '8'),
        Map.entry("blue", '9'),
        Map.entry("green", 'a'),
        Map.entry("aqua", 'b'),
        Map.entry("red", 'c'),
        Map.entry("light_purple", 'd'),
        Map.entry("yellow", 'e'),
        Map.entry("white", 'f')
    );
    private static final Map<Character, String> LEGACY_RGB = Map.ofEntries(
        Map.entry('0', "000000"),
        Map.entry('1', "0000AA"),
        Map.entry('2', "00AA00"),
        Map.entry('3', "00AAAA"),
        Map.entry('4', "AA0000"),
        Map.entry('5', "AA00AA"),
        Map.entry('6', "FFAA00"),
        Map.entry('7', "AAAAAA"),
        Map.entry('8', "555555"),
        Map.entry('9', "5555FF"),
        Map.entry('a', "55FF55"),
        Map.entry('b', "55FFFF"),
        Map.entry('c', "FF5555"),
        Map.entry('d', "FF55FF"),
        Map.entry('e', "FFFF55"),
        Map.entry('f', "FFFFFF")
    );

    private ColorCodeUtil() {
    }

    public static String normalizeBaseColorValue(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }

        String value = input.trim();
        if (SECTION_COLOR.matcher(value).matches()) {
            return "&" + Character.toLowerCase(value.charAt(1));
        }
        if (SECTION_RGB.matcher(value).matches()) {
            return "&#" + value.substring(2).toUpperCase(Locale.ROOT);
        }
        if (SECTION_HEX_SEQUENCE.matcher(value).matches()) {
            StringBuilder hex = new StringBuilder(6);
            for (int index = 3; index < value.length(); index += 2) {
                hex.append(value.charAt(index));
            }
            return "&#" + hex.toString().toUpperCase(Locale.ROOT);
        }
        if (LEGACY_COLOR.matcher(value).matches()) {
            return "&" + Character.toLowerCase(value.charAt(1));
        }
        if (PREFIXED_RGB.matcher(value).matches()) {
            return "&#" + value.substring(2).toUpperCase(Locale.ROOT);
        }
        if (LEGACY_HEX_SEQUENCE.matcher(value).matches()) {
            StringBuilder hex = new StringBuilder(6);
            for (int index = 3; index < value.length(); index += 2) {
                hex.append(value.charAt(index));
            }
            return "&#" + hex.toString().toUpperCase(Locale.ROOT);
        }
        if (RGB.matcher(value).matches()) {
            String normalized = value.startsWith("#") ? value.substring(1) : value;
            return "&#" + normalized.toUpperCase(Locale.ROOT);
        }
        var miniHex = MINI_HEX.matcher(value);
        if (miniHex.matches()) {
            return "&#" + miniHex.group(1).toUpperCase(Locale.ROOT);
        }
        String namedValue = value;
        if (namedValue.startsWith("<") && namedValue.endsWith(">")) {
            namedValue = namedValue.substring(1, namedValue.length() - 1);
            if (namedValue.regionMatches(true, 0, "color:", 0, "color:".length())) {
                namedValue = namedValue.substring("color:".length());
            }
        }
        String normalizedName = namedValue.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        Character namedCode = NAMED_COLORS.get(normalizedName);
        if (namedCode != null) {
            return "&" + namedCode;
        }
        return null;
    }

    public static String normalizeStoredRgb(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String value = input.trim();
        if (!RGB.matcher(value).matches()) {
            return null;
        }
        return "#" + (value.startsWith("#") ? value.substring(1) : value).toUpperCase(Locale.ROOT);
    }

    public static String storedRgbToBaseColor(String input) {
        String normalized = normalizeStoredRgb(input);
        return normalized == null ? null : "&#" + normalized.substring(1);
    }

    public static String normalizeGradientColorValue(String input) {
        String normalized = normalizeBaseColorValue(input);
        if (normalized == null) {
            return null;
        }
        if (normalized.startsWith("&#") && normalized.length() == 8) {
            return normalized;
        }
        if (normalized.startsWith("&") && normalized.length() == 2) {
            String hex = LEGACY_RGB.get(Character.toLowerCase(normalized.charAt(1)));
            return hex == null ? null : "&#" + hex;
        }
        return null;
    }

    public static boolean isLegacyColorCode(char code) {
        return "0123456789abcdefr".indexOf(Character.toLowerCase(code)) >= 0;
    }

    public static boolean isLegacyFormatCode(char code) {
        return "klmno".indexOf(Character.toLowerCase(code)) >= 0;
    }
}
