package infinityitemeditor.tooltip;

import infinityitemeditor.config.Config;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** The contents of a container item, shown as a grid in its tooltip. */
public record ContainerPreview(List<ItemStack> items, int rows, int tint) implements TooltipComponent {
    public static final int COLUMNS = 9;
    private static final int MAX_ROWS = 6;

    /** A preview for the stack, or null when it holds nothing or the preview is off. */
    public static @Nullable ContainerPreview of(ItemStack stack) {
        Config config = Config.get();
        if (!config.containerTooltipPreview || stack.isEmpty()) return null;
        ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
        if (contents == null || contents.nonEmptyItemCopyStream().findAny().isEmpty()) return null;
        int size = Math.min(COLUMNS * MAX_ROWS, Math.max(27, contents.size()));
        int rows = Math.max(1, (size + COLUMNS - 1) / COLUMNS);
        NonNullList<ItemStack> items = NonNullList.withSize(Math.max(rows * COLUMNS, contents.size()), ItemStack.EMPTY);
        contents.copyInto(items);
        int tint = -1;
        if (config.shulkerColorInPreview && stack.getItem() instanceof BlockItem blockItem
                && blockItem.getBlock() instanceof ShulkerBoxBlock shulker) {
            DyeColor color = shulker.getColor();
            tint = color == null ? 0x8E6A8E : infinityitemeditor.core.DyeColors.texture(color) & 0xFFFFFF;
        }
        return new ContainerPreview(List.copyOf(items.subList(0, rows * COLUMNS)), rows, tint);
    }
}
