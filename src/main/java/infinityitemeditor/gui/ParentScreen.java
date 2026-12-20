package infinityitemeditor.gui;

import infinityitemeditor.compat.CompatScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.StyledButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** A screen that returns to the screen that opened it. */
public abstract class ParentScreen extends CompatScreen {
    protected final @Nullable Screen parent;
    private @Nullable EditBox lastTextField;
    /** A status line shown at the bottom, such as an error from the last edit. */
    protected Component status = Component.empty();
    protected int statusColor = 0xFFFFFFFF;
    private long statusUntil;

    protected ParentScreen(Component title, @Nullable Screen parent) {
        super(title);
        this.parent = parent;
    }

    public @Nullable Screen getParent() {
        return parent;
    }

    public <T extends GuiEventListener & Renderable & NarratableEntry> T add(T widget) {
        return addRenderableWidget(widget);
    }

    public void open(Screen screen) {
        minecraft.gui.setScreen(screen);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void setFocused(@Nullable GuiEventListener focused) {
        super.setFocused(focused);
        if (focused instanceof EditBox box) {
            lastTextField = box;
        }
    }

    /** The text field that had focus last, for inserting formatting codes. */
    public @Nullable EditBox lastTextField() {
        return lastTextField != null && children().contains(lastTextField) ? lastTextField : null;
    }

    public void showError(String message) {
        showStatus(Component.literal(message), StyleManager.get().errorColor());
    }

    public void showOk(Component message) {
        showStatus(message, StyleManager.get().okColor());
    }

    public void showStatus(Component message, int color) {
        status = message;
        statusColor = color;
        statusUntil = System.currentTimeMillis() + 6000;
    }

    protected StyledButton backButton(int x, int y, int w) {
        return add(StyledButton.of(x, y, w, 20, Component.translatable("gui.main.back"), this::onClose));
    }

    @Override
    protected void extractScreen(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        StyleManager.get().update();
        StyleManager.get().backdrop(g, width, height);
        extractContentBehind(g, mouseX, mouseY, partialTick);
        extractWidgets(g, mouseX, mouseY, partialTick);
        g.centeredText(font, title, width / 2, 6, StyleManager.get().accentColor());
        if (!status.getString().isEmpty() && System.currentTimeMillis() < statusUntil) {
            int w = font.width(status);
            int y = height - 34;
            g.fill(width / 2 - w / 2 - 3, y - 2, width / 2 + w / 2 + 3, y + 10, 0xC0000000);
            g.centeredText(font, status, width / 2, y, statusColor);
        }
        extractContentAbove(g, mouseX, mouseY, partialTick);
    }

    /** Drawn after the background, before the widgets. */
    protected void extractContentBehind(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
    }

    /** Drawn after the widgets. */
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
    }
}
