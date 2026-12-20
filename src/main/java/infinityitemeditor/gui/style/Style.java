package infinityitemeditor.gui.style;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** How the editor's own widgets and panels look. */
public interface Style {
    Component name();

    /** Text color of labels. */
    int textColor();

    /** Text color of secondary labels. */
    int mutedColor();

    /** Accent color for highlighted text, selections and outlines. */
    int accentColor();

    /** Color of error text. */
    default int errorColor() {
        return 0xFFFF5555;
    }

    /** Color of success text. */
    default int okColor() {
        return 0xFF55FF55;
    }

    void button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hovered, boolean active, boolean selected);

    /** Animated button draw with smooth hover progress (0 to 1). */
    default void button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hovered, boolean active, boolean selected, float hoverAmount) {
        button(g, x, y, w, h, hovered, active, selected);
    }

    /** Optional full-screen backdrop drawn behind editor widgets. */
    default void backdrop(GuiGraphicsExtractor g, int width, int height) {
    }

    int buttonTextColor(boolean hovered, boolean active, boolean selected);

    /** A panel behind a group of widgets. */
    void panel(GuiGraphicsExtractor g, int x, int y, int w, int h);

    /** An item slot frame. */
    void slot(GuiGraphicsExtractor g, int x, int y, int size, boolean hovered);

    /**
     * Draws a slider (track, handle and nothing else); returns false to use the vanilla
     * slider sprites instead. {@code value} is the handle position from 0 to 1.
     */
    default boolean slider(GuiGraphicsExtractor g, int x, int y, int w, int h, double value, boolean hovered, boolean active) {
        return false;
    }

    /** Color of a styled tooltip's bottom border: the style's inactive color, as in 1.16. */
    default int tooltipBottomBorder() {
        return buttonTextColor(false, false, false);
    }

    /** Called every frame for animated styles. */
    default void update() {
    }
}
