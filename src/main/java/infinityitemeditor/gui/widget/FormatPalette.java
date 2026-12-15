package infinityitemeditor.gui.widget;

import infinityitemeditor.core.TextFormat;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.ParentScreen;
import infinityitemeditor.gui.style.StyleManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;

/**
 * A row of the 16 colors and the 6 formatting codes. Clicking one inserts its {@code &} code
 * into the text field that had focus last.
 */
public class FormatPalette extends AbstractWidget {
    private static final int CELL = 10;
    private static final ChatFormatting[] CODES = ChatFormatting.values();
    private final ParentScreen screen;

    public FormatPalette(ParentScreen screen, int x, int y) {
        // One cell more than the codes: the strip button at the end.
        super(x, y, (CODES.length + 1) * CELL + 2, CELL, Component.empty());
        this.screen = screen;
    }

    /** The text without any & or § formatting codes. */
    public static String stripCodes(String text) {
        return text.replaceAll("[&§][0-9a-fk-orA-FK-OR]", "");
    }

    /** Total width of the palette row. */
    public static int width() {
        return CODES.length * CELL;
    }

    public static int height() {
        return CELL;
    }

    /** Draws the palette row at x, y; the hovered code shows its tooltip with the given prefix. */
    public static void draw(GuiGraphicsExtractor g, int px, int py, int mouseX, int mouseY, char prefix) {
        var font = GuiUtil.font();
        for (int i = 0; i < CODES.length; i++) {
            ChatFormatting f = CODES[i];
            int x = px + i * CELL;
            TextColor color = TextColor.fromLegacyFormat(f);
            boolean hovered = GuiUtil.inside(mouseX, mouseY, x, py, CELL, CELL);
            if (color != null) {
                g.fill(x, py, x + CELL - 1, py + CELL - 1, 0xFF000000 | color.getValue());
            } else {
                g.fill(x, py, x + CELL - 1, py + CELL - 1, 0xFF303030);
                String letter = Character.toString(TextFormat.codeChar(f));
                g.text(font, Component.literal(letter).withStyle(f == ChatFormatting.OBFUSCATED ? ChatFormatting.RESET : f), x + 2, py + 1, 0xFFFFFFFF, false);
            }
            if (hovered) {
                g.outline(x - 1, py - 1, CELL + 1, CELL + 1, StyleManager.get().accentColor());
                g.setTooltipForNextFrame(font, Component.literal(prefix + "" + TextFormat.codeChar(f) + "  " + f.name().toLowerCase()), mouseX, mouseY);
            }
        }
    }

    /** The format under the mouse, or null. */
    public static ChatFormatting codeAt(int px, int py, double mouseX, double mouseY) {
        if (!GuiUtil.inside(mouseX, mouseY, px, py, width(), height())) return null;
        int i = (int) ((mouseX - px) / CELL);
        return i >= 0 && i < CODES.length ? CODES[i] : null;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        draw(g, getX(), getY(), mouseX, mouseY, '&');
        int sx = stripX();
        boolean hovered = GuiUtil.inside(mouseX, mouseY, sx, getY(), CELL, CELL);
        g.fill(sx, getY(), sx + CELL - 1, getY() + CELL - 1, hovered ? 0xFF603030 : 0xFF402020);
        g.text(GuiUtil.font(), Component.literal("x"), sx + 2, getY() + 1, 0xFFFF7777, false);
        if (hovered) {
            g.outline(sx - 1, getY() - 1, CELL + 1, CELL + 1, StyleManager.get().accentColor());
            g.setTooltipForNextFrame(GuiUtil.font(), Component.translatable("gui.format.strip"), mouseX, mouseY);
        }
    }

    private int stripX() {
        return getX() + CODES.length * CELL + 2;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!visible || !isMouseOver(event.x(), event.y())) return false;
        if (GuiUtil.inside(event.x(), event.y(), stripX(), getY(), CELL, CELL)) {
            // Strips every color and format code from the field (its responder applies it).
            EditBox target = screen.lastTextField();
            if (target != null) {
                target.setValue(stripCodes(target.getValue()));
                screen.setFocused(target);
            }
            return true;
        }
        int i = (int) ((event.x() - getX()) / CELL);
        if (i < 0 || i >= CODES.length) return false;
        EditBox target = screen.lastTextField();
        if (target != null) {
            target.insertText("&" + TextFormat.codeChar(CODES[i]));
            screen.setFocused(target);
        }
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
