package infinityitemeditor.gui.window;

import infinityitemeditor.gui.ParentScreen;
import infinityitemeditor.gui.window.WindowGeometry.Cursor;
import infinityitemeditor.gui.window.WindowGeometry.Size;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A screen that holds windows (the original's WindowManagerScreen / WindowScreen). The window
 * clicked last comes to the front; windows keep their place and size when the game window is
 * resized, clamped to fit.
 */
public abstract class WindowManagerScreen extends ParentScreen {
    /** Front window last. */
    protected final List<WindowWidget> windows = new ArrayList<>();
    private @Nullable WindowWidget dragging;

    protected WindowManagerScreen(Component title, @Nullable Screen parent) {
        super(title, parent);
    }

    protected WindowWidget addWindow(WindowWidget window) {
        // Closing a window also closes the windows opened from it.
        window.setCloseable(w -> {
            windows.removeAll(w.withDescendants());
            if (w.parent != null) w.parent.children.remove(w);
        });
        windows.add(window);
        return window;
    }

    /** Adds a window opened from another one (the original's nested child windows). */
    protected WindowWidget addChildWindow(WindowWidget parent, WindowWidget child) {
        child.parent = parent;
        parent.children.add(child);
        return addWindow(child);
    }

    protected Size screenSize() {
        return new Size(width, height - 28);
    }

    @Override
    protected void init() {
        for (WindowWidget w : windows) w.setScreenSize(screenSize());
    }

    private @Nullable WindowWidget windowAt(double mx, double my) {
        for (int i = windows.size() - 1; i >= 0; i--) {
            if (windows.get(i).isMouseOver(mx, my)) return windows.get(i);
        }
        return null;
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        WindowWidget front = windows.isEmpty() ? null : windows.getLast();
        for (WindowWidget w : new ArrayList<>(windows)) {
            boolean top = w == windowAt(mouseX, mouseY);
            w.extract(g, top ? mouseX : -1000, top ? mouseY : -1000, w == front);
        }
        WindowWidget hovered = dragging != null ? dragging : windowAt(mouseX, mouseY);
        Cursor cursor = hovered != null ? hovered.cursorAt(mouseX, mouseY) : null;
        if (cursor != null) g.requestCursor(cursor.type());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        WindowWidget w = windowAt(event.x(), event.y());
        if (w == null) return false;
        windows.remove(w);
        windows.add(w);
        if (w.mouseClicked(event.x(), event.y(), event.button())) {
            dragging = windows.contains(w) ? w : null;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging != null) {
            dragging.mouseReleased();
            dragging = null;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging != null && dragging.mouseDragged(event.x(), event.y())) return true;
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        WindowWidget w = windowAt(mouseX, mouseY);
        if (w != null && w.mouseScrolled(mouseX, mouseY, scrollY)) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
