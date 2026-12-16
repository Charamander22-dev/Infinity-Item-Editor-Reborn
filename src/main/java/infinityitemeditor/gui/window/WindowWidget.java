package infinityitemeditor.gui.window;

import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.core.Maths;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.window.WindowGeometry.Constraints;
import infinityitemeditor.gui.window.WindowGeometry.Cursor;
import infinityitemeditor.gui.window.WindowGeometry.EdgeInsets;
import infinityitemeditor.gui.window.WindowGeometry.ResizeEdge;
import infinityitemeditor.gui.window.WindowGeometry.Size;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import infinityitemeditor.compat.McCompat;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A movable, resizable window with a title bar and an optional close button (the original's
 * WindowWidget). Drag the title bar to move it, drag an edge or corner to resize it; the mouse
 * cursor changes over the edges. What is inside is drawn by its {@link Content}, which can scroll.
 */
public class WindowWidget {
    public static final Identifier CLOSE_ICON = Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, "textures/gui/close.png");
    public static final int TITLEBAR_HEIGHT = 15;
    public static final int RESIZE_HOVER_MARGIN = 3;

    /** What a window shows. Coordinates are absolute; the window clips to its inside. */
    public interface Content {
        /** Draws the content; returns its full height, for scrolling. */
        int draw(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, int scroll, int mouseX, int mouseY);

        default boolean click(double mouseX, double mouseY, int button, int x, int y, int w, int h, int scroll) {
            return false;
        }
    }

    public int x, y, width, height;
    /** The window this one was opened from: children move with it and close with it. */
    public @Nullable WindowWidget parent;
    public final java.util.List<WindowWidget> children = new java.util.ArrayList<>();
    public Component title;
    public @Nullable Integer color;
    public int backgroundColor = 0x99000000;
    public EdgeInsets insets = EdgeInsets.ZERO;
    public Constraints sizeConstraints = new Constraints(50, 2000, 50, 2000);
    public boolean showTitleBar = true;
    public boolean canMove = true;
    public boolean canResize = true;
    public boolean canClipScreenBorder = false;
    private Size screenSize;
    private final Content content;
    private @Nullable Consumer<WindowWidget> closeCallback;
    private int scroll, contentHeight;
    private boolean moving, resizing;
    private @Nullable ResizeEdge resizeEdge;
    private int dragOffsetX, dragOffsetY;

    public WindowWidget(int x, int y, int width, int height, Component title, Size screenSize, Content content) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.title = title;
        this.screenSize = screenSize;
        this.content = content;
        clampPosition();
    }

    public void setCloseable(Consumer<WindowWidget> callback) {
        this.closeCallback = callback;
    }

    public void setScreenSize(Size size) {
        this.screenSize = size;
        width = Math.min(width, Math.max(sizeConstraints.minWidth(), size.width() - insets.left() - insets.right()));
        height = Math.min(height, Math.max(sizeConstraints.minHeight(), size.height() - insets.top() - insets.bottom()));
        clampPosition();
    }

    public boolean isMouseOver(double mx, double my) {
        return GuiUtil.inside(mx, my, x - RESIZE_HOVER_MARGIN, y - RESIZE_HOVER_MARGIN, width + 2 * RESIZE_HOVER_MARGIN, height + 2 * RESIZE_HOVER_MARGIN);
    }

    public @Nullable ResizeEdge getResizeEdge(double mouseX, double mouseY) {
        int m = RESIZE_HOVER_MARGIN, d = 2 * m;
        boolean left = GuiUtil.inside(mouseX, mouseY, x - m, y - m, d, height + d);
        boolean right = GuiUtil.inside(mouseX, mouseY, x + width - m, y - m, d, height + d);
        boolean top = GuiUtil.inside(mouseX, mouseY, x - m, y - m, width + d, d);
        boolean bottom = GuiUtil.inside(mouseX, mouseY, x - m, y + height - m, width + d, d);
        return ResizeEdge.byEdges(left, right, top, bottom);
    }

    private int innerY() {
        return y + 1 + (showTitleBar ? TITLEBAR_HEIGHT - 1 : 0);
    }

    private int innerH() {
        return height - 2 - (showTitleBar ? TITLEBAR_HEIGHT - 1 : 0);
    }

    public boolean mouseClicked(double mx, double my, int button) {
        resizeEdge = canResize ? getResizeEdge(mx, my) : null;
        if (resizeEdge != null) {
            startDragging(mx, my);
            resizing = true;
            return true;
        }
        if (!GuiUtil.inside(mx, my, x, y, width, height)) return false;
        if (showTitleBar && GuiUtil.inside(mx, my, x, y, width, TITLEBAR_HEIGHT)) {
            if (closeCallback != null && GuiUtil.inside(mx, my, x + width - 14, y + 1, 13, 13)) {
                closeCallback.accept(this);
                return true;
            }
            if (canMove) {
                startDragging(mx, my);
                moving = true;
            }
            return true;
        }
        content.click(mx, my, button, x + 1, innerY(), width - 2, innerH(), scroll);
        return true;
    }

    private void startDragging(double mx, double my) {
        dragOffsetX = (int) mx - x;
        dragOffsetY = (int) my - y;
    }

    public void mouseReleased() {
        moving = false;
        resizing = false;
        resizeEdge = null;
    }

    public boolean mouseDragged(double mouseX, double mouseY) {
        int mx = (int) mouseX, my = (int) mouseY;
        Constraints c = sizeConstraints == null ? Constraints.NONE : sizeConstraints;
        if (resizing && resizeEdge != null) {
            if (resizeEdge.left()) {
                int right = x + width;
                x = Maths.clamp(mx, right - c.maxWidth(), right - c.minWidth());
                if (!canClipScreenBorder) x = Math.max(x, insets.left());
                width = right - x;
            } else if (resizeEdge.right()) {
                width = Maths.clamp(mx - x, c.minWidth(), Math.min(c.maxWidth(), screenSize.width() - insets.right() - x));
            }
            if (resizeEdge.top()) {
                int bottom = y + height;
                y = Maths.clamp(my, bottom - c.maxHeight(), bottom - c.minHeight());
                if (!canClipScreenBorder) y = Math.max(y, insets.top());
                height = bottom - y;
            } else if (resizeEdge.bottom()) {
                height = Maths.clamp(my - y, c.minHeight(), Math.min(c.maxHeight(), screenSize.height() - insets.bottom() - y));
            }
            return true;
        }
        if (moving) {
            int oldX = x, oldY = y;
            x = mx - dragOffsetX;
            y = my - dragOffsetY;
            clampPosition();
            moveChildren(x - oldX, y - oldY);
            return true;
        }
        return false;
    }

    private void moveChildren(int dx, int dy) {
        if (dx == 0 && dy == 0) return;
        for (WindowWidget child : children) {
            child.x += dx;
            child.y += dy;
            child.clampPosition();
            child.moveChildren(dx, dy);
        }
    }

    /** This window and every window opened from it, at any depth. */
    public java.util.List<WindowWidget> withDescendants() {
        java.util.List<WindowWidget> out = new java.util.ArrayList<>();
        out.add(this);
        for (WindowWidget child : children) out.addAll(child.withDescendants());
        return out;
    }

    public boolean mouseScrolled(double mx, double my, double amount) {
        if (!GuiUtil.inside(mx, my, x, y, width, height)) return false;
        scroll = Maths.clamp(scroll - (int) (amount * 10), 0, Math.max(0, contentHeight - innerH()));
        return true;
    }

    public void clampPosition() {
        if (canClipScreenBorder || screenSize == null) return;
        x = Maths.clamp(x, insets.left(), Math.max(insets.left(), screenSize.width() - insets.right() - width));
        y = Maths.clamp(y, insets.top(), Math.max(insets.top(), screenSize.height() - insets.bottom() - height));
    }

    /** The cursor to show for the mouse position, or null for the default. */
    public @Nullable Cursor cursorAt(double mx, double my) {
        if (resizing && resizeEdge != null) return resizeEdge.cursor;
        if (!canResize) return null;
        ResizeEdge edge = getResizeEdge(mx, my);
        return edge != null ? edge.cursor : null;
    }

    public void extract(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean active) {
        Font font = Minecraft.getInstance().font;
        var style = StyleManager.get();
        int frame = color != null ? color : (active ? style.accentColor() : style.mutedColor());
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, backgroundColor);
        g.outline(x, y, width, height, frame);
        if (showTitleBar) {
            g.fill(x + 10, y + TITLEBAR_HEIGHT - 1, x + width - 10, y + TITLEBAR_HEIGHT, frame);
            int titleRoom = width - (closeCallback != null ? 34 : 8);
            g.centeredText(font, GuiUtil.ellipsize(font, title, Math.max(10, titleRoom)), x + width / 2, y + TITLEBAR_HEIGHT - 11, frame);
            if (closeCallback != null) {
                int cx = x + width - 14, cy = y + 1;
                int closeColor = GuiUtil.inside(mouseX, mouseY, cx, cy, 13, 13) ? style.textColor() : frame;
                g.blit(McCompat.GUI_TEXTURED, CLOSE_ICON, cx, cy, 0, 0, 13, 13, 16, 16, closeColor);
            }
        }
        int ix = x + 1, iy = innerY(), iw = width - 2, ih = innerH();
        if (iw <= 0 || ih <= 0) return;
        g.enableScissor(ix, iy, ix + iw, iy + ih);
        contentHeight = content.draw(g, font, ix, iy, iw, ih, scroll, mouseX, mouseY);
        g.disableScissor();
        scroll = Maths.clamp(scroll, 0, Math.max(0, contentHeight - ih));
        if (contentHeight > ih) {
            int barH = Math.max(8, ih * ih / contentHeight);
            int barY = iy + (ih - barH) * scroll / Math.max(1, contentHeight - ih);
            g.fill(ix + iw - 2, barY, ix + iw, barY + barH, frame);
        }
    }
}
