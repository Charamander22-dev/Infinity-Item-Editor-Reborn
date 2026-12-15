package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.gui.window.WindowManagerScreen;
import infinityitemeditor.gui.window.WindowWidget;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CollectionTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The original's window-based NBT editor: every component of the item in its own window, to move,
 * resize, scroll and close. Clicking inside a window opens that component's editor; the Tree
 * button opens the full NBT tree.
 */
public class NbtWindowsScreen extends WindowManagerScreen {
    private final EditSession session;
    private boolean built;

    public NbtWindowsScreen(@Nullable Screen parent, EditSession session) {
        super(Component.translatable("gui.nbtwindows"), parent);
        this.session = session;
    }

    @Override
    protected void init() {
        if (!built) {
            built = true;
            openAll();
        }
        super.init();
        int w = 90, gap = 4, total = w * 3 + gap * 2, x = width / 2 - total / 2, y = height - 24;
        add(StyledButton.of(x, y, w, 20, Component.translatable("gui.nbtwindows.reopen"), () -> {
            windows.clear();
            openAll();
        }).tooltip(Component.translatable("gui.nbtwindows.help")));
        add(StyledButton.of(x + w + gap, y, w, 20, Component.translatable("gui.nbt"), () -> open(new NbtTreeScreen(this, session))));
        add(StyledButton.of(x + (w + gap) * 2, y, w, 20, Component.translatable("gui.main.back"), this::onClose));
    }

    private void openAll() {
        List<TypedDataComponent<?>> components = new ArrayList<>();
        session.stack.getComponents().forEach(components::add);
        components.sort((a, b) -> ItemData.componentId(a.type()).toString().compareTo(ItemData.componentId(b.type()).toString()));
        int i = 0;
        int ww = Math.max(120, Math.min(220, width / 3)), wh = Math.max(60, Math.min(140, (height - 40) / 3));
        for (TypedDataComponent<?> component : components) {
            if (component.type().isTransient()) continue;
            List<String> firstLines = lines(component);
            if (firstLines.isEmpty()) continue;
            DataComponentType<?> type = component.type();
            Identifier id = ItemData.componentId(type);
            int x = 10 + (i * 18) % Math.max(1, width - ww - 20);
            int y = 22 + (i * 14) % Math.max(1, height - 28 - wh - 24);
            WindowWidget[] self = new WindowWidget[1];
            self[0] = addWindow(new WindowWidget(x, y, ww, wh, Component.literal(id.getPath()), screenSize(), new WindowWidget.Content() {
                private Object shownStack = session.stack;
                private List<String> lines = firstLines;

                @Override
                public int draw(GuiGraphicsExtractor g, Font font, int cx, int cy, int cw, int ch, int scroll, int mouseX, int mouseY) {
                    // The item may have been edited in a component editor: show its current value.
                    if (shownStack != session.stack) {
                        shownStack = session.stack;
                        lines = currentLines(type);
                    }
                    int ly = cy + 2 - scroll;
                    for (String line : lines) {
                        if (ly > cy - 10 && ly < cy + ch) {
                            g.text(font, GuiUtil.ellipsize(font, line, cw - 6), cx + 3, ly, StyleManager.get().textColor());
                        }
                        ly += 10;
                    }
                    return lines.size() * 10 + 4;
                }

                @Override
                public boolean click(double mx, double my, int button, int cx, int cy, int cw, int ch, int scroll) {
                    if (button == 1) {
                        // Right-click: open the nested compounds and lists in child windows.
                        Tag tag = currentTag(type);
                        if (tag != null) openChildren(self[0], tag);
                        return true;
                    }
                    if (BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type) != null) {
                        open(ComponentFormScreen.forType(NbtWindowsScreen.this, session, type));
                        return true;
                    }
                    return false;
                }
            }));
            i++;
        }
    }

    private <T> @Nullable Tag currentTag(DataComponentType<T> type) {
        T value = session.stack.get(type);
        if (value == null) return null;
        return ItemData.encodeComponent(type, value).result().orElse(null);
    }

    /** Opens a child window for every compound or list directly inside the tag. */
    private void openChildren(WindowWidget parent, Tag tag) {
        // Close the windows this one opened before, so right-click again refreshes them.
        for (WindowWidget old : new ArrayList<>(parent.children)) {
            windows.removeAll(old.withDescendants());
        }
        parent.children.clear();
        List<String> names = new ArrayList<>();
        List<Tag> tags = new ArrayList<>();
        if (tag instanceof CompoundTag compound) {
            for (String key : compound.keySet()) {
                Tag child = compound.get(key);
                if (child instanceof CompoundTag || child instanceof CollectionTag) {
                    names.add(key);
                    tags.add(child);
                }
            }
        } else if (tag instanceof CollectionTag list) {
            for (int i = 0; i < list.size(); i++) {
                Tag child = list.get(i);
                if (child instanceof CompoundTag || child instanceof CollectionTag) {
                    names.add("[" + i + "]");
                    tags.add(child);
                }
            }
        }
        int ww = Math.max(100, parent.width - 20), wh = Math.max(50, parent.height - 20);
        for (int i = 0; i < tags.size() && i < 16; i++) {
            Tag child = tags.get(i);
            List<String> lines = new ArrayList<>();
            for (String line : ItemData.toPrettySnbt(child).split("\n")) lines.add(line.replace("\t", "  "));
            Component title = Component.literal(parent.title.getString() + " › " + names.get(i));
            WindowWidget[] self = new WindowWidget[1];
            self[0] = addChildWindow(parent, new WindowWidget(parent.x + 12 + i * 8, parent.y + 16 + i * 8, ww, wh, title, screenSize(), new WindowWidget.Content() {
                @Override
                public int draw(GuiGraphicsExtractor g, Font font, int cx, int cy, int cw, int ch, int scroll, int mouseX, int mouseY) {
                    int ly = cy + 2 - scroll;
                    for (String line : lines) {
                        if (ly > cy - 10 && ly < cy + ch) {
                            g.text(font, ItemData.highlightSnbt(GuiUtil.ellipsize(font, line, cw - 6)), cx + 3, ly, StyleManager.get().textColor());
                        }
                        ly += 10;
                    }
                    return lines.size() * 10 + 4;
                }

                @Override
                public boolean click(double mx, double my, int button, int cx, int cy, int cw, int ch, int scroll) {
                    if (button == 1) {
                        openChildren(self[0], child);
                        return true;
                    }
                    return false;
                }
            }));
        }
    }

    private <T> List<String> currentLines(DataComponentType<T> type) {
        T value = session.stack.get(type);
        if (value == null) return List.of("(removed)");
        return lines(new TypedDataComponent<>(type, value));
    }

    private static <T> List<String> lines(TypedDataComponent<T> component) {
        List<String> lines = new ArrayList<>();
        Tag tag = ItemData.encodeComponent(component.type(), component.value()).result().orElse(null);
        if (tag == null) return lines;
        for (String line : ItemData.toPrettySnbt(tag).split("\n")) lines.add(line.replace("\t", "  "));
        return lines;
    }
}
