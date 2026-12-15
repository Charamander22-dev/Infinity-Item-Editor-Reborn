package infinityitemeditor.core;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CollectionTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.item.equipment.Equippable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Checks an item against the anti-crash rules that servers such as TotalFreedom (TotalFreedomMod's
 * ItemValidator) use to delete "cursed" items. The checks follow its ItemScanner, RawNbtInspector and
 * EntityDataRules, so an item that passes here should survive being dropped or moved there.
 */
public final class ServerSafety {
    private static final int MAX_CONTAINER_DEPTH = 2;
    private static final int MAX_NESTED_CONTAINER_ITEMS = 64;
    private static final int MAX_NAME = 64;
    private static final int MAX_LORE_LINES = 24;
    private static final int MAX_LORE_LINE = 256;
    private static final int MAX_BOOK_PAGES = 100;
    private static final int MAX_BOOK_PAGE = 1024;
    private static final long MAX_AGGREGATE_TEXT = 262_144L;
    private static final int MAX_POTION_EFFECTS = 24;
    private static final double MAX_SCALE = 4.0;
    private static final double MAX_WAYPOINT_RANGE = 16_384.0;
    private static final int MAX_ATTRIBUTE_MODIFIERS = 64;
    private static final int MAX_FIREWORK_EXPLOSIONS = 64;
    private static final int MAX_FIREWORK_COLORS = 256;
    private static final int MAX_BANNER_PATTERNS = 256;
    private static final int MAX_CUSTOM_MODEL_DATA = 256;
    private static final int MAX_PREDICATE_ENTRIES = 256;
    private static final int MAX_AGGREGATE_PREDICATE_ENTRIES = 2048;
    private static final int MAX_NBT_NODES = 8192;
    private static final int MAX_NBT_DEPTH = 16;
    private static final float MAX_INSTRUMENT_RANGE = 1024f;

    private static final Set<String> LEGACY_ROOT_KEYS = Set.of(
            "display", "Enchantments", "StoredEnchantments", "SkullOwner", "AttributeModifiers",
            "CanDestroy", "CanPlaceOn", "BlockEntityTag", "EntityTag", "pages", "filtered_pages",
            "filtered_title", "title", "author", "generation", "resolved", "Fireworks", "Explosion",
            "Potion", "CustomPotionColor", "CustomPotionEffects", "effects", "Trim", "Items",
            "ChargedProjectiles", "Charged", "Decorations", "LodestonePos", "LodestoneDimension",
            "LodestoneTracked", "Recipes", "HideFlags", "Damage", "Unbreakable", "CustomModelData",
            "RepairCost", "BucketVariantTag", "map", "map_scale_direction", "map_to_lock",
            "instrument", "DebugProperty");
    private static final Set<String> INT_ARRAY_FIELDS = Set.of("Owner", "UUID", "LoveCause", "TargetUUID", "beam_target");
    private static final Set<String> NUMERIC_FIELDS = Set.of("acceleration_power", "Glowing", "HasVisualFire",
            "Invulnerable", "NoGravity", "Silent", "Fire", "Air", "PortalCooldown", "width", "height", "response");
    private static final Set<String> PROJECTILES = Set.of("minecraft:ender_pearl", "minecraft:snowball", "minecraft:egg",
            "minecraft:experience_bottle", "minecraft:potion", "minecraft:firework_rocket", "minecraft:arrow",
            "minecraft:spectral_arrow", "minecraft:trident");

    private ServerSafety() {
    }

    /** Everything about the item that such a server would delete it for; empty when it is safe. */
    public static List<Component> problems(ItemStack stack) {
        List<Component> out = new ArrayList<>();
        try {
            check(stack, 0, new long[2], out);
        } catch (RuntimeException e) {
            out.add(Component.translatable("gui.serversafe.error", String.valueOf(e.getMessage())));
        }
        return out;
    }

    /** Notes that do not delete the item but change it (the server strips them). */
    public static List<Component> notes(ItemStack stack) {
        List<Component> out = new ArrayList<>();
        CompoundTag entity = componentsTag(stack).getCompoundOrEmpty("minecraft:entity_data");
        if (entity.contains("Owner") || entity.contains("owner")) {
            out.add(Component.translatable("gui.serversafe.owner"));
        }
        return out;
    }

    private static void problem(List<Component> out, int depth, String key, Object... args) {
        Component line = Component.translatable("gui.serversafe." + key, args);
        out.add(depth == 0 ? line : Component.translatable("gui.serversafe.inside", depth, line));
    }

    /** agg[0]: text characters so far, agg[1]: block predicate entries so far, both over the nested items. */
    private static void check(ItemStack stack, int depth, long[] agg, List<Component> out) {
        if (stack.isEmpty()) return;
        if (depth > MAX_CONTAINER_DEPTH) {
            problem(out, depth, "depth", MAX_CONTAINER_DEPTH);
            return;
        }
        int before = out.size();

        // A damageable item that stacks.
        if (stack.getPrototype().getOrDefault(DataComponents.MAX_DAMAGE, 0) > 0
                && stack.getOrDefault(DataComponents.MAX_STACK_SIZE, 1) > 1) {
            problem(out, depth, "stack", stack.getOrDefault(DataComponents.MAX_STACK_SIZE, 1));
        }

        var potion = stack.get(DataComponents.POTION_CONTENTS);
        if (potion != null && potion.customEffects().size() > MAX_POTION_EFFECTS) {
            problem(out, depth, "potion", potion.customEffects().size(), MAX_POTION_EFFECTS);
        }
        var stew = stack.get(DataComponents.SUSPICIOUS_STEW_EFFECTS);
        if (stew != null && stew.effects().size() > MAX_POTION_EFFECTS) {
            problem(out, depth, "potion", stew.effects().size(), MAX_POTION_EFFECTS);
        }

        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        if (consumable != null) {
            int teleports = 0;
            for (ConsumeEffect effect : consumable.onConsumeEffects()) {
                if (effect instanceof TeleportRandomlyConsumeEffect tp) {
                    teleports++;
                    float d = tp.diameter();
                    if (!Float.isFinite(d) || d <= 0 || d > 64) problem(out, depth, "teleport.diameter", d);
                }
            }
            if (teleports > 1) problem(out, depth, "teleport.count", teleports);
        }

        Fireworks fireworks = stack.get(DataComponents.FIREWORKS);
        if (fireworks != null) {
            if (fireworks.explosions().size() > MAX_FIREWORK_EXPLOSIONS) {
                problem(out, depth, "firework.explosions", fireworks.explosions().size(), MAX_FIREWORK_EXPLOSIONS);
            }
            for (FireworkExplosion e : fireworks.explosions()) checkExplosion(e, depth, out);
        }
        FireworkExplosion star = stack.get(DataComponents.FIREWORK_EXPLOSION);
        if (star != null) checkExplosion(star, depth, out);

        var banner = stack.get(DataComponents.BANNER_PATTERNS);
        if (banner != null && banner.layers().size() > MAX_BANNER_PATTERNS) {
            problem(out, depth, "banner", banner.layers().size(), MAX_BANNER_PATTERNS);
        }

        // Equip sound: only the item's own default sound is allowed, and only on an item that is wearable by default.
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable != null) {
            Equippable proto = stack.getPrototype().get(DataComponents.EQUIPPABLE);
            if (proto == null) {
                problem(out, depth, "equip.notwearable");
            } else if (!sameSound(equippable.equipSound(), proto.equipSound())) {
                problem(out, depth, "equip.sound", soundId(proto.equipSound()));
            }
            if (equippable.allowedEntities().isPresent() && equippable.allowedEntities().get().size() > 256) {
                problem(out, depth, "equip.entities", equippable.allowedEntities().get().size());
            }
        }

        CustomModelData cmd = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        if (cmd != null) {
            int widest = Math.max(Math.max(cmd.colors().size(), cmd.floats().size()), Math.max(cmd.flags().size(), cmd.strings().size()));
            if (widest > MAX_CUSTOM_MODEL_DATA || cmd.strings().stream().anyMatch(s -> s != null && s.length() > 256)) {
                problem(out, depth, "cmd", MAX_CUSTOM_MODEL_DATA);
            }
        }

        // Names, lore, books.
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        if (name != null) checkText(name, MAX_NAME, "name", depth, agg, out);
        Component itemName = stack.get(DataComponents.ITEM_NAME);
        if (itemName != null) checkText(itemName, MAX_NAME, "itemname", depth, agg, out);
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            if (lore.lines().size() > MAX_LORE_LINES) problem(out, depth, "lore.lines", lore.lines().size(), MAX_LORE_LINES);
            for (Component line : lore.lines()) checkText(line, MAX_LORE_LINE, "lore.line", depth, agg, out);
        }
        WrittenBookContent written = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (written != null) {
            if (written.pages().size() > MAX_BOOK_PAGES) problem(out, depth, "book.pages", written.pages().size(), MAX_BOOK_PAGES);
            for (Filterable<Component> page : written.pages()) {
                checkText(page.raw(), MAX_BOOK_PAGE, "book.page", depth, agg, out);
                page.filtered().ifPresent(f -> checkText(f, MAX_BOOK_PAGE, "book.page", depth, agg, out));
            }
        }
        WritableBookContent writable = stack.get(DataComponents.WRITABLE_BOOK_CONTENT);
        if (writable != null) {
            if (writable.pages().size() > MAX_BOOK_PAGES) problem(out, depth, "book.pages", writable.pages().size(), MAX_BOOK_PAGES);
            for (Filterable<String> page : writable.pages()) {
                String raw = page.raw();
                if (raw == null) continue;
                if (raw.contains("click_event") || raw.contains("hover_event")) problem(out, depth, "book.events");
                if (raw.length() > MAX_BOOK_PAGE) problem(out, depth, "book.page.length", raw.length(), MAX_BOOK_PAGE);
                agg[0] += raw.length();
            }
        }

        ItemAttributeModifiers modifiers = stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
        if (modifiers != null) {
            if (modifiers.modifiers().size() > MAX_ATTRIBUTE_MODIFIERS) {
                problem(out, depth, "attr.count", modifiers.modifiers().size(), MAX_ATTRIBUTE_MODIFIERS);
            }
            for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
                double amount = entry.modifier().amount();
                String id = ItemData.holderId(entry.attribute());
                if (!Double.isFinite(amount)) {
                    problem(out, depth, "attr.nan", id);
                    continue;
                }
                double cap = id.equals("minecraft:scale") ? MAX_SCALE
                        : id.equals("minecraft:waypoint_transmit_range") || id.equals("minecraft:waypoint_receive_range") ? MAX_WAYPOINT_RANGE : -1;
                if (cap >= 0 && Math.abs(amount) > cap) problem(out, depth, "attr.cap", id, trim(amount), trim(cap));
            }
        }

        // Raw component NBT: damage type, instrument range, block predicates, text events, custom/entity data.
        CompoundTag components = componentsTag(stack);
        String damageType = components.getStringOr("minecraft:damage_type", "");
        if (damageType.endsWith("generic_kill") || damageType.endsWith("out_of_world")) problem(out, depth, "damagetype", damageType);
        if (components.get("minecraft:instrument") instanceof CompoundTag instrument) {
            float range = instrument.getFloatOr("range", 0f);
            if (!(range <= MAX_INSTRUMENT_RANGE)) problem(out, depth, "instrument", trim(range), trim(MAX_INSTRUMENT_RANGE));
        }
        long predicates = countBlocks(components.get("minecraft:can_break")) + countBlocks(components.get("minecraft:can_place_on"))
                + countBlocks(components.get("minecraft:tool"));
        agg[1] += predicates;
        if (predicates > MAX_PREDICATE_ENTRIES || agg[1] > MAX_AGGREGATE_PREDICATE_ENTRIES) {
            problem(out, depth, "predicates", agg[1], MAX_PREDICATE_ENTRIES);
        }
        for (String key : components.keySet()) {
            if (hasUnsafeEvent(components.get(key), 0)) {
                problem(out, depth, "events.component", key);
            }
        }

        if (components.get("minecraft:custom_data") instanceof CompoundTag custom) {
            for (String key : custom.keySet()) {
                if (LEGACY_ROOT_KEYS.contains(key) || key.startsWith("VV|") || key.startsWith("VB|")) {
                    problem(out, depth, "customdata.legacy", key);
                }
            }
            checkBudget(custom, "minecraft:custom_data", depth, out);
        }
        if (components.get("minecraft:block_entity_data") instanceof CompoundTag block) {
            checkBudget(block, "minecraft:block_entity_data", depth, out);
        }
        for (String key : new String[]{"minecraft:entity_data", "minecraft:bucket_entity_data"}) {
            if (components.get(key) instanceof CompoundTag entity) {
                checkBudget(entity, key, depth, out);
                checkEntity(entity, stack, key, depth, out);
            }
        }

        if (agg[0] > MAX_AGGREGATE_TEXT) problem(out, depth, "text.total", agg[0], MAX_AGGREGATE_TEXT);

        // Items inside: shulker boxes and chests, bundles, loaded crossbows, use remainders.
        List<Tag> inner = new ArrayList<>();
        ListTag container = components.getListOrEmpty("minecraft:container");
        for (int i = 0; i < container.size(); i++) inner.add(container.getCompoundOrEmpty(i).get("item"));
        ListTag bundle = components.getListOrEmpty("minecraft:bundle_contents");
        for (int i = 0; i < bundle.size(); i++) inner.add(bundle.get(i));
        ListTag charged = components.getListOrEmpty("minecraft:charged_projectiles");
        for (int i = 0; i < charged.size(); i++) inner.add(charged.get(i));
        Tag remainder = components.get("minecraft:use_remainder");
        if (remainder != null) inner.add(remainder);

        if (depth > 0 && !container.isEmpty()) {
            long count = 0;
            for (int i = 0; i < container.size(); i++) {
                count += container.getCompoundOrEmpty(i).getCompoundOrEmpty("item").getIntOr("count", 1);
            }
            if (count > MAX_NESTED_CONTAINER_ITEMS) problem(out, depth, "nested.count", count, MAX_NESTED_CONTAINER_ITEMS);
        }
        // Stop after the first item inside that fails: one line per bad item is enough.
        if (out.size() > before) return;
        for (Tag tag : inner) {
            if (tag == null) continue;
            ItemStack.CODEC.parse(ItemData.ops(), tag).result().ifPresent(item -> check(item, depth + 1, agg, out));
            if (out.size() > before) return;
        }
    }

    private static void checkExplosion(FireworkExplosion e, int depth, List<Component> out) {
        int colors = Math.max(e.colors().size(), e.fadeColors().size());
        if (colors > MAX_FIREWORK_COLORS) problem(out, depth, "firework.colors", colors, MAX_FIREWORK_COLORS);
    }

    private static boolean sameSound(Holder<?> a, Holder<?> b) {
        return a == b || a.value().equals(b.value()) || soundId(a).equals(soundId(b));
    }

    private static String soundId(Holder<?> sound) {
        String id = ItemData.holderId(sound);
        if (!id.equals("?")) return id;
        return sound.value() instanceof net.minecraft.sounds.SoundEvent e ? e.location().toString() : "?";
    }

    private static String trim(double v) {
        return java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }

    private static CompoundTag componentsTag(ItemStack stack) {
        return ItemData.toTag(stack).getCompoundOrEmpty("components");
    }

    // ---------------------------------------------------------------- text

    private static void checkText(Component text, int maxLength, String what, int depth, long[] agg, List<Component> out) {
        String reason = unsafeText(text, new int[1]);
        if (reason != null) {
            problem(out, depth, "text." + reason, Component.translatable("gui.serversafe.what." + what));
            return;
        }
        int length = text.getString().length();
        if (length > maxLength) {
            problem(out, depth, "text.length", Component.translatable("gui.serversafe.what." + what), length, maxLength);
        }
        agg[0] += length;
    }

    /** Why the text would be called unsafe (click, hover, translate), or null. */
    private static String unsafeText(Component c, int[] nodes) {
        if (++nodes[0] > 4096) return "big";
        if (c.getContents() instanceof TranslatableContents tc) {
            if (tc.getArgs().length > 0 || tc.getKey().replace("%%", "").indexOf('%') >= 0) return "translate";
        }
        if (c.getStyle().getClickEvent() != null) return "click";
        HoverEvent hover = c.getStyle().getHoverEvent();
        if (hover != null) {
            if (!(hover instanceof HoverEvent.ShowText showText)) return "hover";
            String r = unsafeText(showText.value(), nodes);
            if (r != null) return r;
        }
        for (Component sibling : c.getSiblings()) {
            String r = unsafeText(sibling, nodes);
            if (r != null) return r;
        }
        return null;
    }

    /** A click_event anywhere, or a hover_event that is not show_text, in raw NBT. */
    private static boolean hasUnsafeEvent(Tag tag, int depth) {
        if (tag == null || depth > 64) return false;
        if (tag instanceof CompoundTag compound) {
            for (String key : compound.keySet()) {
                Tag child = compound.get(key);
                if (key.equals("click_event")) return true;
                if (key.equals("hover_event")) {
                    if (!(child instanceof CompoundTag hover)) return true;
                    String action = hover.getStringOr("action", "").toLowerCase(Locale.ROOT);
                    if (!action.equals("show_text") && !action.equals("minecraft:show_text")) return true;
                }
                if (hasUnsafeEvent(child, depth + 1)) return true;
            }
        } else if (tag instanceof ListTag list) {
            for (Tag child : list) {
                if (hasUnsafeEvent(child, depth + 1)) return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- raw NBT

    private static long countBlocks(Tag tag) {
        if (tag == null) return 0;
        long n = 0;
        if (tag instanceof CompoundTag compound) {
            for (String key : compound.keySet()) {
                Tag child = compound.get(key);
                if (key.equals("blocks")) {
                    n += child instanceof ListTag l ? Math.max(1, l.size()) : 1;
                } else {
                    n += countBlocks(child);
                }
            }
        } else if (tag instanceof ListTag list) {
            for (Tag child : list) n += countBlocks(child);
        }
        return n;
    }

    private static void checkBudget(CompoundTag tag, String key, int depth, List<Component> out) {
        int[] nodes = new int[1];
        if (!walk(tag, 0, nodes)) problem(out, depth, "nbt.size", key, MAX_NBT_NODES, MAX_NBT_DEPTH);
    }

    private static boolean walk(Tag tag, int depth, int[] nodes) {
        if (depth > MAX_NBT_DEPTH) return false;
        if (++nodes[0] > MAX_NBT_NODES) return false;
        if (tag instanceof CompoundTag compound) {
            nodes[0] += compound.size();
            for (String key : compound.keySet()) {
                if (!walk(compound.get(key), depth + 1, nodes)) return false;
            }
        } else if (tag instanceof ListTag list) {
            nodes[0] += list.size();
            for (Tag child : list) {
                if (!walk(child, depth + 1, nodes)) return false;
            }
        } else if (tag instanceof CollectionTag array) {
            nodes[0] += array.size();
        } else if (tag instanceof StringTag string) {
            nodes[0] += string.value().length();
        }
        return nodes[0] <= MAX_NBT_NODES;
    }

    private static void checkEntity(CompoundTag entity, ItemStack stack, String key, int depth, List<Component> out) {
        String id = entity.getStringOr("id", "");
        if (PROJECTILES.contains(id)) problem(out, depth, "entity.projectile", id);
        String item = ItemData.itemId(stack.getItem());
        if (item.startsWith("minecraft:") && item.endsWith("_spawn_egg") && !id.isEmpty()) {
            String expected = item.substring(0, item.length() - "_spawn_egg".length());
            if (!expected.equals(id)) problem(out, depth, "entity.egg", id, expected);
        }
        String bad = badEntityField(entity, 0);
        if (bad != null) problem(out, depth, "entity.field", bad);
    }

    /** A UUID-like field saved as a list of strings, or a flag saved as text, anywhere in the entity. */
    private static String badEntityField(CompoundTag tag, int depth) {
        if (depth > MAX_NBT_DEPTH) return null;
        for (String field : INT_ARRAY_FIELDS) {
            if (tag.get(field) instanceof ListTag list && list.size() >= 4
                    && list.get(0) instanceof StringTag s && s.value().equals("I")) {
                return field;
            }
        }
        for (String field : NUMERIC_FIELDS) {
            Tag value = tag.get(field);
            if (value != null && !(value instanceof NumericTag)) return field;
        }
        for (String key : tag.keySet()) {
            if (tag.get(key) instanceof CompoundTag child) {
                String r = badEntityField(child, depth + 1);
                if (r != null) return r;
            }
        }
        return null;
    }
}
