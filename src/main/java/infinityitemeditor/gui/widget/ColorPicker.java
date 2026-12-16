package infinityitemeditor.gui.widget;

import infinityitemeditor.compat.CompatWidget;
import infinityitemeditor.core.Maths;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.util.Color;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.IntConsumer;

/** A saturation/brightness square with a hue bar under it. Reports opaque RGB colors. */
public class ColorPicker extends CompatWidget {
    private static final int HUE_HEIGHT = 10;
    private static final int GAP = 4;
    private float hue, saturation, brightness;
    private final IntConsumer onChange;
    private int dragging; // 0 none, 1 square, 2 hue

    public ColorPicker(int x, int y, int w, int h, int rgb, IntConsumer onChange) {
        super(x, y, w, h, Component.empty());
        this.onChange = onChange;
        setColor(rgb);
    }

    public void setColor(int rgb) {
        float[] hsb = Color.RGBtoHSB(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF);
        // Keep the hue when the new color is grey, so the square does not jump to red.
        if (hsb[1] > 0) hue = hsb[0];
        saturation = hsb[1];
        brightness = hsb[2];
    }

    public int getColor() {
        return Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF;
    }

    private int squareHeight() {
        return height - HUE_HEIGHT - GAP;
    }

    @Override
    protected void extractWidget(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int sh = squareHeight();
        GuiUtil.saturationBrightness(g, getX(), getY(), width, sh, hue);
        g.outline(getX() - 1, getY() - 1, width + 2, sh + 2, 0xFF000000);
        int cx = getX() + Math.round(saturation * (width - 1));
        int cy = getY() + Math.round((1 - brightness) * (sh - 1));
        g.outline(cx - 2, cy - 2, 5, 5, brightness > 0.5f ? 0xFF000000 : 0xFFFFFFFF);

        int hy = getY() + sh + GAP;
        GuiUtil.hueBar(g, getX(), hy, width, HUE_HEIGHT);
        g.outline(getX() - 1, hy - 1, width + 2, HUE_HEIGHT + 2, 0xFF000000);
        int hx = getX() + Math.round(hue * (width - 1));
        g.fill(hx - 1, hy - 1, hx + 2, hy + HUE_HEIGHT + 1, 0xFFFFFFFF);
        g.outline(hx - 2, hy - 2, 5, HUE_HEIGHT + 4, 0xFF000000);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!visible || !isMouseOver(event.x(), event.y())) return false;
        dragging = event.y() < getY() + squareHeight() + GAP / 2.0 ? 1 : 2;
        update(event.x(), event.y());
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == 0) return false;
        update(event.x(), event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = 0;
        return false;
    }

    private void update(double mx, double my) {
        float fx = (float) Maths.clamp((mx - getX()) / (width - 1), 0, 1);
        if (dragging == 1) {
            saturation = fx;
            brightness = 1 - (float) Maths.clamp((my - getY()) / (squareHeight() - 1), 0, 1);
        } else if (dragging == 2) {
            hue = Math.min(fx, 0.9999f);
        }
        onChange.accept(getColor());
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
