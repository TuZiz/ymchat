package ym.ymchat.service.text;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;

/**
 * Legacy/RGB text handling without linking the plugin to Adventure format
 * classes. Arclight-based servers may expose those classes through different
 * plugin class loaders, so the actual style object is obtained reflectively
 * from the Component instance.
 */
public final class RichText {

    private static final Pattern AMPERSAND_HEX = Pattern.compile("(?i)&#([0-9a-f]{6})");
    private static final Pattern MINI_HEX_OPEN = Pattern.compile("(?i)<#([0-9a-f]{6})>");
    private static final Pattern MINI_HEX_CLOSE = Pattern.compile("(?i)</#([0-9a-f]{6})>");
    private static final Pattern MINI_COLOR_OPEN = Pattern.compile("(?i)<color:#([0-9a-f]{6})>");
    private static final Pattern MINI_COLOR_CLOSE = Pattern.compile("(?i)</color>");
    private static final Pattern MINI_RESET = Pattern.compile("(?i)<reset>");

    private RichText() {
    }

    public static Component deserialize(String input) {
        String normalized = normalize(input);
        Component result = Component.empty();
        ParsedStyle style = ParsedStyle.empty();
        StringBuilder text = new StringBuilder();
        for (int index = 0; index < normalized.length(); index++) {
            char character = normalized.charAt(index);
            if (character == '<') {
                GradientText.Match gradient = GradientText.match(normalized, index);
                if (gradient != null) {
                    if (!text.isEmpty()) {
                        result = result.append(applyStyle(Component.text(text.toString()), style));
                        text.setLength(0);
                    }
                    result = result.append(applyStyle(gradient.component(), style));
                    index = gradient.end() - 1;
                    continue;
                }
            }
            if (character != '&' || index + 1 >= normalized.length()) {
                text.append(character);
                continue;
            }
            if (text.length() > 0) {
                result = result.append(applyStyle(Component.text(text.toString()), style));
                text.setLength(0);
            }
            char code = Character.toLowerCase(normalized.charAt(++index));
            if (code == 'x' && index + 12 < normalized.length()) {
                StringBuilder hex = new StringBuilder(6);
                int cursor = index + 1;
                for (int digit = 0; digit < 6 && cursor + 1 < normalized.length(); digit++) {
                    if (normalized.charAt(cursor) != '&') {
                        break;
                    }
                    hex.append(normalized.charAt(cursor + 1));
                    cursor += 2;
                }
                if (hex.length() == 6) {
                    style = style.withColor("&#" + hex);
                    index = cursor - 1;
                    continue;
                }
            }
            style = style.apply(code);
        }
        if (text.length() > 0) {
            result = result.append(applyStyle(Component.text(text.toString()), style));
        }
        return result;
    }

    /** Applies legacy/RGB codes to a Component using its own Adventure classes. */
    public static Component applyStyle(Component component, String input) {
        return applyStyle(component, parseStyle(input));
    }

    /** Applies a text hover when Adventure classes are loader-compatible; otherwise keeps the base component. */
    public static Component applyHover(Component component, Component hover) {
        if (component == null || hover == null) {
            return component;
        }
        try {
            ClassLoader loader = component.getClass().getClassLoader();
            Class<?> adventureComponent = load("net.kyori.adventure.text.Component", loader);
            Class<?> hoverEvent = load("net.kyori.adventure.text.event.HoverEvent", loader);
            Method showText = findStaticMethod(hoverEvent, "showText", adventureComponent);
            Method setHover = findMethod(component.getClass(), "hoverEvent", 1,
                "net.kyori.adventure.text.event.HoverEventSource");
            if (showText == null || setHover == null) {
                return component;
            }
            showText.setAccessible(true);
            setHover.setAccessible(true);
            return (Component) setHover.invoke(component, showText.invoke(null, hover));
        } catch (Throwable ignored) {
            return component;
        }
    }

    public static Component applyHoverEvent(Component component, Object hoverSource) {
        if (component == null || hoverSource == null) {
            return component;
        }
        try {
            Method method = findMethod(component.getClass(), "hoverEvent", 1,
                "net.kyori.adventure.text.event.HoverEventSource");
            if (method == null) {
                return component;
            }
            method.setAccessible(true);
            return (Component) method.invoke(component, hoverSource);
        } catch (Throwable ignored) {
            return component;
        }
    }

    public static Component applyClick(Component component, Object click) {
        if (component == null || click == null) {
            return component;
        }
        try {
            Method setClick = findMethod(component.getClass(), "clickEvent", 1,
                "net.kyori.adventure.text.event.ClickEvent");
            if (setClick == null || !setClick.getParameterTypes()[0].isInstance(click)) {
                return component;
            }
            setClick.setAccessible(true);
            return (Component) setClick.invoke(component, click);
        } catch (Throwable ignored) {
            return component;
        }
    }

    /** Returns the normalized color portion of a legacy/RGB string, if any. */
    public static String colorValue(String input) {
        return parseStyle(input).color;
    }

    /** Reads a component color without exposing Adventure TextColor in this class' bytecode. */
    public static String componentColorValue(Component component) {
        Object color = invokeNoArg(invokeNoArg(component, "style"), "color");
        Object hex = invokeNoArg(color, "asHexString");
        return hex == null ? null : normalizeColorValue(String.valueOf(hex));
    }

    /** Reads a decoration state without exposing Adventure TextDecoration in this class' bytecode. */
    public static boolean decorationEnabled(Component component, String decorationName) {
        Object styleObject = invokeNoArg(component, "style");
        if (styleObject == null) {
            return false;
        }
        try {
            Method method = findMethod(styleObject.getClass(), "hasDecoration", 1, null);
            if (method == null) {
                return false;
            }
            Class<?> decorationType = method.getParameterTypes()[0];
            Class<?> owner = load("net.kyori.adventure.text.format.TextDecoration", decorationType.getClassLoader());
            method.setAccessible(true);
            return Boolean.TRUE.equals(method.invoke(styleObject, owner.getField(decorationName).get(null)));
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Returns TRUE, FALSE, or NOT_SET using the decoration enum from the component loader. */
    public static String decorationState(Component component, String decorationName) {
        Object style = invokeNoArg(component, "style");
        if (style == null) {
            return "NOT_SET";
        }
        try {
            Method method = findMethod(style.getClass(), "decoration", 1, null);
            if (method == null) {
                method = findMethod(style.getClass(), "hasDecoration", 1, null);
            }
            if (method == null) {
                return "NOT_SET";
            }
            Class<?> decorationType = method.getParameterTypes()[0];
            Class<?> owner = load("net.kyori.adventure.text.format.TextDecoration", decorationType.getClassLoader());
            Field field = owner.getField(decorationName);
            method.setAccessible(true);
            Object value = method.invoke(style, field.get(null));
            if (value instanceof Boolean bool) {
                return bool ? "TRUE" : "FALSE";
            }
            return value == null ? "NOT_SET" : String.valueOf(value);
        } catch (Throwable ignored) {
            return "NOT_SET";
        }
    }

    public static String serializeToSection(Component component) {
        StringBuilder result = new StringBuilder();
        appendSection(component, result);
        return result.toString();
    }

    public static String toLegacySectionString(String input) {
        return serializeToSection(deserialize(input));
    }

    public static String normalize(String input) {
        if (input == null || input.isBlank()) {
            return input == null ? "" : input;
        }

        String normalized = input.replace('\u00a7', '&').replace('搂', '&');
        normalized = replaceAll(normalized, MINI_HEX_OPEN, RichText::hexMatch);
        normalized = replaceAll(normalized, MINI_COLOR_OPEN, RichText::hexMatch);
        normalized = replaceAll(normalized, AMPERSAND_HEX, RichText::hexMatch);
        normalized = MINI_HEX_CLOSE.matcher(normalized).replaceAll("&r");
        normalized = MINI_COLOR_CLOSE.matcher(normalized).replaceAll("&r");
        normalized = MINI_RESET.matcher(normalized).replaceAll("&r");
        return normalized;
    }

    private static ParsedStyle parseStyle(String input) {
        String normalized = normalize(input);
        ParsedStyle style = ParsedStyle.empty();
        for (int index = 0; index + 1 < normalized.length(); index++) {
            if (normalized.charAt(index) != '&') {
                continue;
            }
            char code = Character.toLowerCase(normalized.charAt(++index));
            if (code == 'x' && index + 12 < normalized.length()) {
                StringBuilder hex = new StringBuilder(6);
                int cursor = index + 1;
                for (int digit = 0; digit < 6 && cursor + 1 < normalized.length(); digit++) {
                    if (normalized.charAt(cursor) != '&') {
                        break;
                    }
                    hex.append(normalized.charAt(cursor + 1));
                    cursor += 2;
                }
                if (hex.length() == 6) {
                    style = style.withColor("&#" + hex);
                    index = cursor - 1;
                }
                continue;
            }
            style = style.apply(code);
        }
        return style;
    }

    private static Component applyStyle(Component component, ParsedStyle parsed) {
        if (component == null || parsed == null || parsed.isEmpty()) {
            return component;
        }
        try {
            Method componentStyle = findMethod(component.getClass(), "style", 1,
                "net.kyori.adventure.text.format.Style");
            if (componentStyle == null) {
                return component;
            }
            Class<?> styleType = componentStyle.getParameterTypes()[0];
            Object style = styleType.getMethod("empty").invoke(null);

            if (parsed.color != null) {
                Method colorMethod = findMethod(style.getClass(), "color", 1, null);
                if (colorMethod != null) {
                    colorMethod.setAccessible(true);
                    Object color = createColor(colorMethod.getParameterTypes()[0], parsed.color);
                    if (color != null) {
                        style = colorMethod.invoke(style, color);
                    }
                }
            }
            style = applyDecoration(style, parsed.obfuscated, "OBFUSCATED");
            style = applyDecoration(style, parsed.bold, "BOLD");
            style = applyDecoration(style, parsed.strikethrough, "STRIKETHROUGH");
            style = applyDecoration(style, parsed.underlined, "UNDERLINED");
            style = applyDecoration(style, parsed.italic, "ITALIC");
            componentStyle.setAccessible(true);
            return (Component) componentStyle.invoke(component, style);
        } catch (Throwable ignored) {
            return component;
        }
    }

    private static Object applyDecoration(Object style, boolean enabled, String name) throws Exception {
        if (!enabled) {
            return style;
        }
        Method method = findMethod(style.getClass(), "decorate", 1, "net.kyori.adventure.text.format.TextDecoration");
        if (method == null) {
            return style;
        }
        Class<?> owner = method.getParameterTypes()[0];
        method.setAccessible(true);
        return method.invoke(style, owner.getField(name).get(null));
    }

    private static Object createColor(Class<?> colorType, String value) throws Exception {
        String normalized = normalizeColorValue(value);
        if (normalized == null) {
            return null;
        }
        if (normalized.startsWith("&") && normalized.length() == 2) {
            Class<?> named = load("net.kyori.adventure.text.format.NamedTextColor", colorType.getClassLoader());
            String[] names = {"BLACK", "DARK_BLUE", "DARK_GREEN", "DARK_AQUA", "DARK_RED", "DARK_PURPLE", "GOLD", "GRAY", "DARK_GRAY", "BLUE", "GREEN", "AQUA", "RED", "LIGHT_PURPLE", "YELLOW", "WHITE"};
            int index = "0123456789abcdef".indexOf(Character.toLowerCase(normalized.charAt(1)));
            return index < 0 ? null : named.getField(names[index]).get(null);
        }
        Method fromHex = colorType.getMethod("fromHexString", String.class);
        return fromHex.invoke(null, "#" + normalized.substring(2));
    }

    private static void appendSection(Component component, StringBuilder result) {
        if (component == null) {
            return;
        }
        String color = componentColorValue(component);
        if (color != null) {
            result.append(toSectionColor(color));
        }
        appendDecoration(component, "OBFUSCATED", 'k', result);
        appendDecoration(component, "BOLD", 'l', result);
        appendDecoration(component, "STRIKETHROUGH", 'm', result);
        appendDecoration(component, "UNDERLINED", 'n', result);
        appendDecoration(component, "ITALIC", 'o', result);
        if (component instanceof TextComponent text) {
            result.append(text.content());
        }
        for (Component child : component.children()) {
            appendSection(child, result);
        }
    }

    private static void appendDecoration(Component component, String name, char code, StringBuilder result) {
        if (decorationEnabled(component, name)) {
            result.append('\u00a7').append(code);
        }
    }

    private static String toSectionColor(String value) {
        String normalized = normalizeColorValue(value);
        if (normalized == null) {
            return "";
        }
        if (normalized.length() == 2) {
            return "\u00a7" + normalized.charAt(1);
        }
        String legacy = switch (normalized.substring(2).toUpperCase(Locale.ROOT)) {
            case "000000" -> "0";
            case "0000AA" -> "1";
            case "00AA00" -> "2";
            case "00AAAA" -> "3";
            case "AA0000" -> "4";
            case "AA00AA" -> "5";
            case "FFAA00" -> "6";
            case "AAAAAA" -> "7";
            case "555555" -> "8";
            case "5555FF" -> "9";
            case "55FF55" -> "a";
            case "55FFFF" -> "b";
            case "FF5555" -> "c";
            case "FF55FF" -> "d";
            case "FFFF55" -> "e";
            case "FFFFFF" -> "f";
            default -> null;
        };
        if (legacy != null) {
            return "\u00a7" + legacy;
        }
        StringBuilder legacyHex = new StringBuilder("\u00a7x");
        for (char digit : normalized.substring(2).toCharArray()) {
            legacyHex.append('\u00a7').append(digit);
        }
        return legacyHex.toString();
    }

    private static String normalizeColorValue(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String value = input.trim();
        if (value.matches("(?i)&[0-9a-f]")) {
            return "&" + Character.toLowerCase(value.charAt(1));
        }
        if (value.matches("(?i)&#[0-9a-f]{6}")) {
            return "&#" + value.substring(2).toUpperCase(Locale.ROOT);
        }
        if (value.matches("(?i)#?[0-9a-f]{6}")) {
            return "&#" + (value.startsWith("#") ? value.substring(1) : value).toUpperCase(Locale.ROOT);
        }
        return null;
    }

    private static String replaceAll(String input, Pattern pattern, java.util.function.Function<Matcher, String> replacer) {
        Matcher matcher = pattern.matcher(input);
        StringBuilder builder = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(builder, Matcher.quoteReplacement(replacer.apply(matcher)));
        }
        matcher.appendTail(builder);
        return builder.toString();
    }

    private static String hexMatch(Matcher matcher) {
        StringBuilder builder = new StringBuilder("&x");
        for (char digit : matcher.group(1).toLowerCase(Locale.ROOT).toCharArray()) {
            builder.append('&').append(digit);
        }
        return builder.toString();
    }

    private static Method findMethod(Class<?> type, String name, int parameterCount, String parameterName) {
        for (Method method : type.getMethods()) {
            if (!method.getName().equals(name) || method.getParameterCount() != parameterCount) {
                continue;
            }
            if (parameterName == null || method.getParameterTypes()[0].getName().equals(parameterName)) {
                return method;
            }
        }
        return null;
    }

    private static Method findStaticMethod(Class<?> type, String name, Class<?> parameterType) {
        for (Method method : type.getMethods()) {
            if (Modifier.isStatic(method.getModifiers())
                && method.getName().equals(name)
                && method.getParameterCount() == 1
                && method.getParameterTypes()[0].isAssignableFrom(parameterType)) {
                return method;
            }
        }
        return null;
    }

    private static Object invokeNoArg(Object target, String name) {
        if (target == null) {
            return null;
        }
        try {
            Method method = findMethod(target.getClass(), name, 0, null);
            if (method == null) {
                return null;
            }
            method.setAccessible(true);
            return method.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Class<?> load(String name, ClassLoader loader) throws ClassNotFoundException {
        return Class.forName(name, true, loader == null ? RichText.class.getClassLoader() : loader);
    }

    private record ParsedStyle(String color, boolean obfuscated, boolean bold, boolean strikethrough, boolean underlined, boolean italic) {
        private static ParsedStyle empty() {
            return new ParsedStyle(null, false, false, false, false, false);
        }

        private boolean isEmpty() {
            return color == null && !obfuscated && !bold && !strikethrough && !underlined && !italic;
        }

        private ParsedStyle withColor(String value) {
            return new ParsedStyle(normalizeColorValue(value), obfuscated, bold, strikethrough, underlined, italic);
        }

        private ParsedStyle apply(char code) {
            return switch (code) {
                case '0' -> withColor("&0");
                case '1' -> withColor("&1");
                case '2' -> withColor("&2");
                case '3' -> withColor("&3");
                case '4' -> withColor("&4");
                case '5' -> withColor("&5");
                case '6' -> withColor("&6");
                case '7' -> withColor("&7");
                case '8' -> withColor("&8");
                case '9' -> withColor("&9");
                case 'a' -> withColor("&a");
                case 'b' -> withColor("&b");
                case 'c' -> withColor("&c");
                case 'd' -> withColor("&d");
                case 'e' -> withColor("&e");
                case 'f' -> withColor("&f");
                case 'k' -> new ParsedStyle(color, true, bold, strikethrough, underlined, italic);
                case 'l' -> new ParsedStyle(color, obfuscated, true, strikethrough, underlined, italic);
                case 'm' -> new ParsedStyle(color, obfuscated, bold, true, underlined, italic);
                case 'n' -> new ParsedStyle(color, obfuscated, bold, strikethrough, true, italic);
                case 'o' -> new ParsedStyle(color, obfuscated, bold, strikethrough, underlined, true);
                case 'r' -> empty();
                default -> this;
            };
        }
    }
}
