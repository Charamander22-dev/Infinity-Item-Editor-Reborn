package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.ScrollList;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.gui.widget.StyledToggle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Hides parts of the tooltip (the old HideFlags). The modern tooltip_display component can hide
 * the whole tooltip, or the lines of any single component.
 */
public class TooltipFlagsScreen extends ItemEditScreen {
    private ScrollList<DataComponentType<?>> list;
    private boolean onlyOnItem = true;
    private int paneW;

    public TooltipFlagsScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.itemflag"), parent, session);
    }

    private TooltipDisplay display() {
        return stack().getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        int w = (width - 30) / 3;
        add(new StyledToggle(50, 24, w, 20, Component.translatable("gui.itemflag.hideall"), display().hideTooltip(), v -> {
            TooltipDisplay d = display();
            set(new TooltipDisplay(v, d.hiddenComponents()));
        }));
        add(new StyledToggle(54 + w, 24, w, 20, Component.translatable("gui.itemflag.onlyonitem"), onlyOnItem, v -> {
            onlyOnItem = v;
            refresh();
        }));
        add(StyledButton.of(58 + 2 * w, 24, width - 68 - 2 * w, 20, Component.translatable("flag.switchall"), () -> {
            TooltipDisplay d = display();
            boolean anyShown = list.entries().stream().anyMatch(d::shows);
            TooltipDisplay result = d;
            for (DataComponentType<?> type : list.entries()) result = result.withHidden(type, anyShown);
            set(result);
        }));
        paneW = Math.min(180, (width - 30) / 3);
        list = add(new ScrollList<>(10, 58, width - 30 - paneW, height - 58 - 30, 12, (g, type, i, x, y, rw, h, hovered, mx, my) -> {
            if (hovered) g.fill(x, y, x + rw, y + h, 0x40FFFFFF);
            boolean shown = display().shows(type);
            Component state = shown ? Component.translatable("gui.itemflag.shown").withStyle(ChatFormatting.GREEN)
                    : Component.translatable("gui.itemflag.hidden").withStyle(ChatFormatting.RED);
            g.text(font, state, x + 4, y + 2, 0xFFFFFFFF);
            g.text(font, ItemData.componentId(type).toString(), x + 60, y + 2, stack().has(type) ? 0xFFFFFFFF : 0xFF808080);
        }, (type, i, event, lx) -> set(display().withHidden(type, display().shows(type)))));
        refresh();
        addFooter();
    }

    private void refresh() {
        List<DataComponentType<?>> entries = new ArrayList<>();
        TooltipDisplay d = display();
        for (DataComponentType<?> type : ItemData.persistentComponentTypes()) {
            if (type == DataComponents.TOOLTIP_DISPLAY) continue;
            if (!onlyOnItem || stack().has(type) || !d.shows(type)) entries.add(type);
        }
        list.setEntries(entries);
    }

    private void set(TooltipDisplay display) {
        if (!display.hideTooltip() && display.hiddenComponents().isEmpty()) {
            setComponent(DataComponents.TOOLTIP_DISPLAY, null);
        } else {
            setComponent(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(display.hideTooltip(), new LinkedHashSet<>(display.hiddenComponents())));
        }
        refresh();
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        g.text(font, Component.translatable("gui.itemflag.help"), 50, 46, StyleManager.get().mutedColor());
        // The tooltip as it looks now, beside the list, as in the 1.16 flag screen.
        drawTooltipPane(g, width - 10 - paneW, 58, paneW, height - 58 - 30);
    }
}
