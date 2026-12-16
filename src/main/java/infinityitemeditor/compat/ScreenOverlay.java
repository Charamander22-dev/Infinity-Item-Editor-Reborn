package infinityitemeditor.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Something drawn over a screen after it, with the mouse position. */
@FunctionalInterface
public interface ScreenOverlay {
    void draw(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY);
}
