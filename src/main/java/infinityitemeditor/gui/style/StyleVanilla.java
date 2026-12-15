package infinityitemeditor.gui.style;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class StyleVanilla implements Style {
    private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier BUTTON_DISABLED = Identifier.withDefaultNamespace("widget/button_disabled");
    private static final Identifier BUTTON_HIGHLIGHTED = Identifier.withDefaultNamespace("widget/button_highlighted");

    @Override
    public Component name() {
        return Component.literal("Vanilla");
    }

    @Override
    public int textColor() {
        return 0xFFFFFFFF;
    }

    @Override
    public int mutedColor() {
        return 0xFFA0A0A0;
    }

    @Override
    public int accentColor() {
        return 0xFFFFFF55;
    }

    @Override
    public void button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hovered, boolean active, boolean selected) {
        Identifier sprite = !active ? BUTTON_DISABLED : (hovered ? BUTTON_HIGHLIGHTED : BUTTON);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, w, h);
        if (selected) {
            g.outline(x, y, w, h, 0xFFFFFF55);
        }
    }

    @Override
    public int buttonTextColor(boolean hovered, boolean active, boolean selected) {
        if (!active) return 0xFFA0A0A0;
        if (selected) return 0xFFFFFF55;
        return hovered ? 0xFFFFFFA0 : 0xFFFFFFFF;
    }

    @Override
    public void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xC0101010);
        g.outline(x, y, w, h, 0xFF606060);
    }

    @Override
    public void slot(GuiGraphicsExtractor g, int x, int y, int size, boolean hovered) {
        g.fill(x, y, x + size, y + size, 0xFF8B8B8B);
        g.fill(x, y, x + size - 1, y + 1, 0xFF373737);
        g.fill(x, y, x + 1, y + size - 1, 0xFF373737);
        g.fill(x + 1, y + size - 1, x + size, y + size, 0xFFFFFFFF);
        g.fill(x + size - 1, y + 1, x + size, y + size, 0xFFFFFFFF);
        if (hovered) {
            g.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0x80FFFFFF);
        }
    }
}
