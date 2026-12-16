package infinityitemeditor.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.network.chat.Component;

/** A button drawn with the mouse position, on every Minecraft version (26.4 here). */
public abstract class CompatButton extends AbstractButton {
    protected CompatButton(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    @Override
    protected final void extractContents(GuiGraphicsExtractor g) {
        extractButton(g, g.mouseX(), g.mouseY(), g.partialTicks());
    }

    protected abstract void extractButton(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick);

    /** Hovered by the mouse or focused by the keyboard. */
    protected boolean highlighted() {
        return isHighlighted();
    }
}
