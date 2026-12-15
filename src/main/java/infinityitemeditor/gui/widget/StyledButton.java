package infinityitemeditor.gui.widget;

import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.style.Style;
import infinityitemeditor.gui.style.StyleManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** A button drawn with the active style. The action receives the input, so it can check Shift. */
public class StyledButton extends AbstractButton {
    protected Consumer<InputWithModifiers> action;
    protected boolean selected;

    public StyledButton(int x, int y, int w, int h, Component text, Consumer<InputWithModifiers> action) {
        super(x, y, w, h, text);
        this.action = action;
    }

    public static StyledButton of(int x, int y, int w, int h, Component text, Runnable action) {
        return new StyledButton(x, y, w, h, text, input -> action.run());
    }

    public StyledButton tooltip(Component text) {
        setTooltip(Tooltip.create(text));
        return this;
    }

    public StyledButton active(boolean active) {
        this.active = active;
        return this;
    }

    public StyledButton selected(boolean selected) {
        this.selected = selected;
        return this;
    }

    public boolean isSelected() {
        return selected;
    }

    /** A dimmed label: the button works, but its editor is not normally used by the item. */
    protected boolean dimmed;

    public StyledButton dimmed(boolean dimmed) {
        this.dimmed = dimmed;
        return this;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        if (action != null) action.accept(input);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        Style style = StyleManager.get();
        boolean hovered = isHoveredOrFocused();
        style.button(g, getX(), getY(), getWidth(), getHeight(), hovered, active, selected);
        extractLabel(g, style, hovered);
    }

    protected void extractLabel(GuiGraphicsExtractor g, Style style, boolean hovered) {
        var font = GuiUtil.font();
        var text = GuiUtil.ellipsize(font, getMessage(), getWidth() - 6);
        int color = dimmed && !hovered ? style.mutedColor() : style.buttonTextColor(hovered, active, selected);
        int textX = getX() + (getWidth() - font.width(text)) / 2;
        g.text(font, text, textX, getY() + (getHeight() - 8) / 2, color);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
