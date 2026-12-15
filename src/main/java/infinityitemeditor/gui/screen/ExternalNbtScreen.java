package infinityitemeditor.gui.screen;

import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.gui.widget.StyledCycle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Edit the item in an external program (the original's NBTExplorer screen). Open writes the item
 * to a temporary file and opens it: with NBTExplorer if it is in
 * infinityitemeditor-data/nbtexplorer/NBTExplorer.exe, otherwise with the program your system uses
 * for the file type. Reload reads the file back into the editor; Save puts the item in your hand.
 */
public class ExternalNbtScreen extends ItemEditScreen {
    private static boolean asText = true;
    private @Nullable Path file;
    private @Nullable Process process;

    public ExternalNbtScreen(@Nullable Screen parent, EditSession session) {
        super(Component.translatable("gui.externalnbt"), parent, session);
    }

    private static Path dataDir() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("infinityitemeditor-data");
    }

    @Override
    protected void init() {
        previewScale = 2;
        previewX = width / 2 - 16;
        previewY = 30;
        int y = height / 2 + 10;
        int w = 80, gap = 6, total = w * 4 + gap * 3, x = width / 2 - total / 2;
        add(new StyledCycle<>(x, y, w, 20, Component.empty(), List.of(Boolean.TRUE, Boolean.FALSE), asText,
                v -> Component.translatable(v ? "gui.externalnbt.snbt" : "gui.externalnbt.dat"), v -> {
            asText = v;
            file = null;
        }));
        add(StyledButton.of(x + (w + gap), y, w, 20, Component.translatable("gui.externalnbt.open"), this::openFile));
        add(StyledButton.of(x + (w + gap) * 2, y, w, 20, Component.translatable("gui.externalnbt.reload"), this::reload));
        add(StyledButton.of(x + (w + gap) * 3, y, w, 20, Component.translatable("gui.main.save"), () -> {
            session.save();
            showOk(Component.translatable("gui.main.saved"));
        }));
        backButton(width / 2 - 50, height - 24, 100);
    }

    private void openFile() {
        try {
            Path dir = dataDir().resolve("temp");
            Files.createDirectories(dir);
            if (file == null) {
                file = Files.createTempFile(dir, "external", asText ? ".snbt" : ".dat");
                file.toFile().deleteOnExit();
            }
            CompoundTag tag = ItemData.toTag(stack());
            if (asText) {
                Files.writeString(file, ItemData.toPrettySnbt(tag), StandardCharsets.UTF_8);
            } else {
                NbtIo.writeCompressed(tag, file);
            }
            Path explorer = dataDir().resolve("nbtexplorer").resolve("NBTExplorer.exe");
            if (!asText && Files.isRegularFile(explorer)) {
                if (process != null) process.destroy();
                process = new ProcessBuilder(explorer.toString(), file.toString()).start();
            } else {
                openWithSystem(file);
            }
            showOk(Component.translatable("gui.externalnbt.opened", file.getFileName().toString()));
        } catch (IOException | RuntimeException e) {
            InfinityItemEditor.LOGGER.warn("Could not open the item externally", e);
            showError("Could not open: " + e.getMessage());
        }
    }

    /** Opens a file with the program the system uses for its type. */
    private static void openWithSystem(Path path) throws IOException {
        String file = path.toAbsolutePath().toString();
        ProcessBuilder builder = switch (Util.getPlatform()) {
            case WINDOWS -> new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", file);
            case OSX -> new ProcessBuilder("open", file);
            default -> new ProcessBuilder("xdg-open", file);
        };
        builder.start();
    }

    private void reload() {
        if (file == null || !Files.isRegularFile(file)) {
            showError("Open the item first");
            return;
        }
        try {
            if (asText) {
                if (apply(ItemData.fromSnbt(Files.readString(file, StandardCharsets.UTF_8).trim()))) {
                    showOk(Component.translatable("gui.externalnbt.reloaded"));
                }
            } else {
                CompoundTag tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
                if (apply(ItemData.fromTag(tag))) {
                    showOk(Component.translatable("gui.externalnbt.reloaded"));
                }
            }
        } catch (IOException | RuntimeException e) {
            showError("Could not read the file: " + e.getMessage());
        }
    }

    @Override
    public void removed() {
        super.removed();
        if (process != null) process.destroy();
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        g.centeredText(font, Component.translatable("gui.externalnbt.help"), width / 2, height / 2 - 10, StyleManager.get().mutedColor());
    }
}
