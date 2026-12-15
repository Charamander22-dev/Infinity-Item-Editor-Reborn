package infinityitemeditor.tooltip;

import infinityitemeditor.gui.GuiUtil;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.item.ItemStack;

/** Draws a {@link ContainerPreview}: a slot grid, tinted with the shulker box color when set. */
public record ClientContainerPreview(ContainerPreview preview) implements ClientTooltipComponent {
    private static final int SLOT = 18;
    private static final int PAD = 3;

    @Override
    public int getHeight(Font font) {
        return preview.rows() * SLOT + PAD * 2 + 2;
    }

    @Override
    public int getWidth(Font font) {
        return ContainerPreview.COLUMNS * SLOT + PAD * 2;
    }

    @Override
    public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
        int width = getWidth(font), height = getHeight(font) - 2;
        int base = preview.tint() < 0 ? 0xC6C6C6 : preview.tint();
        int panel = 0xFF000000 | GuiUtil.lerpColor(0xFF000000 | base, 0xFFC6C6C6, preview.tint() < 0 ? 0 : 0.35f) & 0xFFFFFF;
        g.fill(x, y, x + width, y + height, panel);
        g.outline(x, y, width, height, 0xFF373737);
        for (int i = 0; i < preview.items().size(); i++) {
            int sx = x + PAD + (i % ContainerPreview.COLUMNS) * SLOT;
            int sy = y + PAD + (i / ContainerPreview.COLUMNS) * SLOT;
            g.fill(sx, sy, sx + SLOT, sy + SLOT, 0xFF373737);
            g.fill(sx + 1, sy + 1, sx + SLOT, sy + SLOT, 0xFFFFFFFF);
            g.fill(sx + 1, sy + 1, sx + SLOT - 1, sy + SLOT - 1, 0xFF8B8B8B);
            ItemStack stack = preview.items().get(i);
            if (!stack.isEmpty()) {
                g.item(stack, sx + 1, sy + 1);
                g.itemDecorations(font, stack, sx + 1, sy + 1);
            }
        }
    }
}
