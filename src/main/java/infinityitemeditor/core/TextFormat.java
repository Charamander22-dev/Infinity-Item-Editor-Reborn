package infinityitemeditor.core;

import infinityitemeditor.compat.McCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.Optional;

/**
 * Converts between text with legacy formatting codes and text components.
 * <p>
 * Codes start with {@code &} or {@code §}: {@code 0-9 a-f} colors, {@code k l m n o} styles,
 * {@code r} reset, and {@code &#RRGGBB} for any RGB color. {@code &&} writes a literal {@code &}.
 */
public final class TextFormat {
    public static final char SECTION = '§';

    private TextFormat() {
    }

    public static boolean isCodeStart(char c) {
        return c == '&' || c == SECTION;
    }

    public static MutableComponent parse(String text) {
        MutableComponent root = Component.empty();
        Style style = Style.EMPTY;
        StringBuilder segment = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (isCodeStart(c) && i + 1 < text.length()) {
                char next = text.charAt(i + 1);
                if (c == '&' && next == '&') {
                    segment.append('&');
                    i += 2;
                    continue;
                }
                if (next == '#' && i + 8 <= text.length()) {
                    String hex = text.substring(i + 2, i + 8);
                    if (hex.matches("[0-9a-fA-F]{6}")) {
                        flush(root, segment, style);
                        style = style.withColor(TextColor.fromRgb(Integer.parseInt(hex, 16)));
                        i += 8;
                        continue;
                    }
                }
                ChatFormatting format = ChatFormatting.getByCode(Character.toLowerCase(next));
                if (format != null) {
                    flush(root, segment, style);
                    if (format == ChatFormatting.RESET) {
                        style = Style.EMPTY;
                    } else if (isColor(format)) {
                        // Keep active styles (bold, italic, underline...) across color changes until &r resets.
                        style = style.withColor(format);
                    } else {
                        style = style.applyFormat(format);
                    }
                    i += 2;
                    continue;
                }
            }
            segment.append(c);
            i++;
        }
        flush(root, segment, style);
        if (root.getSiblings().size() == 1) {
            return root.getSiblings().get(0).copy();
        }
        return root;
    }

    public static boolean isColor(ChatFormatting format) {
        return TextColor.fromLegacyFormat(format) != null;
    }

    /** The code letter of a format ({@code a} for GREEN). */
    public static char codeChar(ChatFormatting format) {
        return format.toString().charAt(1);
    }

    /** The legacy color whose name the given color carries, or null for an RGB color. */
    public static ChatFormatting namedFormat(TextColor color) {
        if (color.serialize().startsWith("#")) return null;
        for (ChatFormatting format : ChatFormatting.values()) {
            TextColor legacy = TextColor.fromLegacyFormat(format);
            if (legacy != null && legacy.serialize().equals(color.serialize())) return format;
        }
        return null;
    }

    private static void flush(MutableComponent root, StringBuilder segment, Style style) {
        if (!segment.isEmpty()) {
            root.append(Component.literal(segment.toString()).withStyle(style));
            segment.setLength(0);
        }
    }

    /** The visible text of a component, with its formatting written back as {@code &} codes. */
    public static String toLegacy(Component component) {
        StringBuilder sb = new StringBuilder();
        Style[] last = {Style.EMPTY};
        McCompat.visitStyled(component, (FormattedText.StyledContentConsumer<Object>) (style, content) -> {
            if (content.isEmpty()) {
                return Optional.empty();
            }
            if (!style.equals(last[0])) {
                sb.append(codesFor(style, last[0]));
                last[0] = style;
            }
            sb.append(content.replace("&", "&&"));
            return Optional.empty();
        }, Style.EMPTY);
        return sb.toString();
    }

    private static String codesFor(Style style, Style previous) {
        StringBuilder sb = new StringBuilder();
        boolean needsReset = (previous.isBold() && !style.isBold()) || (previous.isItalic() && !style.isItalic())
                || (previous.isUnderlined() && !style.isUnderlined()) || (previous.isStrikethrough() && !style.isStrikethrough())
                || (previous.isObfuscated() && !style.isObfuscated())
                || (previous.getColor() != null && style.getColor() == null);
        Style base = previous;
        if (needsReset) {
            sb.append("&r");
            base = Style.EMPTY;
        }
        TextColor color = style.getColor();
        if (color != null && !color.equals(base.getColor())) {
            ChatFormatting named = namedFormat(color);
            if (named != null) {
                sb.append('&').append(codeChar(named));
            } else {
                sb.append(String.format("&#%06X", color.getValue() & 0xFFFFFF));
            }
            base = base.withColor(color);
        }
        if (style.isObfuscated() && !base.isObfuscated()) sb.append("&k");
        if (style.isBold() && !base.isBold()) sb.append("&l");
        if (style.isStrikethrough() && !base.isStrikethrough()) sb.append("&m");
        if (style.isUnderlined() && !base.isUnderlined()) sb.append("&n");
        if (style.isItalic() && !base.isItalic()) sb.append("&o");
        return sb.toString();
    }
}
