package infinityitemeditor.gui.screen;

import com.mojang.serialization.DataResult;
import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.ContextMenu;
import infinityitemeditor.gui.widget.ScrollList;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.render.NBTIcons;
import infinityitemeditor.render.TreeIcons;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CollectionTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * The item's complete data as a tree. Select a tag to change its value, rename it, delete
 * it or add children. Every change is checked against the game's item codec and applied
 * when valid; an invalid tree stays here, so it can be fixed.
 */
public class NbtTreeScreen extends ItemEditScreen {
    private record Node(String path, @Nullable String key, int index, Tag tag, @Nullable Tag parent, int depth) {
        boolean isContainer() {
            return tag instanceof CompoundTag || tag instanceof CollectionTag;
        }

        int childCount() {
            if (tag instanceof CompoundTag c) return c.size();
            if (tag instanceof CollectionTag l) return l.size();
            return 0;
        }
    }

    private CompoundTag root;
    private final Set<String> expanded = new HashSet<>();
    private @Nullable String selectedPath;
    private ScrollList<Node> list;
    private EditBox keyBox;
    private EditBox valueBox;
    private boolean dirty;
    private @Nullable ContextMenu menu;

    public NbtTreeScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.nbt"), parent, session);
        expanded.add("");
        expanded.add("/components");
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        if (root == null) root = ItemData.toTag(stack());
        int listW = width - 20;
        int listH = height - 58 - 84;
        double scroll = list != null ? list.getScroll() : 0;
        list = add(new ScrollList<>(10, 58, listW, listH, 11, this::renderNode, (node, i, event, lx) -> {
            int toggleX = node.depth() * 10;
            if (event.button() == 1) {
                select(node);
                openMenu(node, event.x(), event.y());
            } else if (node.isContainer() && lx >= toggleX && lx < toggleX + 10) {
                if (!expanded.remove(node.path())) expanded.add(node.path());
                refreshList();
            } else {
                select(node);
            }
        }));
        refreshList();
        list.setScroll(scroll);

        int y = height - 80;
        keyBox = add(new EditBox(font, 10, y, 140, 18, Component.translatable("gui.nbt.key")));
        keyBox.setHint(Component.translatable("gui.nbt.key").withStyle(ChatFormatting.DARK_GRAY));
        keyBox.setMaxLength(256);
        valueBox = add(new EditBox(font, 154, y, width - 164, 18, Component.translatable("gui.nbt.value")));
        valueBox.setHint(Component.translatable("gui.nbt.value.hint").withStyle(ChatFormatting.DARK_GRAY));
        valueBox.setMaxLength(Integer.MAX_VALUE);
        Node sel = selected();
        if (sel != null) {
            keyBox.setValue(sel.key() != null ? sel.key() : "");
            valueBox.setValue(sel.tag().toString());
        }

        y += 22;
        int bw = (width - 20 - 5 * 4) / 6;
        add(StyledButton.of(10, y, bw, 20, Component.translatable("gui.nbt.set"), this::setValue));
        add(StyledButton.of(10 + (bw + 4), y, bw, 20, Component.translatable("gui.nbt.rename"), this::rename));
        add(StyledButton.of(10 + (bw + 4) * 2, y, bw, 20, Component.translatable("gui.nbt.addchild"), this::addChild))
                .tooltip(Component.translatable("gui.nbt.addchild.tooltip"));
        add(StyledButton.of(10 + (bw + 4) * 3, y, bw, 20, Component.translatable("gui.nbt.delete"), this::delete));
        add(StyledButton.of(10 + (bw + 4) * 4, y, bw, 20, Component.translatable("gui.nbt.expandall"), () -> {
            expandAll(root, "");
            refreshList();
        }));
        add(StyledButton.of(10 + (bw + 4) * 5, y, bw, 20, Component.translatable("gui.component.reload"), () -> {
            root = ItemData.toTag(stack());
            dirty = false;
            refreshList();
        }));
        addFooter();
    }

    private void expandAll(Tag tag, String path) {
        expanded.add(path);
        if (tag instanceof CompoundTag c) {
            for (String key : c.keySet()) expandAll(c.get(key), path + "/" + key);
        } else if (tag instanceof CollectionTag l) {
            for (int i = 0; i < l.size(); i++) expandAll(l.get(i), path + "/" + i);
        }
    }

    private void refreshList() {
        List<Node> nodes = new ArrayList<>();
        collect(nodes, root, null, null, -1, "", 0);
        list.setEntries(nodes);
    }

    private void collect(List<Node> out, Tag tag, @Nullable Tag parent, @Nullable String key, int index, String path, int depth) {
        Node node = new Node(path, key, index, tag, parent, depth);
        out.add(node);
        if (!expanded.contains(path)) return;
        if (tag instanceof CompoundTag c) {
            for (String childKey : new TreeSet<>(c.keySet())) {
                collect(out, c.get(childKey), tag, childKey, -1, path + "/" + childKey, depth + 1);
            }
        } else if (tag instanceof CollectionTag l) {
            for (int i = 0; i < l.size(); i++) {
                collect(out, l.get(i), tag, null, i, path + "/" + i, depth + 1);
            }
        }
    }

    private @Nullable Node selected() {
        if (selectedPath == null || list == null) return null;
        for (Node node : list.entries()) {
            if (node.path().equals(selectedPath)) return node;
        }
        return null;
    }

    private void select(Node node) {
        selectedPath = node.path();
        keyBox.setValue(node.key() != null ? node.key() : "");
        valueBox.setValue(node.tag().toString());
    }

    private void renderNode(GuiGraphicsExtractor g, Node node, int i, int x, int y, int w, int h, boolean hovered, int mx, int my) {
        boolean isSelected = node.path().equals(selectedPath);
        if (isSelected) g.fill(x, y, x + w, y + h, 0x60FFFFFF);
        else if (hovered) g.fill(x, y, x + w, y + h, 0x30FFFFFF);
        int tx = x + node.depth() * 10;
        // Tree lines, as the original NBTNodeControl drew them.
        int line = (StyleManager.get().accentColor() & 0x00FFFFFF) | 0x80000000;
        if (node.depth() > 0) {
            g.fill(tx - 6, y - 1, tx - 5, y + h / 2 + 1, line);
            g.fill(tx - 6, y + h / 2, tx, y + h / 2 + 1, line);
        }
        if (node.isContainer()) {
            (expanded.contains(node.path()) ? TreeIcons.EXPANDED : TreeIcons.COLLAPSED).renderIcon(g, tx, y + 1);
        }
        NBTIcons.of(node.tag()).renderIcon(g, tx + 10, y, 10);
        tx += 10;
        String name = node.key() != null ? node.key() : (node.index() >= 0 ? "[" + node.index() + "]" : "item");
        String label;
        int color;
        if (node.tag() instanceof CompoundTag) {
            label = name + " {" + node.childCount() + "}";
            color = 0xFF55FFFF;
        } else if (node.tag() instanceof CollectionTag) {
            label = name + " [" + node.childCount() + "]";
            color = 0xFFFFAA00;
        } else {
            // Values in the NBT colors, and what the value means where it is obvious.
            Component text = Component.empty()
                    .append(Component.literal(name).withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(": ").withStyle(ChatFormatting.WHITE))
                    .append(ItemData.highlightSnbt(node.tag().toString()));
            int maxW = w - (tx - x) - 14;
            Integer swatch = null;
            ItemStack icon = ItemStack.EMPTY;
            String lower = name.toLowerCase(java.util.Locale.ROOT);
            if (node.tag() instanceof IntTag it && (lower.contains("color") || lower.contains("rgb"))) {
                swatch = it.intValue();
                maxW -= 12;
            } else if (node.tag() instanceof StringTag st && (lower.equals("id") || lower.equals("item"))) {
                icon = ItemData.itemById(st.value()).map(ItemStack::new).orElse(ItemStack.EMPTY);
                if (!icon.isEmpty()) maxW -= 12;
            }
            var shown = infinityitemeditor.gui.GuiUtil.ellipsize(font, text, maxW);
            g.text(font, shown, tx + 12, y + 1, 0xFFFFFFFF);
            int after = tx + 14 + font.width(shown);
            if (swatch != null) {
                g.fill(after, y + 1, after + 9, y + 10, 0xFF000000);
                g.fill(after + 1, y + 2, after + 8, y + 9, 0xFF000000 | swatch);
            } else if (!icon.isEmpty()) {
                infinityitemeditor.gui.GuiUtil.bigItem(g, icon, after, y, 0.625f);
            }
            return;
        }
        g.text(font, infinityitemeditor.gui.GuiUtil.ellipsize(font, label, w - (tx - x) - 14), tx + 12, y + 1, color);
    }

    // ---------------------------------------------------------------- edits

    private @Nullable Tag parseValue() {
        DataResult<Tag> parsed = ItemData.parseSnbt(valueBox.getValue());
        if (parsed.result().isEmpty()) {
            showError(parsed.error().map(e -> e.message()).orElse("Invalid SNBT"));
            return null;
        }
        return parsed.result().get();
    }

    private void setValue() {
        Node node = selected();
        if (node == null) return;
        Tag value = parseValue();
        if (value == null) return;
        if (node.parent() == null) {
            if (!(value instanceof CompoundTag compound)) {
                showError("The item itself must be a compound");
                return;
            }
            root = compound;
        } else if (node.parent() instanceof CompoundTag parent) {
            parent.put(node.key(), value);
        } else if (node.parent() instanceof CollectionTag parent) {
            if (!parent.setTag(node.index(), value)) {
                showError("That value does not fit in this list");
                return;
            }
        }
        changed();
    }

    private void rename() {
        Node node = selected();
        if (node == null || !(node.parent() instanceof CompoundTag parent) || node.key() == null) {
            showError("Only named tags can be renamed");
            return;
        }
        String newKey = keyBox.getValue();
        if (newKey.isEmpty() || parent.contains(newKey)) {
            showError("Choose a new, unused name");
            return;
        }
        Tag tag = parent.remove(node.key());
        parent.put(newKey, tag);
        selectedPath = node.path().substring(0, node.path().lastIndexOf('/') + 1) + newKey;
        changed();
    }

    private void addChild() {
        Node node = selected();
        if (node == null || !node.isContainer()) {
            showError("Select a compound or a list first");
            return;
        }
        Tag value = parseValue();
        if (value == null) return;
        if (node.tag() instanceof CompoundTag compound) {
            String key = keyBox.getValue();
            if (key.isEmpty() || key.equals(node.key())) {
                showError("Type the new tag's name in the key field");
                return;
            }
            compound.put(key, value);
        } else if (node.tag() instanceof CollectionTag collection) {
            if (!collection.addTag(collection.size(), value)) {
                showError("That value does not fit in this list");
                return;
            }
        }
        expanded.add(node.path());
        changed();
    }

    private void delete() {
        Node node = selected();
        if (node == null || node.parent() == null) return;
        if (node.parent() instanceof CompoundTag parent) {
            parent.remove(node.key());
        } else if (node.parent() instanceof CollectionTag parent) {
            parent.remove(node.index());
        }
        selectedPath = null;
        changed();
    }

    // ---------------------------------------------------------------- context menu

    private void openMenu(Node node, double mx, double my) {
        List<ContextMenu.Option> add = new ArrayList<>();
        String[] names = {"byte", "short", "int", "long", "float", "double", "string", "compound", "list", "bytearray", "intarray", "longarray"};
        Tag[] blanks = {ByteTag.valueOf((byte) 0), ShortTag.valueOf((short) 0), IntTag.valueOf(0), LongTag.valueOf(0L), FloatTag.valueOf(0f),
                DoubleTag.valueOf(0d), StringTag.valueOf(""), new CompoundTag(), new ListTag(), new ByteArrayTag(new byte[0]),
                new IntArrayTag(new int[0]), new LongArrayTag(new long[0])};
        for (int k = 0; k < names.length; k++) {
            Tag blank = blanks[k];
            String name = names[k];
            add.add(ContextMenu.Option.of(Component.translatable("gui.nbt.type." + name), () -> insertChild(node, "new_" + name, blank.copy())));
        }
        List<ContextMenu.Option> options = new ArrayList<>();
        options.add(ContextMenu.Option.of(Component.translatable("gui.nbt.menu.copy"),
                () -> minecraft.keyboardHandler.setClipboard(node.tag().toString())));
        options.add(ContextMenu.Option.of(Component.translatable("gui.nbt.menu.paste"), () -> {
            valueBox.setValue(minecraft.keyboardHandler.getClipboard());
            setValue();
        }));
        options.add(ContextMenu.Option.of(Component.translatable("gui.nbt.menu.pastechild"), node::isContainer, () -> {
            DataResult<Tag> parsed = ItemData.parseSnbt(minecraft.keyboardHandler.getClipboard());
            if (parsed.result().isEmpty()) {
                showError(parsed.error().map(e -> e.message()).orElse("Invalid SNBT"));
                return;
            }
            insertChild(node, "pasted", parsed.result().get());
        }));
        options.add(ContextMenu.Option.sub(Component.translatable("gui.nbt.menu.add"), add));
        options.add(ContextMenu.Option.of(Component.translatable("gui.nbt.menu.duplicate"), () -> node.parent() != null, () -> {
            if (node.parent() instanceof CompoundTag parent && node.key() != null) {
                parent.put(unusedKey(parent, node.key() + "_copy"), node.tag().copy());
                changed();
            } else if (node.parent() instanceof CollectionTag parent) {
                if (parent.addTag(node.index() + 1, node.tag().copy())) changed();
                else showError("That value does not fit in this list");
            }
        }));
        options.add(ContextMenu.Option.of(Component.translatable("gui.nbt.menu.expand"), node::isContainer, () -> {
            expandAll(node.tag(), node.path());
            refreshList();
        }));
        options.add(ContextMenu.Option.of(Component.translatable("gui.nbt.menu.collapse"), node::isContainer, () -> {
            expanded.removeIf(p -> p.equals(node.path()) || p.startsWith(node.path() + "/"));
            refreshList();
        }));
        options.add(ContextMenu.Option.of(Component.translatable("gui.nbt.delete"), () -> node.parent() != null, this::delete));
        menu = new ContextMenu(font, options, (int) mx, (int) my, width, height);
    }

    private static String unusedKey(CompoundTag tag, String base) {
        String key = base;
        for (int n = 2; tag.contains(key); n++) key = base + "_" + n;
        return key;
    }

    private void insertChild(Node node, String key, Tag value) {
        if (node.tag() instanceof CompoundTag compound) {
            compound.put(unusedKey(compound, key), value);
        } else if (node.tag() instanceof CollectionTag collection) {
            if (!collection.addTag(collection.size(), value)) {
                showError("That value does not fit in this list");
                return;
            }
        } else {
            return;
        }
        expanded.add(node.path());
        changed();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (menu != null) {
            if (!menu.click(event.x(), event.y())) menu = null;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (menu != null && event.isEscape()) {
            menu = null;
            return true;
        }
        return super.keyPressed(event);
    }

    /** Tries the edited tree as an item. Applied when valid; kept for fixing when not. */
    private void changed() {
        dirty = true;
        DataResult<ItemStack> result = ItemData.fromTag(root);
        if (result.result().isPresent()) {
            session.stack = result.result().get();
            dirty = false;
            showOk(Component.translatable("gui.component.applied"));
        } else {
            showError(result.error().map(e -> e.message()).orElse("Invalid item"));
        }
        refreshList();
    }

    @Override
    protected void onStackChanged() {
        root = ItemData.toTag(stack());
        dirty = false;
        if (list != null) refreshList();
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        g.text(font, Component.translatable("gui.nbt.help"), 50, 26, StyleManager.get().mutedColor());
        if (dirty) {
            g.text(font, Component.translatable("gui.nbt.invalid").withStyle(ChatFormatting.RED), 50, 38, 0xFFFFFFFF);
        }
        if (menu != null) menu.extract(g, mouseX, mouseY, width, height);
    }
}
