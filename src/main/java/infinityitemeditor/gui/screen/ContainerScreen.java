package infinityitemeditor.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.gui.widget.StyledCycle;
import infinityitemeditor.render.tile.Tileset;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayList;
import java.util.List;

/**
 * The items inside a container item (shulker boxes, chests, barrels, hoppers... or any item:
 * the container component can be put on anything). Each slot can be edited with the full editor.
 */
public class ContainerScreen extends ItemEditScreen {
    /** Slot pitch of the slot tileset, as in a vanilla container. */
    private static final int SLOT = 18;
    private int size;
    private int gridX, gridY, hotbarY;

    public ContainerScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.container"), parent, session);
        ItemContainerContents contents = stack().get(DataComponents.CONTAINER);
        int used = contents != null ? contents.size() : 0;
        size = used <= 9 && used > 0 ? 9 : used <= 27 ? 27 : 54;
    }

    private NonNullList<ItemStack> items() {
        NonNullList<ItemStack> list = NonNullList.withSize(ItemContainerContents.MAX_SIZE, ItemStack.EMPTY);
        ItemContainerContents contents = stack().get(DataComponents.CONTAINER);
        if (contents != null) contents.copyInto(list);
        return list;
    }

    private void setSlot(int slot, ItemStack item) {
        NonNullList<ItemStack> list = items();
        list.set(slot, item.copy());
        write(list);
    }

    private void write(List<ItemStack> list) {
        boolean anyItem = list.stream().anyMatch(s -> !s.isEmpty());
        if (!anyItem) {
            setComponent(DataComponents.CONTAINER, stack().getPrototype().has(DataComponents.CONTAINER) ? ItemContainerContents.EMPTY : null);
            return;
        }
        setComponent(DataComponents.CONTAINER, ItemContainerContents.fromItems(list));
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        gridX = width / 2 - 9 * SLOT / 2;
        gridY = 56;
        hotbarY = gridY + (size / 9) * SLOT + 26;
        add(new StyledCycle<>(50, 24, 120, 20, Component.translatable("gui.container.size"), List.of(9, 27, 54), size,
                v -> Component.literal(Integer.toString(v)), v -> {
            size = v;
            rebuildWidgets();
        }));
        add(StyledButton.of(174, 24, 80, 20, Component.translatable("gui.container.clear"), () -> write(new ArrayList<>())));
        add(StyledButton.of(258, 24, 80, 20, Component.translatable("gui.lock"), () -> open(new GenericBlockScreen(this, session))));
        add(StyledButton.of(342, 24, 90, 20, Component.translatable("gui.container.loot"), () -> open(new ComponentFormScreen(this, session, DataComponents.CONTAINER_LOOT))));
        addFooter();
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        NonNullList<ItemStack> items = items();
        var style = StyleManager.get();
        int tint = style instanceof infinityitemeditor.gui.style.StyleVanilla ? 0xFFFFFFFF : style.accentColor() | 0xFF000000;
        int border = Tileset.SLOT.getBorderSize();
        Tileset.SLOT.renderTiles(g, gridX - border, gridY - border, 9, size / 9, tint);
        if (minecraft.player != null) Tileset.SLOT.renderTiles(g, gridX - border, hotbarY - border, 9, 1, tint);
        ItemStack hoveredStack = ItemStack.EMPTY;
        for (int i = 0; i < size; i++) {
            int x = gridX + (i % 9) * SLOT, y = gridY + (i / 9) * SLOT;
            boolean hovered = GuiUtil.inside(mouseX, mouseY, x, y, SLOT, SLOT);
            if (hovered) g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0x80FFFFFF);
            ItemStack item = items.get(i);
            if (!item.isEmpty()) {
                g.item(item, x + 1, y + 1);
                g.itemDecorations(font, item, x + 1, y + 1);
                if (hovered) hoveredStack = item;
            }
        }
        // Items past the chosen size are still in the component; say so.
        int beyond = 0;
        for (int i = size; i < items.size(); i++) if (!items.get(i).isEmpty()) beyond++;
        if (beyond > 0) {
            g.centeredText(font, Component.translatable("gui.container.beyond", beyond).withStyle(ChatFormatting.GOLD), width / 2, gridY - 10, 0xFFFFFFFF);
        }
        g.text(font, Component.translatable("gui.container.hotbar"), gridX, hotbarY - 16, style.mutedColor());
        if (minecraft.player != null) {
            for (int i = 0; i < 9; i++) {
                int x = gridX + i * SLOT;
                boolean hovered = GuiUtil.inside(mouseX, mouseY, x, hotbarY, SLOT, SLOT);
                if (hovered) g.fill(x + 1, hotbarY + 1, x + SLOT - 1, hotbarY + SLOT - 1, 0x80FFFFFF);
                ItemStack item = minecraft.player.getInventory().getItem(i);
                if (!item.isEmpty()) {
                    g.item(item, x + 1, hotbarY + 1);
                    g.itemDecorations(font, item, x + 1, hotbarY + 1);
                    if (hovered) hoveredStack = item;
                }
            }
        }
        g.centeredText(font, Component.translatable("gui.container.help"), width / 2, hotbarY + SLOT + 9, style.mutedColor());
        if (!hoveredStack.isEmpty()) {
            g.setTooltipForNextFrame(font, hoveredStack, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (int i = 0; i < size; i++) {
            int x = gridX + (i % 9) * SLOT, y = gridY + (i / 9) * SLOT;
            if (GuiUtil.inside(event.x(), event.y(), x, y, SLOT, SLOT)) {
                int slot = i;
                if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                    setSlot(slot, ItemStack.EMPTY);
                } else if (event.hasShiftDown() && minecraft.player != null) {
                    setSlot(slot, minecraft.player.getMainHandItem());
                } else {
                    open(new MainScreen(this, EditSession.nested(items().get(slot), edited -> setSlot(slot, edited))));
                }
                return true;
            }
        }
        if (minecraft.player != null) {
            for (int i = 0; i < 9; i++) {
                int x = gridX + i * SLOT;
                if (GuiUtil.inside(event.x(), event.y(), x, hotbarY, SLOT, SLOT)) {
                    ItemStack item = minecraft.player.getInventory().getItem(i);
                    if (item.isEmpty()) return true;
                    NonNullList<ItemStack> items = items();
                    for (int s = 0; s < size; s++) {
                        if (items.get(s).isEmpty()) {
                            setSlot(s, item);
                            return true;
                        }
                    }
                    showError("The container is full");
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
