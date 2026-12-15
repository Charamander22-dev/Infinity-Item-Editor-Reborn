package infinityitemeditor.tabs;

import infinityitemeditor.InfinityItemEditor;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;

import java.util.Set;

/**
 * Wraps a tab's output so that a bad stack can never break the creative inventory (or
 * mods that read every tab, such as JEI): empty stacks are skipped, counts are set to 1,
 * duplicates are dropped, and an exception from one item only skips that item.
 */
final class SafeOutput {
    private final CreativeModeTab.Output output;
    private final CreativeModeTab.TabVisibility visibility;
    private final Set<ItemStack> seen = ItemStackLinkedSet.createTypeAndComponentsSet();
    private int failures;

    SafeOutput(CreativeModeTab.Output output, CreativeModeTab.TabVisibility visibility) {
        this.output = output;
        this.visibility = visibility;
    }

    void accept(ItemStack stack) {
        accept(stack, 1);
    }

    /** Adds the stack with a count, clamped to 1..its max stack size. */
    void accept(ItemStack stack, int count) {
        if (stack == null || stack.isEmpty()) return;
        try {
            ItemStack one = stack.copyWithCount(Math.max(1, Math.min(count, stack.getMaxStackSize())));
            if (!seen.add(one)) return;
            output.accept(one, visibility);
        } catch (RuntimeException e) {
            if (failures++ < 3) {
                InfinityItemEditor.LOGGER.warn("Skipped an item in a creative tab: {}", e.toString());
            }
        }
    }

    int size() {
        return seen.size();
    }
}
