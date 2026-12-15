package infinityitemeditor.gui.screen;

import infinityitemeditor.core.TextFormat;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.FormatPalette;
import infinityitemeditor.gui.widget.NumberSlider;
import infinityitemeditor.gui.widget.StyledButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** A written book: title, author, generation and pages with & formatting codes. */
public class BookScreen extends ItemEditScreen {
    private String title;
    private String author;
    private int generation;
    private final List<String> pages = new ArrayList<>();
    private int page;

    public BookScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.book"), parent, session);
        WrittenBookContent book = stack().get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (book != null) {
            title = book.title().raw();
            author = book.author();
            generation = book.generation();
            for (Filterable<Component> p : book.pages()) pages.add(TextFormat.toLegacy(p.raw()));
        } else {
            title = "Book";
            author = minecraft().player != null ? minecraft().player.getGameProfile().name() : "";
        }
        if (pages.isEmpty()) pages.add("");
    }

    private static net.minecraft.client.Minecraft minecraft() {
        return net.minecraft.client.Minecraft.getInstance();
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        page = Math.max(0, Math.min(page, pages.size() - 1));
        int w = width - 20;
        EditBox titleBox = add(new EditBox(font, 50, 24, (w - 44) / 2, 18, Component.translatable("gui.book.title")));
        titleBox.setMaxLength(WrittenBookContent.TITLE_MAX_LENGTH);
        titleBox.setValue(title);
        titleBox.setResponder(v -> {
            title = v;
            write();
        });
        EditBox authorBox = add(new EditBox(font, 54 + (w - 44) / 2, 24, (w - 44) / 2 - 4, 18, Component.translatable("gui.book.author")));
        authorBox.setMaxLength(256);
        authorBox.setValue(author);
        authorBox.setResponder(v -> {
            author = v;
            write();
        });
        add(NumberSlider.ofInt(50, 46, 150, 18, Component.translatable("gui.book.generation"), 0, WrittenBookContent.MAX_GENERATION, generation, v -> {
            generation = v;
            write();
        }));
        add(new FormatPalette(this, 206, 50));
        MultiLineEditBox pageBox = add(MultiLineEditBox.builder().setX(10).setY(70).build(font, w, height - 70 - 80, Component.translatable("gui.book.page")));
        pageBox.setCharacterLimit(WrittenBookContent.PAGE_LENGTH * 4);
        pageBox.setValue(pages.get(page));
        pageBox.setValueListener(v -> {
            pages.set(page, v);
            write();
        });
        int by = height - 50;
        int bw = (w - 16) / 5;
        add(StyledButton.of(10, by, bw, 20, Component.literal("<"), () -> {
            page--;
            rebuildWidgets();
        })).active(page > 0);
        add(StyledButton.of(10 + bw + 4, by, bw, 20, Component.literal((page + 1) + "/" + pages.size() + " >"), () -> {
            page++;
            rebuildWidgets();
        })).active(page < pages.size() - 1);
        add(StyledButton.of(10 + (bw + 4) * 2, by, bw, 20, Component.translatable("gui.book.addpage"), () -> {
            pages.add(page + 1, "");
            page++;
            write();
            rebuildWidgets();
        }));
        add(StyledButton.of(10 + (bw + 4) * 3, by, bw, 20, Component.translatable("gui.book.removepage"), () -> {
            if (pages.size() > 1) {
                pages.remove(page);
                write();
                rebuildWidgets();
            }
        })).active(pages.size() > 1);
        add(StyledButton.of(10 + (bw + 4) * 4, by, bw, 20, Component.translatable("gui.book.makebook"), () -> {
            apply(infinityitemeditor.core.ItemData.withItem(stack(), Items.WRITTEN_BOOK));
            write();
        }));
        addFooter();
    }

    private void write() {
        List<Filterable<Component>> content = new ArrayList<>();
        for (String p : pages) content.add(Filterable.passThrough(TextFormat.parse(p)));
        String t = title.length() > WrittenBookContent.TITLE_MAX_LENGTH ? title.substring(0, WrittenBookContent.TITLE_MAX_LENGTH) : title;
        setComponent(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(new Filterable<>(t, Optional.empty()), author, generation, content, true));
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        if (!stack().is(Items.WRITTEN_BOOK)) {
            g.text(font, Component.translatable("gui.book.notbook"), 10, height - 62, StyleManager.get().mutedColor());
        }
    }
}
