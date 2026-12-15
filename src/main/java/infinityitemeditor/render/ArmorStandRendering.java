package infinityitemeditor.render;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import infinityitemeditor.InfinityItemEditor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperties;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import org.jspecify.annotations.Nullable;

/**
 * The armor stand item properties (the original's ArmorStandRendering, whose nobaseplate and
 * showarms overrides it left commented out). Item model definitions and resource packs can test
 * them in a "minecraft:condition" model:
 * <ul>
 *     <li>{@code "property": "infinityitemeditor:nobaseplate"}</li>
 *     <li>{@code "property": "infinityitemeditor:showarms"}</li>
 *     <li>{@code "property": "infinityitemeditor:entity_flag", "flag": "Small"}, for any boolean
 *     of the item's entity_data.</li>
 * </ul>
 */
public final class ArmorStandRendering {
    private ArmorStandRendering() {
    }

    /** True when the item's entity_data has the boolean tag {@code flag} set. */
    public record EntityFlag(String flag) implements ConditionalItemModelProperty {
        public static final MapCodec<EntityFlag> MAP_CODEC = Codec.STRING.fieldOf("flag").xmap(EntityFlag::new, EntityFlag::flag);
        static final MapCodec<EntityFlag> NO_BASE_PLATE = MapCodec.unit(new EntityFlag("NoBasePlate"));
        static final MapCodec<EntityFlag> SHOW_ARMS = MapCodec.unit(new EntityFlag("ShowArms"));

        @Override
        public boolean get(ItemStack itemStack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext displayContext) {
            TypedEntityData<EntityType<?>> data = itemStack.get(DataComponents.ENTITY_DATA);
            return data != null && data.getUnsafe().getBooleanOr(flag, false);
        }

        @Override
        public MapCodec<EntityFlag> type() {
            return switch (flag) {
                case "NoBasePlate" -> NO_BASE_PLATE;
                case "ShowArms" -> SHOW_ARMS;
                default -> MAP_CODEC;
            };
        }
    }

    public static void register() {
        ConditionalItemModelProperties.ID_MAPPER.put(id("nobaseplate"), EntityFlag.NO_BASE_PLATE);
        ConditionalItemModelProperties.ID_MAPPER.put(id("showarms"), EntityFlag.SHOW_ARMS);
        ConditionalItemModelProperties.ID_MAPPER.put(id("entity_flag"), EntityFlag.MAP_CODEC);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, path);
    }
}
