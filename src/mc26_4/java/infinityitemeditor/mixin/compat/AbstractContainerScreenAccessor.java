package infinityitemeditor.mixin.compat;

import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The slot widget under the mouse, for the save-to-collection key (26.4). Use McCompat.hoveredSlot. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Invoker("getHoveredSlot")
    @Nullable SlotWidget infinityitemeditor$getHoveredSlot();
}
