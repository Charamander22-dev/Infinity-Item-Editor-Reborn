package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ComponentCatalog;
import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.ScrollList;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.gui.widget.StyledCycle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Everything an item can be given, in plain words: edible, glider, totem protection, shield
 * blocking, tool, weapon, fuel, music disc... every data component of the game, by category.
 * The switch on the left of a row gives the item that ability with a working starting value (or
 * takes it away); the rest of the row opens its editor.
 */
public class AbilitiesScreen extends ItemEditScreen {
    private enum Show {
        ALL("gui.abilities.show.all"), ON("gui.abilities.show.on"), OFF("gui.abilities.show.off");
        final String key;

        Show(String key) {
            this.key = key;
        }
    }

    private static final int ROW = 22;
    private static final int SWITCH_W = 34;
    private static String category = "";
    private static String search = "";
    private static Show show = Show.ALL;
    private ScrollList<ComponentCatalog.Entry> list;
    private double savedScroll;

    public AbilitiesScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.abilities"), parent, session);
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        int sideW = Math.min(130, width / 4);
        int listX = 10 + sideW + 6;
        EditBox box = add(new EditBox(font, listX, 24, width - listX - 150, 18, Component.translatable("gui.wheel.search")));
        box.setHint(Component.translatable("gui.wheel.search").withStyle(ChatFormatting.DARK_GRAY));
        box.setValue(search);
        box.setResponder(v -> {
            search = v;
            refresh();
        });
        add(new StyledCycle<>(width - 145, 23, 135, 20, Component.empty(), List.of(Show.values()), show,
                s -> Component.translatable(s.key), s -> {
            show = s;
            refresh();
        }));

        // Categories down the left.
        List<String> cats = new ArrayList<>();
        cats.add("");
        cats.addAll(ComponentCatalog.categories());
        int cy = 58, step = Math.max(12, Math.min(18, (height - 30 - cy) / cats.size()));
        for (String c : cats) {
            Component label = c.isEmpty() ? Component.translatable("gui.abilities.everything") : Component.literal(c);
            add(StyledButton.of(10, cy, sideW, step - 2, label, () -> {
                category = c;
                rebuildWidgets();
            }).selected(category.equals(c)));
            cy += step;
        }

        list = add(new ScrollList<>(listX, 58, width - listX - 10, height - 58 - 30, ROW, this::renderRow, (e, i, event, lx) -> {
            savedScroll = list.getScroll();
            if (lx < SWITCH_W + 2) {
                toggle(e);
            } else {
                open(ComponentFormScreen.forType(this, session, e.type()));
            }
        }));
        refresh();
        list.setScroll(savedScroll);
        addFooter();
    }

    private void toggle(ComponentCatalog.Entry e) {
        if (stack().has(e.type())) {
            remove(e.type());
        } else if (!apply(ComponentCatalog.enable(stack(), e.type()))) {
            // No starting value works on this item: let the form show why.
            open(ComponentFormScreen.forType(this, session, e.type()));
        }
        refresh();
    }

    private <T> void remove(DataComponentType<T> type) {
        setComponent(type, null);
    }

    private void refresh() {
        if (list == null) return;
        ItemStack s = stack();
        String q = search.toLowerCase(Locale.ROOT).trim();
        List<ComponentCatalog.Entry> out = new ArrayList<>();
        for (ComponentCatalog.Entry e : ComponentCatalog.all()) {
            if (!category.isEmpty() && !e.category().equals(category)) continue;
            boolean has = s.has(e.type());
            if (show == Show.ON && !has) continue;
            if (show == Show.OFF && has) continue;
            if (!q.isEmpty() && !(e.name() + " " + e.description() + " " + e.id() + " " + e.category()).toLowerCase(Locale.ROOT).contains(q)) continue;
            out.add(e);
        }
        list.setEntries(out);
    }

    private void renderRow(GuiGraphicsExtractor g, ComponentCatalog.Entry e, int index, int x, int y, int w, int h, boolean hovered, int mx, int my) {
        var style = StyleManager.get();
        ItemStack s = stack();
        boolean has = s.has(e.type());
        boolean changed = ItemData.isOverridden(s, e.type());
        if (hovered) g.fill(x, y, x + w, y + h, 0x30FFFFFF);
        // The switch
        boolean overSwitch = hovered && mx < x + SWITCH_W + 2;
        int sw = SWITCH_W, sh = h - 6, sy = y + 3;
        g.fill(x + 1, sy, x + 1 + sw, sy + sh, has ? 0xFF2E7D32 : 0xFF424242);
        g.outline(x + 1, sy, sw, sh, overSwitch ? 0xFFFFFFFF : 0xFF000000);
        int knob = has ? x + 1 + sw - sh : x + 1;
        g.fill(knob + 1, sy + 1, knob + sh - 1, sy + sh - 1, 0xFFE0E0E0);
        // The text
        int tx = x + SWITCH_W + 8;
        int nameColor = has ? 0xFFFFFFFF : 0xFFA0A0A0;
        String name = e.name() + (changed ? " *" : "");
        g.text(font, name, tx, y + 3, nameColor);
        String meta = category.isEmpty() ? e.category() : e.id();
        g.text(font, GuiUtil.ellipsize(font, meta, 140), x + w - 4 - Math.min(140, font.width(meta)), y + 3, 0xFF606060);
        if (!e.description().isEmpty()) {
            g.text(font, GuiUtil.ellipsize(font, e.description(), w - (tx - x) - 6), tx, y + 12, style.mutedColor());
        }
        if (overSwitch) {
            g.setTooltipForNextFrame(font, Component.translatable(has ? "gui.abilities.turnoff" : "gui.abilities.turnon", e.name()), mx, my);
        }
    }

    @Override
    protected void onStackChanged() {
        refresh();
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        int on = 0, all = 0;
        for (ComponentCatalog.Entry e : ComponentCatalog.all()) {
            all++;
            if (stack().has(e.type())) on++;
        }
        int sideW = Math.min(130, width / 4);
        g.text(font, Component.translatable("gui.abilities.count", on, all), 10 + sideW + 6, 46, StyleManager.get().mutedColor());
    }
}
