package infinityitemeditor.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A screen drawn with the mouse position, on every Minecraft version (26.3 here). */
public abstract class CompatScreen extends Screen {
    protected CompatScreen(Component title) {
        super(title);
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        extractScreen(g, mouseX, mouseY, partialTick);
    }

    /** Draws the screen; by default only its widgets. */
    protected void extractScreen(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        extractWidgets(g, mouseX, mouseY, partialTick);
    }

    /** Draws the widgets, as vanilla does. */
    protected final void extractWidgets(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }
}
