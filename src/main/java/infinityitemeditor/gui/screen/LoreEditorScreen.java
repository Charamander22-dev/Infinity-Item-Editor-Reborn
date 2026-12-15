package infinityitemeditor.gui.screen;

import infinityitemeditor.core.TextFormat;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.FormatPalette;
import infinityitemeditor.gui.widget.StyledButton;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

/** Lore lines with & formatting codes. */
public class LoreEditorScreen extends ItemEditScreen {
    private final List<String> lines = new ArrayList<>();
    private int page;
    /** The line box of each lore line on this page. */
    private final java.util.Map<EditBox, Integer> boxes = new java.util.LinkedHashMap<>();
    /** The line to focus when the widgets are next built, or -1. */
    private int focusLine = -1;

    public LoreEditorScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.loreeditor"), parent, session);
        loadLines();
    }

    private void loadLines() {
        lines.clear();
        ItemLore lore = stack().get(DataComponents.LORE);
        if (lore != null) {
            for (Component line : lore.lines()) lines.add(TextFormat.toLegacy(line));
        }
    }

    private int rowsPerPage() {
        return Math.max(1, (height - 58 - 60) / 22);
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        add(new FormatPalette(this, 50, 32));
        boxes.clear();
        int rows = rowsPerPage();
        if (focusLine >= 0) page = focusLine / rows;
        int pages = Math.max(1, (lines.size() + rows - 1) / rows);
        page = Math.min(page, pages - 1);
        int start = page * rows;
        int fieldW = width - 20 - 3 * 22;
        for (int r = 0; r < rows && start + r < lines.size(); r++) {
            int index = start + r;
            int y = 58 + r * 22;
            EditBox box = add(new EditBox(font, 10, y, fieldW, 18, Component.literal("Line " + (index + 1))));
            box.setMaxLength(2048);
            box.setValue(lines.get(index));
            box.setResponder(v -> {
                lines.set(index, v);
                save();
            });
            boxes.put(box, index);
            if (focusLine == index) {
                setFocused(box);
                box.moveCursorToEnd(false);
            }
            // Moves wrap around at the ends, as in the 1.16 editor.
            add(StyledButton.of(12 + fieldW, y, 20, 18, Component.literal("↑"), () -> move(index, -1))).active(lines.size() > 1);
            add(StyledButton.of(34 + fieldW, y, 20, 18, Component.literal("↓"), () -> move(index, 1))).active(lines.size() > 1);
            add(StyledButton.of(56 + fieldW, y, 20, 18, Component.literal("x").withStyle(ChatFormatting.RED), () -> {
                lines.remove(index);
                save();
                rebuildWidgets();
            }));
        }
        int by = height - 50;
        int bw = (width - 20 - 16) / 5;
        add(StyledButton.of(10, by, bw, 20, Component.translatable("gui.loreeditor.addline"), () -> {
            if (lines.size() >= ItemLore.MAX_LINES) return;
            lines.add("");
            page = (lines.size() - 1) / rowsPerPage();
            save();
            rebuildWidgets();
        })).active(lines.size() < ItemLore.MAX_LINES);
        add(StyledButton.of(10 + bw + 4, by, bw, 20, Component.literal("<"), () -> {
            page--;
            rebuildWidgets();
        })).active(page > 0);
        add(StyledButton.of(10 + (bw + 4) * 2, by, bw, 20, Component.literal((page + 1) + "/" + pages + " >"), () -> {
            page++;
            rebuildWidgets();
        })).active(page < pages - 1);
        add(StyledButton.of(10 + (bw + 4) * 3, by, bw, 20, Component.translatable("gui.loreeditor.copy"), () -> {
            minecraft.keyboardHandler.setClipboard(String.join("\n", lines));
            showOk(Component.translatable("gui.main.copied"));
        }));
        add(StyledButton.of(10 + (bw + 4) * 4, by, bw, 20, Component.translatable("gui.loreeditor.paste"), () -> {
            String clip = minecraft.keyboardHandler.getClipboard();
            if (clip == null || clip.isEmpty()) return;
            for (String line : clip.split("\\r?\\n")) {
                if (lines.size() < ItemLore.MAX_LINES) lines.add(line);
            }
            save();
            rebuildWidgets();
        }));
        addFooter();
        focusLine = -1;
    }

    /** Enter adds a line below and moves to it; Tab, Up and Down move between lines (wrapping). */
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (getFocused() instanceof EditBox box && boxes.containsKey(box)) {
            int index = boxes.get(box);
            if (event.isConfirmation()) {
                if (lines.size() >= ItemLore.MAX_LINES) return true;
                lines.add(index + 1, "");
                save();
                focusLine = index + 1;
                rebuildWidgets();
                return true;
            }
            int dir = 0;
            if (event.isUp()) dir = -1;
            else if (event.isDown()) dir = 1;
            else if (event.isCycleFocus()) dir = event.hasShiftDown() ? -1 : 1;
            if (dir != 0 && !lines.isEmpty()) {
                int target = Math.floorMod(index + dir, lines.size());
                for (var entry : boxes.entrySet()) {
                    if (entry.getValue() == target) {
                        setFocused(entry.getKey());
                        entry.getKey().moveCursorToEnd(false);
                        return true;
                    }
                }
                // On another page.
                focusLine = target;
                rebuildWidgets();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void move(int index, int dir) {
        if (lines.size() < 2) return;
        int other = Math.floorMod(index + dir, lines.size());
        String tmp = lines.get(index);
        lines.set(index, lines.get(other));
        lines.set(other, tmp);
        save();
        rebuildWidgets();
    }

    private void save() {
        if (lines.isEmpty()) {
            setComponent(DataComponents.LORE, null);
            return;
        }
        List<Component> parsed = new ArrayList<>();
        for (String line : lines) parsed.add(TextFormat.parse(line));
        setComponent(DataComponents.LORE, new ItemLore(parsed));
    }

    @Override
    protected void onStackChanged() {
        if (!stack().has(DataComponents.LORE) && !lines.isEmpty()) {
            // Reset from the footer: reload what the item now has.
            loadLines();
        }
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        g.text(font, Component.translatable("gui.loreeditor.help"), 50, 20, StyleManager.get().mutedColor());
        if (lines.isEmpty()) {
            g.centeredText(font, Component.translatable("gui.loreeditor.empty"), width / 2, 70, StyleManager.get().mutedColor());
        }
    }
}
