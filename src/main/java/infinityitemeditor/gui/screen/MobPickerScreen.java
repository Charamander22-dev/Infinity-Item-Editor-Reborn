package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.ParentScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.ScrollList;
import infinityitemeditor.gui.widget.StyledButton;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Pick a mob from a grid of cards (spawn egg icon and name), by group, with a search over names
 * and ids. Every entity type of the game is there, mobs with an egg and other entities too.
 */
public class MobPickerScreen extends ParentScreen {
    private record Group(String key, Predicate<EntityType<?>> test) {
    }

    private static final List<Group> GROUPS = List.of(
            new Group("gui.mobpicker.all", t -> true),
            new Group("gui.mobpicker.hostile", t -> t.getCategory() == MobCategory.MONSTER),
            new Group("gui.mobpicker.animals", t -> t.getCategory() == MobCategory.CREATURE || t.getCategory() == MobCategory.AMBIENT),
            new Group("gui.mobpicker.water", t -> switch (t.getCategory()) {
                case WATER_CREATURE, WATER_AMBIENT, UNDERGROUND_WATER_CREATURE, AXOLOTLS -> true;
                default -> false;
            }),
            new Group("gui.mobpicker.othermobs", t -> t.getCategory() == MobCategory.MISC && hasEgg(t)),
            new Group("gui.mobpicker.entities", t -> !hasEgg(t)));

    private static final int CARD_W = 118, CARD_H = 22;
    private static int group = 0;
    private static String search = "";

    private final @Nullable EntityType<?> current;
    private final Consumer<EntityType<?>> onPick;
    private ScrollList<List<EntityType<?>>> grid;
    private int columns = 1;
    private int shown;

    public MobPickerScreen(@Nullable Screen parent, @Nullable EntityType<?> current, Consumer<EntityType<?>> onPick) {
        super(Component.translatable("gui.mobpicker"), parent);
        this.current = current;
        this.onPick = onPick;
    }

    static boolean hasEgg(EntityType<?> type) {
        return SpawnEggItem.byId(type).isPresent();
    }

    /** The spawn egg of a mob, or a plain icon for entities without one. */
    public static ItemStack icon(EntityType<?> type) {
        Optional<Holder<Item>> egg = SpawnEggItem.byId(type);
        if (egg.isPresent()) return new ItemStack(egg.get().value());
        String path = ItemData.entityTypeId(type);
        // Entities named after an item (boats, minecarts, armor stands...) show that item.
        Item item = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.tryParse(path));
        return item != null && item != Items.AIR ? new ItemStack(item) : new ItemStack(Items.BARRIER);
    }

    private static String name(EntityType<?> type) {
        return type.getDescription().getString();
    }

    @Override
    protected void init() {
        int sideW = Math.min(110, width / 5);
        int left = 10 + sideW + 6;
        int gw = width - left - 10;
        columns = Math.max(1, gw / (CARD_W + 4));

        EditBox box = add(new EditBox(font, left, 24, gw, 18, Component.translatable("gui.wheel.search")));
        box.setHint(Component.translatable("gui.mobpicker.search").withStyle(ChatFormatting.DARK_GRAY));
        box.setValue(search);
        box.setResponder(v -> {
            search = v;
            refresh();
        });
        int gy = 48;
        for (int i = 0; i < GROUPS.size(); i++) {
            int index = i;
            add(StyledButton.of(10, gy + i * 22, sideW, 20, Component.translatable(GROUPS.get(i).key()), () -> {
                group = index;
                rebuildWidgets();
            }).selected(group == i));
        }
        grid = add(new ScrollList<>(left, gy, gw, height - gy - 30, CARD_H + 4, this::renderRow, (row, i, event, lx) -> {
            int col = (int) (lx / (CARD_W + 4));
            if (col >= 0 && col < row.size()) {
                onPick.accept(row.get(col));
                onClose();
            }
        }));
        refresh();
        backButton(width / 2 - 50, height - 24, 100);
        setInitialFocus(box);
    }

    private void refresh() {
        if (grid == null) return;
        String q = search.toLowerCase(Locale.ROOT).trim();
        Predicate<EntityType<?>> test = GROUPS.get(group).test();
        List<EntityType<?>> types = new ArrayList<>();
        for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) {
            if (!test.test(t)) continue;
            if (!q.isEmpty() && !(name(t) + " " + ItemData.entityTypeId(t)).toLowerCase(Locale.ROOT).contains(q)) continue;
            types.add(t);
        }
        // Mobs with eggs first, then by name.
        types.sort(Comparator.<EntityType<?>, Boolean>comparing(t -> !hasEgg(t)).thenComparing(MobPickerScreen::name));
        shown = types.size();
        List<List<EntityType<?>>> rows = new ArrayList<>();
        for (int i = 0; i < types.size(); i += columns) rows.add(types.subList(i, Math.min(types.size(), i + columns)));
        grid.setEntries(rows);
    }

    private void renderRow(GuiGraphicsExtractor g, List<EntityType<?>> row, int index, int x, int y, int w, int h, boolean hovered, int mx, int my) {
        var style = StyleManager.get();
        for (int c = 0; c < row.size(); c++) {
            EntityType<?> t = row.get(c);
            int cx = x + c * (CARD_W + 4), cy = y + 2;
            boolean over = hovered && mx >= cx && mx < cx + CARD_W;
            boolean isCurrent = t == current;
            g.fill(cx, cy, cx + CARD_W, cy + CARD_H, isCurrent ? 0x8030A030 : over ? 0x60FFFFFF : 0x40000000);
            g.outline(cx, cy, CARD_W, CARD_H, isCurrent ? 0xFF55FF55 : over ? 0xFFFFFFFF : 0xFF303030);
            g.item(icon(t), cx + 3, cy + 3);
            int color = hasEgg(t) ? 0xFFFFFFFF : style.mutedColor();
            g.text(font, GuiUtil.ellipsize(font, name(t), CARD_W - 26), cx + 22, cy + 7, color);
            if (over) {
                List<Component> lines = new ArrayList<>();
                lines.add(t.getDescription());
                lines.add(Component.literal(ItemData.entityTypeId(t)).withStyle(ChatFormatting.DARK_GRAY));
                lines.add(Component.literal(t.getCategory().getName()).withStyle(ChatFormatting.GRAY));
                if (!hasEgg(t)) lines.add(Component.translatable("gui.mobpicker.noegg").withStyle(ChatFormatting.GOLD));
                g.setComponentTooltipForNextFrame(font, lines, mx, my);
            }
        }
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.text(font, Component.translatable("gui.idpicker.count", shown), 10, 48 + GROUPS.size() * 22 + 4, StyleManager.get().mutedColor());
    }
}
