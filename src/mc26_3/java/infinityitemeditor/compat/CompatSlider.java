package infinityitemeditor.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

/** A slider drawn with the mouse position, on every Minecraft version (26.3 here). */
public abstract class CompatSlider extends AbstractSliderButton {
    protected CompatSlider(int x, int y, int width, int height, Component message, double value) {
        super(x, y, width, height, message, value);
    }

    @Override
    public final void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        extractSlider(g, mouseX, mouseY, partialTick);
    }

    /** Draws the slider; by default as vanilla does. */
    protected void extractSlider(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        extractVanillaSlider(g, mouseX, mouseY, partialTick);
    }

    protected final void extractVanillaSlider(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractWidgetRenderState(g, mouseX, mouseY, partialTick);
    }

    /** Hovered by the mouse or focused by the keyboard. */
    protected boolean highlighted() {
        return isHoveredOrFocused();
    }
}
