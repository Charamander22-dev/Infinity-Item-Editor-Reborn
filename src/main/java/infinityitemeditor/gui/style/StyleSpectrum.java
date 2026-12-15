package infinityitemeditor.gui.style;

import infinityitemeditor.util.Color;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * The 1.16 Spectrum style: three colors walk around the color wheel together. The main color
 * starts at red, the inactive one at magenta (0xDD00DD) and the hovered one at orange (0xFF9900).
 * Frames are drawn in the widget's state color and every label in the main color.
 */
public class StyleSpectrum implements Style {
    /** The original shifted the hue one step every 5 frames; at 60 fps that is every 83 ms. */
    private static final long STEP_MS = 83L;

    private final Color main = new Color(0xFFFF0000);
    private final Color inactive = new Color(0xFFDD00DD);
    private final Color hovered = new Color(0xFFFF9900);
    private long lastStep = -1;

    @Override
    public Component name() {
        return Component.literal("Spectrum");
    }

    @Override
    public void update() {
        long step = Util.getMillis() / STEP_MS;
        if (lastStep < 0) lastStep = step;
        // Catch up after a pause, but never spin through more than one full wheel.
        long steps = Math.min(step - lastStep, 6 * 255);
        for (long i = 0; i < steps; i++) {
            main.hueShift();
            inactive.hueShift();
            hovered.hueShift();
        }
        lastStep = step;
    }

    private int fg(boolean isHovered, boolean active) {
        if (!active) return inactive.getInt();
        if (isHovered) return hovered.getInt();
        return main.getInt();
    }

    @Override
    public int textColor() {
        return 0xFFFFFFFF;
    }

    @Override
    public int mutedColor() {
        return 0xFFB0B0C0;
    }

    @Override
    public int accentColor() {
        return main.getInt();
    }

    @Override
    public void button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean isHovered, boolean active, boolean selected) {
        g.fill(x, y, x + w, y + h, !active ? 0xC0202020 : (isHovered ? 0xE0303040 : 0xC0101018));
        int frame = fg(isHovered, active);
        g.outline(x, y, w, h, frame);
        if (selected) {
            g.outline(x + 1, y + 1, w - 2, h - 2, frame);
        }
    }

    @Override
    public int buttonTextColor(boolean isHovered, boolean active, boolean selected) {
        // The original drew the label in the state color, then again in the main color on top.
        return main.getInt();
    }

    @Override
    public int tooltipBottomBorder() {
        return inactive.getInt();
    }

    @Override
    public boolean slider(GuiGraphicsExtractor g, int x, int y, int w, int h, double value, boolean isHovered, boolean active) {
        button(g, x, y, w, h, isHovered, active, false);
        // A 1 px handle in the main color.
        int hx = x + 1 + (int) ((w - 3) * value);
        g.fill(hx, y + 3, hx + 1, y + h - 3, main.getInt());
        return true;
    }

    @Override
    public void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xD0080810);
        g.outline(x, y, w, h, main.getInt());
    }

    @Override
    public void slot(GuiGraphicsExtractor g, int x, int y, int size, boolean isHovered) {
        g.fill(x, y, x + size, y + size, isHovered ? 0xC0404050 : 0xC0202028);
        g.outline(x, y, size, size, isHovered ? hovered.getInt() : main.getInt());
    }
}
