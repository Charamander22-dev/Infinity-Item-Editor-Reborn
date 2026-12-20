package infinityitemeditor.gui.screen;

import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.ParentScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.StyledButton;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Full player inventory picker (27 main slots + 9 hotbar slots + offhand).
 * Click any slot to pick a copy of that exact item (with all custom NBT/components/player head skins).
 */
public class InventoryPickerScreen extends ParentScreen {
    private static final int SLOT = 20;
    private static final int COLS = 9;
    private final Consumer<ItemStack> onPick;
    private int gridX, mainY, hotbarY, offhandX;

    public InventoryPickerScreen(@Nullable Screen parent, Consumer<ItemStack> onPick) {
        super(Component.literal("Pick Item from Inventory"), parent);
        this.onPick = onPick;
    }

    @Override
    protected void init() {
        gridX = width / 2 - (COLS * SLOT) / 2;
        mainY = height / 2 - 46;
        hotbarY = mainY + 3 * SLOT + 10;
        offhandX = gridX + COLS * SLOT + 10;
        add(StyledButton.of(width / 2 - 45, hotbarY + SLOT + 14, 90, 20, Component.translatable("gui.cancel"), this::onClose));
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        var style = StyleManager.get();
        int panelW = COLS * SLOT + 44;
        int panelH = 4 * SLOT + 32;
        style.panel(g, gridX - 8, mainY - 16, panelW, panelH);
        g.text(font, Component.literal("Main Inventory").withStyle(ChatFormatting.GRAY), gridX, mainY - 12, style.mutedColor());
        g.text(font, Component.literal("Hotbar").withStyle(ChatFormatting.GRAY), gridX, hotbarY - 9, style.mutedColor());
        g.text(font, Component.literal("Off").withStyle(ChatFormatting.GRAY), offhandX + 2, hotbarY - 9, style.mutedColor());

        ItemStack hovered = ItemStack.EMPTY;
        if (minecraft.player != null) {
            var inv = minecraft.player.getInventory();
            // 27 main inventory slots (indices 9..35)
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < COLS; col++) {
                    int slotIdx = 9 + row * 9 + col;
                    int sx = gridX + col * SLOT;
                    int sy = mainY + row * SLOT;
                    boolean over = GuiUtil.inside(mouseX, mouseY, sx, sy, SLOT, SLOT);
                    style.slot(g, sx, sy, SLOT, over);
                    ItemStack it = inv.getItem(slotIdx);
                    if (!it.isEmpty()) {
                        g.item(it, sx + 2, sy + 2);
                        g.itemDecorations(font, it, sx + 2, sy + 2);
                        if (over) hovered = it;
                    }
                }
            }
            // 9 hotbar slots (indices 0..8)
            for (int col = 0; col < COLS; col++) {
                int sx = gridX + col * SLOT;
                boolean over = GuiUtil.inside(mouseX, mouseY, sx, hotbarY, SLOT, SLOT);
                style.slot(g, sx, hotbarY, SLOT, over);
                ItemStack it = inv.getItem(col);
                if (!it.isEmpty()) {
                    g.item(it, sx + 2, hotbarY + 2);
                    g.itemDecorations(font, it, sx + 2, hotbarY + 2);
                    if (over) hovered = it;
                }
            }
            // Offhand slot
            boolean overOff = GuiUtil.inside(mouseX, mouseY, offhandX, hotbarY, SLOT, SLOT);
            style.slot(g, offhandX, hotbarY, SLOT, overOff);
            ItemStack off = minecraft.player.getOffhandItem();
            if (!off.isEmpty()) {
                g.item(off, offhandX + 2, hotbarY + 2);
                g.itemDecorations(font, off, offhandX + 2, hotbarY + 2);
                if (overOff) hovered = off;
            }
        }
        if (!hovered.isEmpty()) {
            g.setTooltipForNextFrame(font, hovered, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (minecraft.player != null) {
            var inv = minecraft.player.getInventory();
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < COLS; col++) {
                    int sx = gridX + col * SLOT;
                    int sy = mainY + row * SLOT;
                    if (GuiUtil.inside(event.x(), event.y(), sx, sy, SLOT, SLOT)) {
                        pick(inv.getItem(9 + row * 9 + col));
                        return true;
                    }
                }
            }
            for (int col = 0; col < COLS; col++) {
                int sx = gridX + col * SLOT;
                if (GuiUtil.inside(event.x(), event.y(), sx, hotbarY, SLOT, SLOT)) {
                    pick(inv.getItem(col));
                    return true;
                }
            }
            if (GuiUtil.inside(event.x(), event.y(), offhandX, hotbarY, SLOT, SLOT)) {
                pick(minecraft.player.getOffhandItem());
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void pick(ItemStack item) {
        if (item != null && !item.isEmpty()) {
            onPick.accept(item.copy());
            onClose();
        }
    }
}
