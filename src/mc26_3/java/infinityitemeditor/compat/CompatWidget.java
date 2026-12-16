package infinityitemeditor.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** A widget drawn with the mouse position, on every Minecraft version (26.3 here). */
public abstract class CompatWidget extends AbstractWidget {
    protected CompatWidget(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    @Override
    protected final void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        extractWidget(g, mouseX, mouseY, partialTick);
    }

    protected abstract void extractWidget(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick);

    /** Hovered by the mouse or focused by the keyboard. */
    protected boolean highlighted() {
        return isHoveredOrFocused();
    }
}
