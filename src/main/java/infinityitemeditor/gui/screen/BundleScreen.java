package infinityitemeditor.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.render.tile.Tileset;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;

import java.util.ArrayList;
import java.util.List;

/**
 * The items inside a bundle (minecraft:bundle_contents, which any item can carry). A bundle is
 * an ordered list, not slots: click an item to edit it with the full editor, right-click to take
 * it out, shift-click to replace it with the held item, click a hotbar item to put a copy in.
 * The bar shows how full it is; the component may hold more than a survival bundle would.
 */
public class BundleScreen extends ItemEditScreen {
    private static final int SLOT = 18;
    private static final int COLS = 9, ROWS = 7;
    private int gridX, gridY, hotbarY;

    public BundleScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.bundle"), parent, session);
    }

    private List<ItemStack> items() {
        BundleContents contents = stack().get(DataComponents.BUNDLE_CONTENTS);
        List<ItemStack> list = new ArrayList<>();
        if (contents != null) contents.itemCopies().forEach(list::add);
        return list;
    }

    private void write(List<ItemStack> list) {
        list.removeIf(ItemStack::isEmpty);
        BundleContents base = stack().get(DataComponents.BUNDLE_CONTENTS);
        if (base == null) base = BundleContents.EMPTY;
        setComponent(DataComponents.BUNDLE_CONTENTS, base.copyWithContents(list.stream()));
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        gridX = width / 2 - COLS * SLOT / 2;
        gridY = 60;
        hotbarY = gridY + ROWS * SLOT + 24;
        add(StyledButton.of(width / 2 - 85, 24, 80, 20, Component.translatable("gui.container.clear"), () -> write(new ArrayList<>())));
        add(StyledButton.of(width / 2 + 5, 24, 80, 20, Component.translatable("gui.bundle.raw"),
                () -> open(new ComponentFormScreen(this, session, DataComponents.BUNDLE_CONTENTS))));
        addFooter();
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        List<ItemStack> items = items();
        var style = StyleManager.get();
        int tint = style instanceof infinityitemeditor.gui.style.StyleVanilla ? 0xFFFFFFFF : style.accentColor() | 0xFF000000;
        int border = Tileset.SLOT.getBorderSize();

        // Fullness bar: 64 weight is a full survival bundle.
        float full = 0;
        BundleContents contents = stack().get(DataComponents.BUNDLE_CONTENTS);
        if (contents != null) full = contents.weight().result().map(f -> f.floatValue()).orElse(0f);
        int barW = COLS * SLOT, barY = gridY - 12;
        g.fill(gridX, barY, gridX + barW, barY + 6, 0xFF202020);
        g.fill(gridX, barY, gridX + (int) (barW * Math.min(1f, full)), barY + 6, full > 1f ? 0xFFFF5555 : 0xFF6E8FFF);
        g.text(font, Component.translatable("gui.bundle.fill", items.size(), Math.round(full * 64)), gridX + barW + 6, barY - 1,
                full > 1f ? 0xFFFF5555 : style.mutedColor());

        Tileset.SLOT.renderTiles(g, gridX - border, gridY - border, COLS, ROWS, tint);
        if (minecraft.player != null) Tileset.SLOT.renderTiles(g, gridX - border, hotbarY - border, 9, 1, tint);
        ItemStack hovered = ItemStack.EMPTY;
        for (int i = 0; i < COLS * ROWS; i++) {
            int x = gridX + (i % COLS) * SLOT, y = gridY + (i / COLS) * SLOT;
            boolean over = GuiUtil.inside(mouseX, mouseY, x, y, SLOT, SLOT);
            if (over && i < items.size()) g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0x80FFFFFF);
            if (i < items.size()) {
                ItemStack item = items.get(i);
                g.item(item, x + 1, y + 1);
                g.itemDecorations(font, item, x + 1, y + 1);
                if (over) hovered = item;
            }
        }
        if (items.size() > COLS * ROWS) {
            g.centeredText(font, Component.translatable("gui.container.beyond", items.size() - COLS * ROWS).withStyle(ChatFormatting.GOLD),
                    width / 2, gridY + ROWS * SLOT + 3, 0xFFFFFFFF);
        }
        g.text(font, Component.translatable("gui.container.hotbar"), gridX, hotbarY - 12, style.mutedColor());
        if (minecraft.player != null) {
            for (int i = 0; i < 9; i++) {
                int x = gridX + i * SLOT;
                boolean over = GuiUtil.inside(mouseX, mouseY, x, hotbarY, SLOT, SLOT);
                if (over) g.fill(x + 1, hotbarY + 1, x + SLOT - 1, hotbarY + SLOT - 1, 0x80FFFFFF);
                ItemStack item = minecraft.player.getInventory().getItem(i);
                if (!item.isEmpty()) {
                    g.item(item, x + 1, hotbarY + 1);
                    g.itemDecorations(font, item, x + 1, hotbarY + 1);
                    if (over) hovered = item;
                }
            }
        }
        g.centeredText(font, Component.translatable("gui.bundle.help"), width / 2, hotbarY + SLOT + 8, style.mutedColor());
        if (!hovered.isEmpty()) g.setTooltipForNextFrame(font, hovered, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        List<ItemStack> items = items();
        for (int i = 0; i < COLS * ROWS; i++) {
            int x = gridX + (i % COLS) * SLOT, y = gridY + (i / COLS) * SLOT;
            if (!GuiUtil.inside(event.x(), event.y(), x, y, SLOT, SLOT)) continue;
            if (i >= items.size()) return true;
            int index = i;
            if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                items.remove(index);
                write(items);
            } else if (event.hasShiftDown() && minecraft.player != null) {
                ItemStack held = minecraft.player.getMainHandItem();
                if (held.isEmpty()) items.remove(index);
                else items.set(index, held.copy());
                write(items);
            } else {
                open(new MainScreen(this, EditSession.nested(items.get(index), edited -> {
                    List<ItemStack> now = items();
                    if (index < now.size()) now.set(index, edited.copy());
                    else now.add(edited.copy());
                    write(now);
                })));
            }
            return true;
        }
        if (minecraft.player != null) {
            for (int i = 0; i < 9; i++) {
                int x = gridX + i * SLOT;
                if (!GuiUtil.inside(event.x(), event.y(), x, hotbarY, SLOT, SLOT)) continue;
                ItemStack item = minecraft.player.getInventory().getItem(i);
                if (!item.isEmpty()) {
                    items.add(item.copy());
                    write(items);
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
