package ym.ymchat.service.text;

import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;

/** Removes client-only image markup from console output without changing player messages. */
public final class ConsoleChatText {

    // Quoted arguments can contain '>' (for example '<!shadow>').
    private static final String IMAGE_TAG = "<image:(?:[^<>\"']|\"[^\"]*\"|'[^']*')+>";
    private static final Pattern IMAGES = Pattern.compile("\\[" + IMAGE_TAG + "\\]|" + IMAGE_TAG);

    private ConsoleChatText() {
    }

    public static Component sanitize(Component component) {
        String text = RichText.serializeToSection(component);
        var matcher = IMAGES.matcher(text);
        if (!matcher.find()) {
            return component;
        }
        return RichText.deserialize(matcher.replaceAll(""));
    }
}
