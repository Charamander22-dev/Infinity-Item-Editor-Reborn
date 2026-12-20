package infinityitemeditor.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import infinityitemeditor.mixin.LivingEntityRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.DolphinCarryingItemLayer;
import net.minecraft.client.renderer.entity.layers.FoxHeldItemLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.PandaHoldsItemLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Every mob can hold items (its equipment, set with the entity editor or commands), but most
 * renderers never draw them: iron and snow golems, endermen, animals and so on. This adds a
 * hand layer to every mob renderer that has none: the item goes in the arm when the model has
 * arms, in the mouth when it has a head, and in front of the body otherwise. It follows the
 * model's animation, so a golem swings its sword as it walks.
 */
public final class MobHeldItems {
    /** The two hand items, filled when the mob's render state is extracted. */
    public record Hands(ItemStackRenderState right, ItemStackRenderState left) {
    }

    private static final Map<LivingEntityRenderState, Hands> STATE_HANDS = Collections.synchronizedMap(new WeakHashMap<>());
    /** Renderers we already inspected for held-item layers. */
    private static final Set<LivingEntityRenderer<?, ?, ?>> CHECKED = Collections.synchronizedSet(Collections.newSetFromMap(new IdentityHashMap<>()));
    /** Renderers that got the layer: only their states are filled. */
    private static final Set<LivingEntityRenderer<?, ?, ?>> WITH_LAYER = Collections.synchronizedSet(Collections.newSetFromMap(new IdentityHashMap<>()));
    /** Where each model holds things, worked out once per model. */
    private static final Map<EntityModel<?>, Anchors> ANCHORS = Collections.synchronizedMap(new WeakHashMap<>());

    private MobHeldItems() {
    }

    public static void register() {
        // Layer registration happens lazily per LivingEntityRenderer in extract() so it works across Fabric, NeoForge, and Forge.
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void ensureLayer(LivingEntityRenderer<?, ?, ?> renderer) {
        if (!CHECKED.add(renderer)) return;
        List<RenderLayer<?, ?>> layers = (List<RenderLayer<?, ?>>) (List<?>) ((LivingEntityRendererAccessor) renderer).infinityitemeditor$layers();
        for (RenderLayer<?, ?> layer : layers) {
            if (layer instanceof ItemInHandLayer || layer instanceof CrossedArmsItemLayer || layer instanceof FoxHeldItemLayer
                    || layer instanceof PandaHoldsItemLayer || layer instanceof DolphinCarryingItemLayer || layer instanceof Layer) {
                return; // The game already draws what this mob holds.
            }
        }
        WITH_LAYER.add(renderer);
        layers.add(new Layer((RenderLayerParent) renderer));
    }

    /** Called after any mob's render state is extracted. */
    public static void extract(LivingEntityRenderer<?, ?, ?> renderer, LivingEntity entity, LivingEntityRenderState state) {
        ensureLayer(renderer);
        if (!WITH_LAYER.contains(renderer)) return;
        boolean rightMain = entity.getMainArm() == HumanoidArm.RIGHT;
        ItemStack right = rightMain ? entity.getMainHandItem() : entity.getOffhandItem();
        ItemStack left = rightMain ? entity.getOffhandItem() : entity.getMainHandItem();
        if (right.isEmpty() && left.isEmpty()) {
            STATE_HANDS.remove(state);
            return;
        }
        Anchors anchors = anchors(renderer.getModel());
        Hands hands = STATE_HANDS.get(state);
        if (hands == null) hands = new Hands(new ItemStackRenderState(), new ItemStackRenderState());
        var resolver = Minecraft.getInstance().getItemModelResolver();
        resolver.updateForLiving(hands.right(), right,
                anchors.right().arm() ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.GROUND, entity);
        resolver.updateForLiving(hands.left(), left,
                anchors.left().arm() ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.GROUND, entity);
        STATE_HANDS.put(state, hands);
    }

    /**
     * One place to hold an item: the path of the model part to follow (null for the model's
     * root), the point in that part in pixels, how big to draw it, and whether it is an arm
     * (held like a weapon) or not (carried, as a fox carries things).
     */
    private record Anchor(String @Nullable [] path, float x, float y, float z, float scale, boolean arm) {
    }

    private record Anchors(Anchor right, Anchor left) {
    }

    /** A box around cubes, in pixels. */
    private static final class Box {
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;

        void add(float x, float y, float z) {
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            maxZ = Math.max(maxZ, z);
        }

        void add(ModelPart.Cube c) {
            add(c.minX, c.minY, c.minZ);
            add(c.maxX, c.maxY, c.maxZ);
        }

        boolean empty() {
            return minX == Float.MAX_VALUE;
        }

        float cx() {
            return (minX + maxX) / 2;
        }

        float cz() {
            return (minZ + maxZ) / 2;
        }

        float wide() {
            return Math.max(maxX - minX, maxZ - minZ);
        }
    }

    private static Anchors anchors(EntityModel<?> model) {
        return ANCHORS.computeIfAbsent(model, MobHeldItems::findAnchors);
    }

    private static Anchors findAnchors(EntityModel<?> model) {
        ModelPart root = model.root();
        Map<String, Box> boxes = new HashMap<>();
        Box whole = new Box();
        // The pose the model is built in; animation moves the parts later.
        root.visit(new PoseStack(), (p, path, index, cube) -> {
            boxes.computeIfAbsent(path, k -> new Box()).add(cube);
            for (float x : new float[]{cube.minX, cube.maxX}) {
                for (float y : new float[]{cube.minY, cube.maxY}) {
                    for (float z : new float[]{cube.minZ, cube.maxZ}) {
                        Vector3f v = p.pose().transformPosition(x / 16f, y / 16f, z / 16f, new Vector3f());
                        whole.add(v.x * 16, v.y * 16, v.z * 16);
                    }
                }
            }
        });
        String rightArm = find(boxes, "right_arm", "right_hand", "arm_right", "right_claw");
        String leftArm = find(boxes, "left_arm", "left_hand", "arm_left", "left_claw");
        String head = find(boxes, "head");
        Anchor body = whole.empty()
                ? new Anchor(null, 0, 16, -4, 1, false)
                : new Anchor(null, whole.cx(), (whole.minY + whole.maxY) / 2, whole.minZ, clamp(whole.wide() / 12, 0.5f, 2f), false);
        Anchor mouthRight = head == null ? body : mouth(head, boxes.get(head), 0);
        Anchor mouthLeft = head == null ? shifted(body) : mouth(head, boxes.get(head), 1);
        Anchor right = rightArm != null ? hand(rightArm, boxes.get(rightArm)) : mouthRight;
        Anchor left = leftArm != null ? hand(leftArm, boxes.get(leftArm)) : mouthLeft;
        infinityitemeditor.InfinityItemEditor.LOGGER.info("Held items on {}: right {}, left {}, head {}",
                model.getClass().getName(), rightArm, leftArm, head);
        return new Anchors(right, left);
    }

    /**
     * The part whose own name is one of these, nearest the root first. Model mods rename parts
     * (Entity Model Features calls the golem's arm "EMF_right_arm"), so an exact name wins and
     * a name containing it comes next.
     */
    private static @Nullable String find(Map<String, Box> boxes, String... names) {
        String exact = null, loose = null;
        for (String path : boxes.keySet()) {
            String last = path.substring(path.lastIndexOf('/') + 1).toLowerCase(java.util.Locale.ROOT);
            for (String name : names) {
                if (last.equals(name)) {
                    if (exact == null || path.length() < exact.length()) exact = path;
                } else if (last.contains(name)) {
                    if (loose == null || path.length() < loose.length()) loose = path;
                }
            }
        }
        return exact != null ? exact : loose;
    }

    private static String[] split(String path) {
        return path.isEmpty() ? new String[0] : path.substring(1).split("/");
    }

    /** The fist: the bottom front of the arm, where players hold things. */
    private static Anchor hand(String path, Box b) {
        float s = clamp(b.wide() / 4, 0.5f, 2.5f);
        return new Anchor(split(path), b.cx(), b.maxY - 2 * s, b.cz() - 2 * s, s, true);
    }

    /** The mouth: the bottom front of the head; the off hand a little to the side. */
    private static Anchor mouth(String path, Box b, int side) {
        float s = clamp(b.wide() / 8, 0.4f, 2f);
        float x = b.cx() + side * (b.maxX - b.minX) / 3;
        return new Anchor(split(path), x, b.maxY - 1, b.minZ, s, false);
    }

    private static Anchor shifted(Anchor a) {
        return new Anchor(a.path(), a.x() + 4 * a.scale(), a.y(), a.z(), a.scale(), a.arm());
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static final class Layer<S extends LivingEntityRenderState, M extends EntityModel<S>> extends RenderLayer<S, M> {
        Layer(RenderLayerParent<S, M> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            Hands hands = STATE_HANDS.get(state);
            if (hands == null || state.isInvisible) return;
            M model = getParentModel();
            Anchors anchors = anchors(model);
            // While a golem offers a poppy its right fist is busy.
            boolean flower = state instanceof IronGolemRenderState golem && golem.offerFlowerTick > 0;
            if (!flower) hold(pose, collector, light, state, model.root(), anchors.right(), hands.right());
            hold(pose, collector, light, state, model.root(), anchors.left(), hands.left());
        }

        private static void hold(PoseStack pose, SubmitNodeCollector collector, int light, LivingEntityRenderState state,
                                 ModelPart root, Anchor anchor, ItemStackRenderState item) {
            if (item.isEmpty()) return;
            pose.pushPose();
            if (anchor.path() != null) {
                ModelPart part = root;
                part.translateAndRotate(pose);
                for (String name : anchor.path()) {
                    if (!part.hasChild(name)) {
                        pose.popPose();
                        return;
                    }
                    part = part.getChild(name);
                    part.translateAndRotate(pose);
                }
                if (!part.visible) {
                    pose.popPose();
                    return;
                }
            }
            pose.translate(anchor.x() / 16f, anchor.y() / 16f, anchor.z() / 16f);
            if (anchor.arm()) {
                pose.rotateDegrees(Axis.XP, -90.0F);
                pose.rotateDegrees(Axis.YP, 180.0F);
            } else {
                pose.rotateDegrees(Axis.XP, 90.0F);
            }
            pose.scale(anchor.scale(), anchor.scale(), anchor.scale());
            item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
        }
    }
}
