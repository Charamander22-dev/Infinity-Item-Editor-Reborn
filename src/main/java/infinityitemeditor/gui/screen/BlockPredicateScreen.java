package infinityitemeditor.gui.screen;

import com.mojang.serialization.DataResult;
import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.widget.StyledButton;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.AdventureModePredicate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

/**
 * can_place_on / can_break: the blocks an item works on in adventure mode. Each block (or
 * #tag) is one predicate. Predicates with block states or NBT are kept as they are; edit
 * them in the component editor.
 */
public class BlockPredicateScreen extends PickerScreen<Block, BlockPredicateScreen.Entry> {
    /** One predicate: a simple block id or #tag, or any other predicate kept as raw NBT. */
    public record Entry(String blocks, Tag raw, boolean simple) {
    }

    private final boolean place;
    private String tagText = "#minecraft:logs";

    public BlockPredicateScreen(Screen parent, EditSession session, boolean place) {
        super(Component.translatable(place ? "gui.canplaceon" : "gui.candestroy"), parent, session);
        this.place = place;
    }

    private DataComponentType<AdventureModePredicate> type() {
        return place ? DataComponents.CAN_PLACE_ON : DataComponents.CAN_BREAK;
    }

    @Override
    protected List<Block> all() {
        List<Block> blocks = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block != Blocks.AIR) blocks.add(block);
        }
        return blocks;
    }

    @Override
    protected String searchText(Block entry) {
        return entry.getName().getString() + " " + BuiltInRegistries.BLOCK.getKey(entry);
    }

    @Override
    protected Component label(Block entry) {
        return entry.getName();
    }

    @Override
    protected ItemStack icon(Block entry) {
        return new ItemStack(entry.asItem());
    }

    @Override
    protected List<Entry> applied() {
        List<Entry> list = new ArrayList<>();
        AdventureModePredicate predicate = stack().get(type());
        if (predicate == null) return list;
        DataResult<Tag> encoded = ItemData.encodeComponent(type(), predicate);
        Tag tag = encoded.result().orElse(null);
        if (tag == null) return list;
        List<Tag> predicates = new ArrayList<>();
        if (tag instanceof ListTag l) predicates.addAll(l);
        else predicates.add(tag);
        for (Tag p : predicates) {
            if (p instanceof CompoundTag c && c.size() == 1 && c.get("blocks") instanceof StringTag s) {
                list.add(new Entry(s.value(), p, true));
            } else {
                list.add(new Entry(p.toString(), p, false));
            }
        }
        return list;
    }

    @Override
    protected Component appliedLabel(Entry entry) {
        return entry.simple() ? Component.literal(entry.blocks()) : Component.literal(entry.blocks()).withStyle(ChatFormatting.GRAY);
    }

    private void write(List<Entry> entries) {
        if (entries.isEmpty()) {
            setComponent(type(), null);
            return;
        }
        ListTag list = new ListTag();
        for (Entry e : entries) list.add(e.raw().copy());
        DataResult<AdventureModePredicate> decoded = ItemData.decodeComponent(type(), list);
        if (decoded.result().isPresent()) {
            setComponent(type(), decoded.result().get());
        } else {
            showError(decoded.error().map(err -> err.message()).orElse("Invalid predicate"));
        }
    }

    private void addBlocks(String blocks) {
        List<Entry> entries = applied();
        for (Entry e : entries) {
            if (e.simple() && e.blocks().equals(blocks)) return;
        }
        CompoundTag tag = new CompoundTag();
        tag.putString("blocks", blocks);
        entries.add(new Entry(blocks, tag, true));
        write(entries);
    }

    @Override
    protected void addEntry(Block entry) {
        addBlocks(BuiltInRegistries.BLOCK.getKey(entry).toString());
    }

    @Override
    protected void removeEntry(Entry entry) {
        List<Entry> entries = applied();
        entries.removeIf(e -> e.raw().equals(entry.raw()));
        write(entries);
    }

    @Override
    protected void clearAll() {
        setComponent(type(), null);
    }

    @Override
    protected int addSettings(int x, int y, int w) {
        int half = (w - 4) / 2;
        EditBox tagBox = add(new EditBox(font, x, y + 1, half, 18, Component.translatable("gui.placedestroy.tag")));
        tagBox.setValue(tagText);
        tagBox.setResponder(v -> tagText = v);
        add(StyledButton.of(x + half + 4, y, half, 20, Component.translatable("gui.placedestroy.addtag"), () -> {
            String t = tagText.trim();
            if (!t.isEmpty()) {
                addBlocks(t);
                refresh();
            }
        }));
        return 20;
    }
}
