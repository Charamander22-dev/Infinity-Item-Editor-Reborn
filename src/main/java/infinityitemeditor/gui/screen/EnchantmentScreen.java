package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.widget.NumberSlider;
import infinityitemeditor.gui.widget.StyledToggle;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.item.Item;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.ArrayList;
import java.util.List;

/** Enchantments, or the stored enchantments of a book. Any enchantment on any item, level 1 to 255. */
public class EnchantmentScreen extends PickerScreen<Holder<Enchantment>, Object2IntMap.Entry<Holder<Enchantment>>> {
    private static int level = 1;
    private static boolean vanillaMax;
    private final boolean stored;

    public EnchantmentScreen(Screen parent, EditSession session, boolean stored) {
        super(Component.translatable(stored ? "gui.bookenchantmentwheel" : "gui.enchantmentwheel"), parent, session);
        this.stored = stored;
    }

    private DataComponentType<ItemEnchantments> type() {
        return stored ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS;
    }

    private ItemEnchantments current() {
        return stack().getOrDefault(type(), ItemEnchantments.EMPTY);
    }

    @Override
    protected List<Holder<Enchantment>> all() {
        List<Holder<Enchantment>> list = ItemData.holders(Registries.ENCHANTMENT);
        // Curses last, as the 1.16 list sorted them (the sort is stable, so ids stay in order).
        list.sort((a, b) -> Boolean.compare(a.is(EnchantmentTags.CURSE), b.is(EnchantmentTags.CURSE)));
        return list;
    }

    /** The 1.16 rarity from the enchantment's weight. */
    private static String rarityKey(int weight) {
        if (weight >= 10) return "gui.enchantment.rarity.common";
        if (weight >= 5) return "gui.enchantment.rarity.uncommon";
        if (weight >= 2) return "gui.enchantment.rarity.rare";
        return "gui.enchantment.rarity.very_rare";
    }

    /** What items the enchantment is for: its supported item tag, or the items listed. */
    private static String category(Enchantment enchantment) {
        HolderSet<Item> items = enchantment.getSupportedItems();
        return items.unwrapKey().map(tag -> "#" + tag.location())
                .orElseGet(() -> items.size() == 1 ? ItemData.holderId(items.get(0)) : items.size() + " items");
    }

    @Override
    protected String searchText(Holder<Enchantment> entry) {
        return entry.value().description().getString() + " " + ItemData.holderId(entry);
    }

    @Override
    protected Component label(Holder<Enchantment> entry) {
        boolean has = current().getLevel(entry) > 0;
        Component name = entry.value().description().copy();
        return has ? Component.translatable("gui.enchantment.selected", name).withStyle(ChatFormatting.GREEN) : name;
    }

    @Override
    protected ItemStack icon(Holder<Enchantment> entry) {
        ItemStack book = new ItemStack(net.minecraft.world.item.Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        m.set(entry, entry.value().getMaxLevel());
        book.set(DataComponents.STORED_ENCHANTMENTS, m.toImmutable());
        return book;
    }

    @Override
    protected List<Component> tooltip(Holder<Enchantment> entry) {
        List<Component> lines = new ArrayList<>();
        lines.add(entry.value().description());
        lines.add(Component.literal(ItemData.holderId(entry)).withStyle(ChatFormatting.DARK_GRAY));
        Enchantment e = entry.value();
        lines.add(Component.translatable("gui.enchantment.tooltip.minlevel", e.getMinLevel()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.enchantment.tooltip.maxlevel", e.getMaxLevel()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.enchantment.tooltip.rarity",
                Component.translatable(rarityKey(e.getWeight())).append(" (" + e.getWeight() + ")")).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.enchantment.tooltip.type", category(e)).withStyle(ChatFormatting.GRAY));
        if (!e.definition().slots().isEmpty()) {
            lines.add(Component.translatable("gui.enchantment.tooltip.slots",
                    String.join(", ", e.definition().slots().stream().map(s -> s.getSerializedName()).toList())).withStyle(ChatFormatting.GRAY));
        }
        if (entry.is(EnchantmentTags.CURSE)) lines.add(Component.translatable("filter.enchantment.curse").withStyle(ChatFormatting.RED));
        if (entry.is(EnchantmentTags.TREASURE)) lines.add(Component.translatable("filter.enchantment.treasure").withStyle(ChatFormatting.AQUA));
        boolean supported = entry.value().canEnchant(stack());
        lines.add(Component.translatable(supported ? "gui.enchantment.applicable" : "gui.enchantment.notapplicable")
                .withStyle(supported ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        String desc = "enchantment." + ItemData.holderId(entry).replace(':', '.') + ".desc";
        if (net.minecraft.locale.Language.getInstance().has(desc)) {
            lines.add(Component.translatable(desc).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    @Override
    protected List<Filter<Holder<Enchantment>>> filters() {
        return List.of(
                new Filter<>(Component.translatable("filter.all"), e -> true),
                new Filter<>(Component.translatable("filter.enchantment.supported"), e -> e.value().canEnchant(stack())),
                new Filter<>(Component.translatable("filter.enchantment.enchantingtable"), e -> e.is(EnchantmentTags.IN_ENCHANTING_TABLE)),
                new Filter<>(Component.translatable("filter.enchantment.treasure"), e -> e.is(EnchantmentTags.TREASURE)),
                new Filter<>(Component.translatable("filter.enchantment.curse"), e -> e.is(EnchantmentTags.CURSE)),
                new Filter<>(Component.translatable("filter.enchantment.discoverable"), e -> e.is(EnchantmentTags.TRADEABLE)),
                // Can be found on books: from the table, trades or loot.
                new Filter<>(Component.translatable("filter.enchantment.storeable"),
                        e -> e.is(EnchantmentTags.IN_ENCHANTING_TABLE) || e.is(EnchantmentTags.TRADEABLE) || e.is(EnchantmentTags.ON_RANDOM_LOOT)),
                new Filter<>(Component.translatable("filter.minecraft"), e -> ItemData.holderId(e).startsWith("minecraft:")),
                new Filter<>(Component.translatable("filter.modded"), e -> !ItemData.holderId(e).startsWith("minecraft:")));
    }

    @Override
    protected List<Component> appliedTooltip(Object2IntMap.Entry<Holder<Enchantment>> entry) {
        return tooltip(entry.getKey());
    }

    @Override
    protected boolean editsInPlace() {
        return true;
    }

    /** Sets the applied enchantment to the level of the slider (or its vanilla max). */
    @Override
    protected void onAppliedClicked(Object2IntMap.Entry<Holder<Enchantment>> entry) {
        addEntry(entry.getKey());
    }

    @Override
    protected List<Object2IntMap.Entry<Holder<Enchantment>>> applied() {
        List<Object2IntMap.Entry<Holder<Enchantment>>> list = new ArrayList<>(current().entrySet());
        list.sort((a, b) -> ItemData.holderId(a.getKey()).compareTo(ItemData.holderId(b.getKey())));
        return list;
    }

    @Override
    protected Component appliedLabel(Object2IntMap.Entry<Holder<Enchantment>> entry) {
        return Enchantment.getFullname(entry.getKey(), entry.getIntValue());
    }

    @Override
    protected void addEntry(Holder<Enchantment> entry) {
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(current());
        int lvl = vanillaMax ? entry.value().getMaxLevel() : level;
        m.set(entry, Math.max(1, Math.min(255, lvl)));
        setComponent(type(), m.toImmutable());
    }

    @Override
    protected void removeEntry(Object2IntMap.Entry<Holder<Enchantment>> entry) {
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(current());
        Holder<Enchantment> key = entry.getKey();
        m.removeIf(h -> h.equals(key));
        ItemEnchantments result = m.toImmutable();
        setComponent(type(), result.isEmpty() && !stored ? null : result);
    }

    @Override
    protected void clearAll() {
        setComponent(type(), stored ? ItemEnchantments.EMPTY : null);
    }

    @Override
    protected int addSettings(int x, int y, int w) {
        int half = (w - 4) / 2;
        NumberSlider slider = add(NumberSlider.ofInt(x, y, half, 20, Component.translatable("gui.enchantment.level"), 1, 255, level, v -> level = v));
        slider.active = !vanillaMax;
        add(new StyledToggle(x + half + 4, y, half, 20, Component.translatable("gui.enchantmentwheel.vanillamax"), vanillaMax, v -> {
            vanillaMax = v;
            slider.active = !v;
        }));
        return 20;
    }
}
