package infinityitemeditor.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Something drawn on the in-game HUD each frame. */
@FunctionalInterface
public interface HudDraw {
    void draw(GuiGraphicsExtractor g);
}
