package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ItemActions;
import infinityitemeditor.core.ItemData;
import infinityitemeditor.core.Maths;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.ParentScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.NumberSlider;
import infinityitemeditor.gui.widget.StyledButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tag explorer: a component template with an integer variable (%d or %s) is applied to the item
 * for every value in a range, and every variant that is valid is shown. Useful to browse damage
 * values, custom model data, map ids and so on. Click a variant to get it, Shift+click to drop it.
 */
public class TagExplorerScreen extends ParentScreen {
    /** Ctrl + wheel over the grid; 0 picks a size from the screen. */
    private static float zoom;
    private float itemScale = 1f;
    private int CELL = 20;
    private static String template = "{\"minecraft:damage\":%d}";
    private static int from = 0;
    private static int to = 63;

    private final ItemStack base;
    private EditBox field;
    private final List<ItemStack> results = new ArrayList<>();
    private final List<Integer> values = new ArrayList<>();
    private int invalid;
    private int scrollRow, gridX, gridY, cols, rows;

    public TagExplorerScreen(@Nullable Screen parent, ItemStack base) {
        super(Component.translatable("gui.tagexplorer"), parent);
        this.base = base.copy();
    }

    @Override
    protected void init() {
        int fieldW = Math.min(300, width - 20);
        int fy = 40;
        field = add(new EditBox(font, width / 2 - fieldW / 2, fy, fieldW, 20, Component.translatable("gui.tagexplorer")));
        field.setMaxLength(4096);
        field.setValue(template);
        field.setResponder(v -> template = v);
        int sw = (fieldW - 4) / 2;
        add(NumberSlider.ofInt(width / 2 - fieldW / 2, fy + 24, sw, 20, Component.translatable("gui.tagexplorer.from"), -64, 1024, from, v -> from = v));
        add(NumberSlider.ofInt(width / 2 - fieldW / 2 + sw + 4, fy + 24, sw, 20, Component.translatable("gui.tagexplorer.to"), -64, 1024, to, v -> to = v));
        add(StyledButton.of(width / 2 - 50, fy + 48, 100, 20, Component.translatable("gui.tagexplorer.explore"), this::explore));
        gridY = fy + 76;
        int areaW = width - 20, areaH = height - 30 - gridY;
        itemScale = GuiUtil.gridScale(zoom, areaW, areaH, 32, 400);
        CELL = GuiUtil.gridCell(itemScale);
        cols = Math.max(1, areaW / CELL);
        rows = Math.max(1, areaH / CELL);
        gridX = (width - cols * CELL) / 2;
        backButton(width / 2 - 50, height - 24, 100);
    }

    private void explore() {
        results.clear();
        values.clear();
        invalid = 0;
        scrollRow = 0;
        if (!template.contains("%d") && !template.contains("%s")) {
            showError("The template needs %d or %s for the number");
            return;
        }
        CompoundTag item = ItemData.toTag(base);
        int lo = Math.min(from, to), hi = Math.max(from, to);
        if (hi - lo > 4096) hi = lo + 4096;
        for (int i = lo; i <= hi; i++) {
            String snbt = template.replace("%d", Integer.toString(i)).replace("%s", Integer.toString(i));
            Optional<Tag> parsed = ItemData.parseSnbt(snbt).result();
            if (parsed.isEmpty() || !(parsed.get() instanceof CompoundTag patch)) {
                invalid++;
                continue;
            }
            CompoundTag copy = item.copy();
            CompoundTag components = copy.getCompoundOrEmpty("components").copy();
            components.merge(patch);
            copy.put("components", components);
            Optional<ItemStack> stack = ItemData.fromTag(copy).result();
            if (stack.isPresent() && !stack.get().isEmpty()) {
                results.add(stack.get());
                values.add(i);
            } else {
                invalid++;
            }
        }
        if (results.isEmpty()) showError("No valid variants (" + invalid + " invalid)");
        else showOk(Component.translatable("gui.tagexplorer.found", results.size(), invalid));
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        var style = StyleManager.get();
        g.centeredText(font, Component.translatable("gui.tagexplorer.help"), width / 2, 28, style.mutedColor());
        int maxRow = Math.max(0, (results.size() + cols - 1) / cols - rows);
        scrollRow = Maths.clamp(scrollRow, 0, maxRow);
        int start = scrollRow * cols;
        ItemStack hovered = null;
        Integer hoveredValue = null;
        for (int i = 0; i < rows * cols && start + i < results.size(); i++) {
            int x = gridX + (i % cols) * CELL, y = gridY + (i / cols) * CELL;
            boolean over = GuiUtil.inside(mouseX, mouseY, x, y, CELL, CELL);
            style.slot(g, x, y, CELL, over);
            GuiUtil.gridItem(g, results.get(start + i), x + 2, y + 2, itemScale, true);
            if (over) {
                hovered = results.get(start + i);
                hoveredValue = values.get(start + i);
            }
        }
        if (hovered != null) {
            List<Component> tip = new ArrayList<>(net.minecraft.client.gui.screens.Screen.getTooltipFromItem(minecraft, hovered));
            tip.add(Component.literal("= " + hoveredValue).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
            g.setComponentTooltipForNextFrame(font, tip, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (GuiUtil.inside(event.x(), event.y(), gridX, gridY, cols * CELL, rows * CELL)) {
            int col = (int) ((event.x() - gridX) / CELL), row = (int) ((event.y() - gridY) / CELL);
            int index = (scrollRow + row) * cols + col;
            if (index >= 0 && index < results.size()) {
                if (event.hasShiftDown()) ItemActions.drop(results.get(index));
                else ItemActions.give(results.get(index));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (GuiUtil.inside(mouseX, mouseY, gridX, gridY, cols * CELL, rows * CELL)) {
            if (GuiUtil.hasControlDown()) {
                int first = scrollRow * cols;
                zoom = Maths.clamp(itemScale + (float) Math.signum(scrollY) * 0.5f, 1f, 6f);
                rebuildWidgets();
                scrollRow = first / Math.max(1, cols);
                return true;
            }
            scrollRow -= (int) Math.signum(scrollY) * (GuiUtil.hasShiftDown() ? rows : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
