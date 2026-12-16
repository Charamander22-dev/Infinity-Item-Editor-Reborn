package infinityitemeditor.gui.widget;

import infinityitemeditor.compat.CompatWidget;
import infinityitemeditor.core.Maths;
import infinityitemeditor.gui.style.StyleManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/** A scrolling list of rows of equal height. */
public class ScrollList<T> extends CompatWidget {
    public interface RowRenderer<T> {
        void render(GuiGraphicsExtractor g, T entry, int index, int x, int y, int w, int h, boolean hovered, int mouseX, int mouseY);
    }

    public interface ClickHandler<T> {
        void click(T entry, int index, MouseButtonEvent event, double localX);
    }

    private static final int SCROLLBAR = 4;
    private final int rowHeight;
    private final RowRenderer<T> renderer;
    private final ClickHandler<T> clickHandler;
    private List<T> entries = new ArrayList<>();
    private double scroll;
    private boolean draggingBar;
    private boolean drawPanel = true;

    public ScrollList(int x, int y, int w, int h, int rowHeight, RowRenderer<T> renderer, ClickHandler<T> clickHandler) {
        super(x, y, w, h, Component.empty());
        this.rowHeight = rowHeight;
        this.renderer = renderer;
        this.clickHandler = clickHandler;
    }

    public ScrollList<T> noPanel() {
        drawPanel = false;
        return this;
    }

    public void setEntries(List<T> entries) {
        this.entries = new ArrayList<>(entries);
        clampScroll();
    }

    public List<T> entries() {
        return entries;
    }

    public double getScroll() {
        return scroll;
    }

    public void setScroll(double scroll) {
        this.scroll = scroll;
        clampScroll();
    }

    private int contentHeight() {
        return entries.size() * rowHeight;
    }

    private int maxScroll() {
        return Math.max(0, contentHeight() - (height - 4));
    }

    private void clampScroll() {
        scroll = Maths.clamp(scroll, 0, maxScroll());
    }

    private int rowAt(double mouseY) {
        double local = mouseY - getY() - 2 + scroll;
        if (local < 0) return -1;
        int row = (int) (local / rowHeight);
        return row < entries.size() ? row : -1;
    }

    /** The width the rows are drawn at (the list minus its border and scrollbar). */
    public int rowWidth() {
        return width - 4 - (maxScroll() > 0 ? SCROLLBAR + 1 : 0);
    }

    @Override
    protected void extractWidget(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (drawPanel) {
            StyleManager.get().panel(g, getX(), getY(), width, height);
        }
        int rowWidth = rowWidth();
        g.enableScissor(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1);
        int first = Math.max(0, (int) (scroll / rowHeight));
        int hoveredRow = isMouseOver(mouseX, mouseY) ? rowAt(mouseY) : -1;
        for (int i = first; i < entries.size(); i++) {
            int rowY = getY() + 2 + i * rowHeight - (int) scroll;
            if (rowY > getY() + height) break;
            renderer.render(g, entries.get(i), i, getX() + 2, rowY, rowWidth, rowHeight, i == hoveredRow, mouseX, mouseY);
        }
        g.disableScissor();
        if (maxScroll() > 0) {
            int barX = getX() + width - SCROLLBAR - 2;
            int trackH = height - 4;
            int thumbH = Math.max(10, (int) (trackH * (trackH / (float) contentHeight())));
            int thumbY = getY() + 2 + (int) ((trackH - thumbH) * (scroll / maxScroll()));
            g.fill(barX, getY() + 2, barX + SCROLLBAR, getY() + 2 + trackH, 0x80000000);
            g.fill(barX, thumbY, barX + SCROLLBAR, thumbY + thumbH, 0xFFA0A0A0);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!visible || !active || !isMouseOver(event.x(), event.y())) return false;
        if (maxScroll() > 0 && event.x() >= getX() + width - SCROLLBAR - 3) {
            draggingBar = true;
            dragTo(event.y());
            return true;
        }
        int row = rowAt(event.y());
        if (row >= 0 && clickHandler != null) {
            clickHandler.click(entries.get(row), row, event, event.x() - getX() - 2);
        }
        return true;
    }

    private void dragTo(double mouseY) {
        double t = (mouseY - getY() - 2) / (height - 4);
        scroll = t * maxScroll();
        clampScroll();
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingBar) {
            dragTo(event.y());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingBar = false;
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!isMouseOver(mouseX, mouseY)) return false;
        scroll -= scrollY * rowHeight * 2;
        clampScroll();
        return true;
    }

    /** The entry under the mouse, or null. */
    public T hovered(double mouseX, double mouseY) {
        if (!isMouseOver(mouseX, mouseY)) return null;
        int row = rowAt(mouseY);
        return row >= 0 ? entries.get(row) : null;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
