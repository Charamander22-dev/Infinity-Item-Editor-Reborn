package infinityitemeditor.collection;

import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.core.ItemData;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Items saved with "Save to collection", shown in the Saved Items creative tab. Stored one SNBT
 * item per line in config/infinityitemeditor/saved_items.snbt, so the file can be edited by hand.
 * A line that no longer parses (an item removed by an update) is kept in the file but skipped.
 */
public final class SavedItems {
    private static List<String> lines;

    private SavedItems() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(InfinityItemEditor.MODID).resolve("saved_items.snbt");
    }

    private static List<String> lines() {
        if (lines == null) {
            lines = new ArrayList<>();
            Path file = file();
            if (Files.isRegularFile(file)) {
                try {
                    for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                        if (!line.isBlank() && !line.startsWith("#")) lines.add(line.trim());
                    }
                } catch (IOException e) {
                    InfinityItemEditor.LOGGER.warn("Could not read saved items", e);
                }
            }
        }
        return lines;
    }

    public static List<ItemStack> items() {
        List<ItemStack> result = new ArrayList<>();
        for (String line : lines()) {
            ItemData.fromSnbt(line).result().ifPresent(stack -> {
                if (!stack.isEmpty()) result.add(stack);
            });
        }
        return result;
    }

    /** Saves the item (count 1); false when it was empty or already saved. */
    public static boolean add(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String snbt = ItemData.toSnbt(stack.copyWithCount(1));
        if (lines().contains(snbt)) return false;
        lines().add(snbt);
        save();
        return true;
    }

    public static boolean remove(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String snbt = ItemData.toSnbt(stack.copyWithCount(1));
        if (!lines().remove(snbt)) return false;
        save();
        return true;
    }

    public static boolean contains(ItemStack stack) {
        return !stack.isEmpty() && lines().contains(ItemData.toSnbt(stack.copyWithCount(1)));
    }

    private static void save() {
        Path file = file();
        try {
            Files.createDirectories(file.getParent());
            List<String> out = new ArrayList<>();
            out.add("# Infinity Item Editor saved items: one item per line, as SNBT");
            out.addAll(lines());
            Files.write(file, out, StandardCharsets.UTF_8);
        } catch (IOException e) {
            InfinityItemEditor.LOGGER.warn("Could not save items", e);
        }
    }
}
