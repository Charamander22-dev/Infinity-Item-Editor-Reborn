package infinityitemeditor.core;

import infinityitemeditor.config.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.SpectralArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownLingeringPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Says in chat who hit you with which potion and what it gave you. The client sees thrown
 * potions (their item and, when loaded, their thrower) and tipped arrows (their shooter, not
 * their potion); when an effect lands on you it is matched to what just broke or hit near you.
 *
 * <p>Disguised throwers: a disguise plugin (LibsDisguises) sends a disguised player to other
 * players as another entity (an armor stand, a mob, a fake player), keeping the player's entity
 * id. The server still knows that id as the player, so with op the server is asked for that
 * entity's data: a player's data carries their UUID, which the player list turns into a name.
 */
public final class PotionHitLog {
    /** A potion or arrow seen in flight; ownerId is the thrower's entity id, or -1. */
    private record Flying(int ownerId, @Nullable Component owner, boolean ownerIsPlayer, ItemStack potion,
                          boolean arrow, boolean lingering, Vec3 pos) {
    }

    /** Where something broke or stopped, and when. */
    private record Hit(int ownerId, @Nullable Component owner, boolean ownerIsPlayer, ItemStack potion,
                       boolean arrow, boolean lingering, Vec3 pos, long tick) {
    }

    private static final Map<Integer, Flying> FLYING = new HashMap<>();
    private static final List<Hit> HITS = new ArrayList<>();
    /** Your effects last tick: amplifier per effect. */
    private static final Map<Holder<MobEffect>, Integer> LAST = new HashMap<>();
    /** What the server said each looked-up entity id really is. */
    private static final Map<Integer, Component> REAL = new HashMap<>();
    private static @Nullable ClientLevel lastLevel;
    private static long ticks;

    private PotionHitLog() {
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        ticks++;
        if (mc.level != lastLevel) {
            // A new world: nothing carries over, and effects you already have are not news.
            lastLevel = mc.level;
            FLYING.clear();
            HITS.clear();
            REAL.clear();
            rememberEffects(mc);
            return;
        }
        if (!Config.get().potionHitLog) {
            rememberEffects(mc);
            return;
        }
        trackProjectiles(mc);
        checkEffects(mc);
        // Splashes matter for two seconds, lingering clouds for as long as one can last.
        HITS.removeIf(hit -> ticks - hit.tick() > (hit.lingering() ? 20 * 60 : 40));
    }

    private static void rememberEffects(Minecraft mc) {
        LAST.clear();
        for (MobEffectInstance effect : mc.player.getActiveEffects()) LAST.put(effect.getEffect(), effect.getAmplifier());
    }

    private static void trackProjectiles(Minecraft mc) {
        Vec3 me = mc.player.position();
        Map<Integer, Flying> seen = new HashMap<>();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity.distanceToSqr(me) > 64 * 64) continue;
            boolean potion = entity instanceof AbstractThrownPotion;
            // An arrow stuck in the ground stops moving: it is no longer flying.
            boolean arrow = (entity instanceof Arrow || entity instanceof SpectralArrow) && entity.getDeltaMovement().lengthSqr() > 1.0E-4;
            if (!potion && !arrow) continue;
            Flying old = FLYING.get(entity.getId());
            Entity ownerEntity = ((Projectile) entity).getOwner();
            int ownerId = ownerEntity != null ? ownerEntity.getId() : old != null ? old.ownerId() : -1;
            Component owner = ownerEntity != null ? shownName(mc, ownerEntity) : old != null ? old.owner() : null;
            boolean ownerIsPlayer = ownerEntity != null ? isListedPlayer(mc, ownerEntity) : old != null && old.ownerIsPlayer();
            seen.put(entity.getId(), new Flying(ownerId, owner, ownerIsPlayer,
                    potion ? ((AbstractThrownPotion) entity).getItem().copy() : ItemStack.EMPTY,
                    arrow, entity instanceof ThrownLingeringPotion, entity.position()));
        }
        // What was flying last tick and is gone (or stuck) now broke or hit something there.
        for (Map.Entry<Integer, Flying> entry : FLYING.entrySet()) {
            if (seen.containsKey(entry.getKey())) continue;
            Flying f = entry.getValue();
            HITS.add(new Hit(f.ownerId(), f.owner(), f.ownerIsPlayer(), f.potion(), f.arrow(), f.lingering(), f.pos(), ticks));
        }
        FLYING.clear();
        FLYING.putAll(seen);
    }

    private static void checkEffects(Minecraft mc) {
        Map<Holder<MobEffect>, Integer> now = new HashMap<>();
        for (MobEffectInstance effect : mc.player.getActiveEffects()) {
            now.put(effect.getEffect(), effect.getAmplifier());
            Integer before = LAST.get(effect.getEffect());
            if (before == null || before != effect.getAmplifier()) report(mc, effect);
        }
        LAST.clear();
        LAST.putAll(now);
    }

    private static void report(Minecraft mc, MobEffectInstance effect) {
        Vec3 me = mc.player.position();
        Hit best = null;
        int bestScore = Integer.MIN_VALUE;
        for (Hit hit : HITS) {
            double dist = hit.pos().distanceTo(me);
            boolean nearCloud = hit.lingering() && nearCloud(mc, hit.pos());
            // A splash reaches 4 blocks, an arrow hits you, a cloud covers a few blocks.
            double reach = hit.arrow() ? 3 : hit.lingering() ? (nearCloud ? 12 : 6) : 6;
            if (dist > reach) continue;
            if (hit.lingering() && ticks - hit.tick() > 40 && !nearCloud) continue;
            int score = -(int) (dist * 10) - (int) (ticks - hit.tick()) / 10;
            if (contains(hit.potion(), effect.getEffect())) score += 1000;
            else if (!hit.arrow() && hasEffects(hit.potion())) score -= 500; // A potion without this effect.
            if (score > bestScore) {
                bestScore = score;
                best = hit;
            }
        }
        Component what = describe(effect);
        if (best == null) {
            send(mc, Component.translatable("gui.potionlog.unknown", what).withStyle(ChatFormatting.GRAY));
            return;
        }
        Hit hit = best;
        whoThrew(mc, hit, who -> {
            boolean self = who.getString().equals(mc.player.getName().getString());
            if (hit.arrow()) {
                send(mc, Component.translatable(self ? "gui.potionlog.arrow.self" : "gui.potionlog.arrow", who, what));
            } else {
                String key = hit.lingering() ? "gui.potionlog.lingering" : "gui.potionlog.splash";
                send(mc, Component.translatable(self ? key + ".self" : key, who, hit.potion().getHoverName(), what));
            }
        });
    }

    private static void send(Minecraft mc, Component text) {
        mc.gui.hud.getChat().addClientSystemMessage(Component.literal("[Potion] ").withStyle(ChatFormatting.LIGHT_PURPLE).append(text));
    }

    /** The thrower's name, unmasked when it is a disguised player and the server can be asked. */
    private static void whoThrew(Minecraft mc, Hit hit, Consumer<Component> out) {
        if (hit.owner() == null) {
            out.accept(Component.translatable("gui.potionlog.someone"));
            return;
        }
        if (hit.ownerIsPlayer() || hit.ownerId() < 0) {
            out.accept(hit.owner());
            return;
        }
        Component known = REAL.get(hit.ownerId());
        if (known != null) {
            out.accept(known);
            return;
        }
        if (mc.getConnection() == null || !InventoryCopy.canFetch(mc)) {
            // Without op the server cannot be asked: say what it looks like, and that it may be a disguise.
            out.accept(Component.translatable("gui.potionlog.maybedisguised", hit.owner()));
            return;
        }
        mc.getConnection().getDebugQueryHandler().queryEntityTag(hit.ownerId(), tag -> {
            Component real = unmask(mc, hit.owner(), tag);
            REAL.put(hit.ownerId(), real);
            out.accept(real);
        });
    }

    /** What the server's data says the entity shown as {@code shown} really is. */
    private static Component unmask(Minecraft mc, Component shown, @Nullable CompoundTag tag) {
        if (tag == null) return Component.translatable("gui.potionlog.maybedisguised", shown);
        boolean player = tag.contains("playerGameType") || tag.contains("abilities") || tag.contains("Inventory") && tag.contains("XpLevel");
        if (!player) return shown; // It really is what it looks like.
        UUID uuid = tag.getIntArray("UUID").map(UUIDUtil::uuidFromIntArray).orElse(null);
        PlayerInfo info = uuid != null && mc.getConnection() != null ? mc.getConnection().getPlayerInfo(uuid) : null;
        Component name = info != null
                ? Component.literal(info.getProfile().name()).withStyle(ChatFormatting.GOLD)
                : Component.literal(uuid != null ? uuid.toString() : "?").withStyle(ChatFormatting.GOLD);
        return Component.translatable("gui.potionlog.disguised.as", name, shown);
    }

    /** The name the owner shows; a player found in the player list by UUID under another look is named. */
    private static Component shownName(Minecraft mc, Entity owner) {
        if (owner instanceof Player) return owner.getDisplayName();
        PlayerInfo info = mc.getConnection() != null ? mc.getConnection().getPlayerInfo(owner.getUUID()) : null;
        if (info != null) {
            return Component.translatable("gui.potionlog.disguised.as",
                    Component.literal(info.getProfile().name()).withStyle(ChatFormatting.GOLD), owner.getType().getDescription());
        }
        // Not the entity's own name: a disguise may give the armor stand or mob a name of its own.
        return owner.hasCustomName() ? owner.getDisplayName() : owner.getType().getDescription();
    }

    /** A real player entity that is in the player list under its own name. */
    private static boolean isListedPlayer(Minecraft mc, Entity owner) {
        if (mc.getConnection() == null) return owner instanceof Player;
        PlayerInfo info = mc.getConnection().getPlayerInfo(owner.getUUID());
        // A mob found in the player list by UUID is a disguised player already named by shownName.
        return info != null;
    }

    private static boolean nearCloud(Minecraft mc, Vec3 pos) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof AreaEffectCloud cloud && cloud.position().distanceTo(pos) < 2
                    && cloud.position().distanceTo(mc.player.position()) < cloud.getRadius() + 1.5) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasEffects(ItemStack potion) {
        PotionContents contents = potion.get(DataComponents.POTION_CONTENTS);
        return contents != null && contents.hasEffects();
    }

    private static boolean contains(ItemStack potion, Holder<MobEffect> effect) {
        PotionContents contents = potion.get(DataComponents.POTION_CONTENTS);
        if (contents == null) return false;
        for (MobEffectInstance e : contents.getAllEffects()) {
            if (e.getEffect().equals(effect)) return true;
        }
        return false;
    }

    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    /** "Slowness II (0:22)", in the effect's color; any level and any length. */
    private static Component describe(MobEffectInstance effect) {
        MutableComponent name = effect.getEffect().value().getDisplayName().copy();
        int level = effect.getAmplifier() + 1;
        if (level != 1) name.append(" " + (level >= 1 && level <= ROMAN.length ? ROMAN[level - 1] : String.valueOf(level)));
        String time;
        if (effect.isInfiniteDuration()) {
            time = "∞";
        } else {
            long seconds = effect.getDuration() / 20L;
            long days = seconds / 86400, hours = seconds / 3600 % 24, minutes = seconds / 60 % 60, secs = seconds % 60;
            if (days > 0) time = String.format("%dd %d:%02d:%02d", days, hours, minutes, secs);
            else if (hours > 0) time = String.format("%d:%02d:%02d", hours, minutes, secs);
            else time = String.format("%d:%02d", minutes, secs);
        }
        name.append(" (" + time + ")");
        ChatFormatting color = switch (effect.getEffect().value().getCategory()) {
            case BENEFICIAL -> ChatFormatting.GREEN;
            case HARMFUL -> ChatFormatting.RED;
            default -> ChatFormatting.YELLOW;
        };
        return name.withStyle(color);
    }
}
