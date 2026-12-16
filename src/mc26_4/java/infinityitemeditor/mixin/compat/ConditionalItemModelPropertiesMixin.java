package infinityitemeditor.mixin.compat;

import com.mojang.serialization.MapCodec;
import infinityitemeditor.render.ArmorStandRendering;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperties;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the mod's "minecraft:condition" item model properties while the registry is built (26.4). */
@Mixin(ConditionalItemModelProperties.class)
public abstract class ConditionalItemModelPropertiesMixin {
    @Inject(method = "bootstrap", at = @At("TAIL"))
    private static void infinityitemeditor$register(WritableRegistry<MapCodec<? extends ConditionalItemModelProperty>> registry, CallbackInfo ci) {
        ArmorStandRendering.properties().forEach((id, codec) -> Registry.register(registry, id, codec));
    }
}
