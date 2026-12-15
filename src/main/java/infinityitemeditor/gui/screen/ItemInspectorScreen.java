package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.widget.ScrollList;
import infinityitemeditor.gui.widget.StyledButton;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;

/** Read-only view of an item: its full tooltip and its complete data as a tree. */
public class ItemInspectorScreen extends ItemEditScreen {
    private ScrollList<FormattedCharSequence> tooltipList;
    private ScrollList<FormattedCharSequence> dataList;

    public ItemInspectorScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.iteminspector"), parent, session);
    }

    @Override
    protected void init() {
        previewX = 12;
        previewY = 22;
        int listTop = listTop();
        int half = (width - 30) / 2;
        tooltipList = add(new ScrollList<>(10, listTop, half, height - listTop - 30, 10,
                (g, line, i, x, y, w, h, hovered, mx, my) -> g.text(font, line, x + 2, y + 1, 0xFFFFFFFF), null));
        dataList = add(new ScrollList<>(20 + half, listTop, half, height - listTop - 30, 10,
                (g, line, i, x, y, w, h, hovered, mx, my) -> g.text(font, line, x + 2, y + 1, 0xFFFFFFFF), null));
        refresh();
        backButton(width / 2 - 50, height - 24, 100);
        add(StyledButton.of(Math.max(50, bigX() - 130), 30, 120, 20, Component.translatable("gui.iteminspector.copysnbt"), () -> {
            minecraft.keyboardHandler.setClipboard(ItemData.toSnbt(stack()));
            showOk(Component.translatable("gui.main.copied"));
        }));
    }

    private void refresh() {
        List<FormattedCharSequence> tooltip = new ArrayList<>();
        try {
            List<Component> lines = stack().getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.ADVANCED);
            for (Component line : lines) {
                tooltip.addAll(font.split(line, tooltipList.getWidth() - 12));
            }
        } catch (RuntimeException e) {
            tooltip.add(Component.literal("Tooltip failed: " + e.getMessage()).withStyle(ChatFormatting.RED).getVisualOrderText());
        }
        tooltipList.setEntries(tooltip);

        List<FormattedCharSequence> data = new ArrayList<>();
        // The item's SNBT, one tag per line, in the NBT colors (as the 1.16 inspector showed it).
        for (String rawLine : ItemData.toPrettySnbt(ItemData.toTag(stack())).split("\n")) {
            data.addAll(font.split(ItemData.highlightSnbt(rawLine), dataList.getWidth() - 12));
        }
        dataList.setEntries(data);
    }

    @Override
    protected void extractContentAbove(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        g.text(font, stack().getHoverName(), 50, 26, 0xFFFFFFFF);
        g.text(font, Component.literal(ItemData.itemId(stack().getItem())).withStyle(ChatFormatting.GRAY), 50, 38, 0xFFFFFFFF);
        g.text(font, Component.translatable("gui.iteminspector.tooltip"), 12, listTop() - 10, 0xFFA0A0A0);
        g.text(font, Component.translatable("gui.iteminspector.data"), 22 + tooltipList.getWidth(), listTop() - 10, 0xFFA0A0A0);
        // The 1.16 inspector's big item: up to 10x, turned on both axes by dragging (drawn as a
        // squash on each axis, since the GUI is flat). Right-click puts it back.
        int scale = bigScale(), size = 16 * scale;
        int bx = bigX(), by = bigY();
        infinityitemeditor.gui.style.StyleManager.get().slot(g, bx - 2, by - 2, size + 4, draggingBig);
        float turnX = squash((float) Math.cos(Math.toRadians(yaw)));
        float turnY = squash((float) Math.cos(Math.toRadians(pitch)));
        g.pose().pushMatrix();
        g.pose().translate(bx + size / 2f, by + size / 2f);
        g.pose().scale(scale * turnX, scale * turnY);
        g.item(stack(), -8, -8);
        g.pose().popMatrix();
        if (infinityitemeditor.gui.GuiUtil.inside(mouseX, mouseY, bx, by, size, size) && !draggingBig) {
            g.setTooltipForNextFrame(font, Component.translatable("gui.iteminspector.drag"), mouseX, mouseY);
        }
    }

    private static float squash(float t) {
        return Math.abs(t) < 0.05f ? Math.copySign(0.05f, t == 0 ? 1 : t) : t;
    }

    private double yaw, pitch;
    private boolean draggingBig;

    /** Up to 10x as in 1.16, taking at most a third of the screen's height. */
    private int bigScale() {
        return Math.max(2, Math.min(10, height / 3 / 16));
    }

    private int bigX() {
        return width - 16 * bigScale() - 12;
    }

    private int bigY() {
        return 20;
    }

    /** The lists start below the big item. */
    private int listTop() {
        return Math.max(62, bigY() + 16 * bigScale() + 16);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        int size = 16 * bigScale();
        if (infinityitemeditor.gui.GuiUtil.inside(event.x(), event.y(), bigX(), bigY(), size, size)) {
            if (event.button() == 1) {
                yaw = 0;
                pitch = 0;
            } else {
                draggingBig = true;
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        if (draggingBig) {
            yaw = (yaw + dx * 3) % 360;
            pitch = (pitch + dy * 3) % 360;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        draggingBig = false;
        return super.mouseReleased(event);
    }
}
