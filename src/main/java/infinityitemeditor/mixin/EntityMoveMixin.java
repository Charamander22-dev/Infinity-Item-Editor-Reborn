package infinityitemeditor.mixin;

import infinityitemeditor.core.ServerGuard;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The Server Guard's speed cap: shortens your own movement before it happens. */
@Mixin(Entity.class)
public abstract class EntityMoveMixin {
    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
    private Vec3 infinityitemeditor$capSpeed(Vec3 delta) {
        return ServerGuard.capMove((Entity) (Object) this, delta);
    }
}
