package infinityitemeditor.gui.style;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Modern dark-slate & warm-amber UI theme with smooth hover transitions, subtle bevel highlights,
 * gradient backdrop, and glowing amber accents.
 */
public class StyleModern implements Style {
    private static final int TEXT_PRIMARY = 0xFFF4F5EF;
    private static final int TEXT_MUTED = 0xFF939B93;
    private static final int ACCENT = 0xFFFFB347;
    private static final int ACCENT_HOVER = 0xFFFFD073;
    private static final int DANGER = 0xFFFF5F66;
    private static final int SUCCESS = 0xFF72D879;

    private static final int BACKDROP_TOP = 0xD80E1113;
    private static final int BACKDROP_BOTTOM = 0xE61D2020;
    private static final int BACKDROP_GLOW = 0x22FFB347;

    private static final int SURFACE = 0xE11D2428;
    private static final int SURFACE_HOVER = 0xF13B4546;
    private static final int SURFACE_SELECTED = 0xF12D3435;
    private static final int SURFACE_DISABLED = 0x92282D2F;
    private static final int BORDER = 0x7C68706A;
    private static final int BORDER_STRONG = 0xD7FFB347;
    private static final int HIGHLIGHT = 0x24FFFFFF;

    @Override
    public Component name() {
        return Component.literal("Modern");
    }

    @Override
    public int textColor() {
        return TEXT_PRIMARY;
    }

    @Override
    public int mutedColor() {
        return TEXT_MUTED;
    }

    @Override
    public int accentColor() {
        return ACCENT;
    }

    @Override
    public int errorColor() {
        return DANGER;
    }

    @Override
    public int okColor() {
        return SUCCESS;
    }

    @Override
    public void backdrop(GuiGraphicsExtractor g, int width, int height) {
        g.fillGradient(0, 0, width, height, BACKDROP_TOP, BACKDROP_BOTTOM);
        g.fillGradient(0, 0, width, Math.min(48, height / 4), BACKDROP_GLOW, 0x00FFB347);
    }

    @Override
    public void button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hovered, boolean active, boolean selected) {
        button(g, x, y, w, h, hovered, active, selected, hovered ? 1f : 0f);
    }

    @Override
    public void button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hovered, boolean active, boolean selected, float hoverAmount) {
        float t = active ? Math.clamp(hoverAmount, 0f, 1f) : 0f;
        int baseBg = !active ? SURFACE_DISABLED : (selected ? SURFACE_SELECTED : SURFACE);
        int bg = lerpColor(baseBg, SURFACE_HOVER, t);
        g.fill(x, y, x + w, y + h, bg);
        if (active) {
            g.fill(x + 1, y + 1, x + w - 1, y + 2, HIGHLIGHT);
        }
        int border = !active ? 0x48404646 : lerpColor(selected ? BORDER_STRONG : BORDER, ACCENT_HOVER, t);
        g.outline(x, y, w, h, border);
        if (selected || t > 0.05f) {
            int barAlpha = (int) (Math.max(selected ? 1f : 0f, t) * 255) & 0xFF;
            int barColor = (barAlpha << 24) | (ACCENT & 0x00FFFFFF);
            g.fill(x + 1, y + 2, x + 3, y + h - 2, barColor);
        }
    }

    @Override
    public int buttonTextColor(boolean hovered, boolean active, boolean selected) {
        if (!active) return TEXT_MUTED;
        if (hovered) return ACCENT_HOVER;
        if (selected) return ACCENT;
        return TEXT_PRIMARY;
    }

    @Override
    public int tooltipBottomBorder() {
        return ACCENT;
    }

    @Override
    public boolean slider(GuiGraphicsExtractor g, int x, int y, int w, int h, double value, boolean hovered, boolean active) {
        g.fill(x, y, x + w, y + h, active ? SURFACE : SURFACE_DISABLED);
        int fillW = (int) Math.round((w - 2) * Math.clamp(value, 0.0, 1.0));
        if (fillW > 0) {
            g.fill(x + 1, y + 1, x + 1 + fillW, y + h - 1, hovered ? 0x55FFB347 : 0x38FFB347);
        }
        g.outline(x, y, w, h, hovered ? ACCENT_HOVER : BORDER);
        int hx = x + 1 + (int) ((w - 4) * Math.clamp(value, 0.0, 1.0));
        g.fill(hx, y + 2, hx + 2, y + h - 2, hovered ? ACCENT_HOVER : ACCENT);
        return true;
    }

    @Override
    public void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xD814181B);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, HIGHLIGHT);
        g.outline(x, y, w, h, BORDER);
    }

    @Override
    public void slot(GuiGraphicsExtractor g, int x, int y, int size, boolean hovered) {
        g.fill(x, y, x + size, y + size, hovered ? 0xF02B3336 : 0xE0121719);
        g.outline(x, y, size, size, hovered ? ACCENT : BORDER);
    }

    private static int lerpColor(int a, int b, float t) {
        if (t <= 0f) return a;
        if (t >= 1f) return b;
        int aa = (a >>> 24) & 0xFF, ar = (a >>> 16) & 0xFF, ag = (a >>> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >>> 16) & 0xFF, bg = (b >>> 8) & 0xFF, bb = b & 0xFF;
        return ((int) Mth.lerp(t, aa, ba) << 24)
                | ((int) Mth.lerp(t, ar, br) << 16)
                | ((int) Mth.lerp(t, ag, bg) << 8)
                | (int) Mth.lerp(t, ab, bb);
    }
}
