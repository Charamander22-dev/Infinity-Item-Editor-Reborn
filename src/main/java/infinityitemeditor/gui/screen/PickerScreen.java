package infinityitemeditor.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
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
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * The editor's "wheel": every available entry on the left (search, filter, click to add with
 * the settings above), what the item has on the right (click to remove).
 *
 * @param <T> an available entry, such as an enchantment
 * @param <A> an applied entry, such as an enchantment with its level
 */
public abstract class PickerScreen<T, A> extends ItemEditScreen {
    public record Filter<T>(Component name, Predicate<T> test) {
    }

    private ScrollList<T> available;
    private ScrollList<A> applied;
    private String search = "";
    private int filterIndex;
    private double scrollAvailable, scrollApplied;

    protected PickerScreen(Component title, Screen parent, EditSession session) {
        super(title, parent, session);
    }

    protected abstract List<T> all();

    protected abstract String searchText(T entry);

    protected abstract Component label(T entry);

    protected List<Filter<T>> filters() {
        return List.of(new Filter<>(Component.translatable("filter.all"), t -> true));
    }

    protected abstract List<A> applied();

    protected abstract Component appliedLabel(A entry);

    protected abstract void addEntry(T entry);

    protected abstract void removeEntry(A entry);

    protected abstract void clearAll();

    /** Adds the setting widgets in the row(s) at y. Returns the height they take. */
    protected abstract int addSettings(int x, int y, int w);

    protected ItemStack icon(T entry) {
        return ItemStack.EMPTY;
    }

    protected List<Component> tooltip(T entry) {
        return List.of();
    }

    /** Tooltip of an applied entry. */
    protected List<Component> appliedTooltip(A entry) {
        return List.of();
    }

    /**
     * Left-click on an applied entry. Removes it by default; editors that can change an applied
     * entry in place (an enchantment's level, an effect's duration) apply the current settings.
     */
    protected void onAppliedClicked(A entry) {
        removeEntry(entry);
    }

    /** True when {@link #onAppliedClicked} edits the entry instead of removing it. */
    protected boolean editsInPlace() {
        return false;
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        if (available != null) {
            scrollAvailable = available.getScroll();
            scrollApplied = applied.getScroll();
        }
        int settingsH = addSettings(50, 22, width - 60);
        int top = 22 + settingsH + 4;
        List<Filter<T>> filters = filters();
        filterIndex = Math.min(filterIndex, filters.size() - 1);
        int half = (width - 30) / 2;
        EditBox searchBox = add(new EditBox(font, 10, top, half - 104, 18, Component.translatable("gui.wheel.search")));
        searchBox.setHint(Component.translatable("gui.wheel.search").withStyle(ChatFormatting.DARK_GRAY));
        searchBox.setValue(search);
        searchBox.setResponder(v -> {
            search = v;
            refresh();
        });
        add(new StyledCycle<>(10 + half - 100, top - 1, 100, 20, Component.empty(), filters, filters.get(filterIndex),
                f -> Component.translatable("filter._", f.name()), f -> {
            filterIndex = filters.indexOf(f);
            refresh();
        }));
        add(StyledButton.of(20 + half, top - 1, (half - 4) / 2, 20, Component.translatable("gui.wheel.addall"), () -> {
            for (T entry : available.entries()) addEntry(entry);
            refresh();
        }));
        add(StyledButton.of(24 + half + (half - 4) / 2, top - 1, (half - 4) / 2, 20, Component.translatable("gui.wheel.clear"), () -> {
            clearAll();
            refresh();
        }));
        int listTop = top + 34;
        int listH = height - listTop - 30;
        available = add(new ScrollList<>(10, listTop, half, listH, 18, (g, e, i, x, y, w, h, hovered, mx, my) -> {
            if (hovered) {
                g.fill(x, y, x + w, y + h, 0x40FFFFFF);
                List<Component> tip = tooltip(e);
                if (!tip.isEmpty()) g.setComponentTooltipForNextFrame(font, tip, mx, my);
            }
            ItemStack icon = icon(e);
            int tx = x + 3;
            if (!icon.isEmpty()) {
                g.item(icon, x + 1, y + 1);
                tx = x + 20;
            }
            g.text(font, GuiUtil.ellipsize(font, label(e), w - (tx - x) - 2), tx, y + 5, 0xFFFFFFFF);
        }, (e, i, event, lx) -> {
            addEntry(e);
            refresh();
        }));
        applied = add(new ScrollList<>(20 + half, listTop, half, listH, 12, (g, e, i, x, y, w, h, hovered, mx, my) -> {
            if (hovered) {
                g.fill(x, y, x + w, y + h, 0x40FF4040);
                List<Component> tip = new ArrayList<>(appliedTooltip(e));
                tip.add(Component.translatable(editsInPlace() ? "gui.wheel.appliedhelp.edit" : "gui.wheel.appliedhelp.remove").withStyle(ChatFormatting.DARK_GRAY));
                g.setComponentTooltipForNextFrame(font, tip, mx, my);
            }
            g.text(font, GuiUtil.ellipsize(font, appliedLabel(e), w - 6), x + 3, y + 2, 0xFFFFFFFF);
        }, (e, i, event, lx) -> {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
                onAppliedClicked(e);
                refresh();
            } else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                removeEntry(e);
                refresh();
            }
        }));
        refresh();
        available.setScroll(scrollAvailable);
        applied.setScroll(scrollApplied);
        addFooter();
    }

    protected void refresh() {
        if (available == null) return;
        String q = search.toLowerCase(Locale.ROOT).trim();
        Predicate<T> filter = filters().get(filterIndex).test();
        List<T> entries = new ArrayList<>();
        for (T entry : all()) {
            if (!filter.test(entry)) continue;
            if (!q.isEmpty() && !searchText(entry).toLowerCase(Locale.ROOT).contains(q)) continue;
            entries.add(entry);
        }
        available.setEntries(entries);
        applied.setEntries(applied());
    }

    @Override
    protected void onStackChanged() {
        if (applied != null) applied.setEntries(applied());
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        if (applied != null) {
            g.text(font, Component.translatable("gui.wheel.applied", applied.entries().size()), applied.getX(), applied.getY() - 10, StyleManager.get().mutedColor());
            g.text(font, Component.translatable("gui.wheel.available", available.entries().size()), available.getX(), available.getY() - 10 + 0, StyleManager.get().mutedColor());
        }
    }
}
