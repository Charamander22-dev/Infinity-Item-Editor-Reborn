package infinityitemeditor.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.ScrollList;
import infinityitemeditor.gui.widget.StyledCycle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Every data component the game knows, with what this item has. Click one to edit it,
 * right-click to remove it, middle-click to reset it to the item's default.
 */
public class ComponentBrowserScreen extends ItemEditScreen {
    private enum Show {
        ALL("gui.components.show.all"), ON_ITEM("gui.components.show.onitem"), CHANGED("gui.components.show.changed");
        final String key;

        Show(String key) {
            this.key = key;
        }
    }

    private ScrollList<DataComponentType<?>> list;
    private String search = "";
    private Show show = Show.ALL;
    private double savedScroll;

    public ComponentBrowserScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.components"), parent, session);
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        EditBox searchBox = add(new EditBox(font, 50, 24, width - 200, 18, Component.translatable("gui.wheel.search")));
        searchBox.setHint(Component.translatable("gui.wheel.search").withStyle(ChatFormatting.DARK_GRAY));
        searchBox.setValue(search);
        searchBox.setResponder(v -> {
            search = v;
            refresh();
        });
        add(new StyledCycle<>(width - 145, 23, 135, 20, Component.empty(), List.of(Show.values()), show,
                s -> Component.translatable(s.key), s -> {
            show = s;
            refresh();
        }));
        list = add(new ScrollList<>(10, 58, width - 20, height - 58 - 30, 12, this::renderRow, (type, i, event, lx) -> {
            savedScroll = list.getScroll();
            if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                setComponent(type, null);
                refresh();
            } else if (event.button() == InputConstants.MOUSE_BUTTON_MIDDLE) {
                setStack(ItemData.resetComponent(stack(), type));
                refresh();
            } else {
                open(ComponentFormScreen.forType(this, session, type));
            }
        }));
        refresh();
        list.setScroll(savedScroll);
        addFooter();
    }

    private void refresh() {
        if (list == null) return;
        ItemStack s = stack();
        String q = search.toLowerCase(Locale.ROOT).trim();
        List<DataComponentType<?>> entries = new ArrayList<>();
        for (DataComponentType<?> type : ItemData.persistentComponentTypes()) {
            if (!q.isEmpty() && !ItemData.componentId(type).toString().contains(q)) continue;
            boolean has = s.has(type);
            boolean changed = ItemData.isOverridden(s, type);
            if (show == Show.ON_ITEM && !has && !changed) continue;
            if (show == Show.CHANGED && !changed) continue;
            entries.add(type);
        }
        list.setEntries(entries);
    }

    private void renderRow(net.minecraft.client.gui.GuiGraphicsExtractor g, DataComponentType<?> type, int index, int x, int y, int w, int h, boolean hovered, int mx, int my) {
        if (hovered) g.fill(x, y, x + w, y + h, 0x40FFFFFF);
        ItemStack s = stack();
        boolean has = s.has(type);
        boolean changed = ItemData.isOverridden(s, type);
        int color = changed ? (has ? 0xFFFFFF55 : 0xFFFF5555) : (has ? 0xFFFFFFFF : 0xFF808080);
        String id = ItemData.componentId(type).toString();
        g.text(font, (changed ? (has ? "* " : "- ") : "  ") + id, x + 2, y + 2, color);
        if (has) {
            String value = componentSnbt(type).replace('\n', ' ').replaceAll("\\s+", " ");
            int vx = x + 6 + Math.max(170, font.width("* " + id) + 10);
            g.text(font, GuiUtil.ellipsize(font, value, x + w - vx - 2), vx, y + 2, StyleManager.get().mutedColor());
        }
    }

    @Override
    protected void extractContentAbove(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        g.text(font, Component.translatable("gui.components.help"), 50, 46, StyleManager.get().mutedColor());
    }

    @Override
    protected void onStackChanged() {
        refresh();
    }
}
