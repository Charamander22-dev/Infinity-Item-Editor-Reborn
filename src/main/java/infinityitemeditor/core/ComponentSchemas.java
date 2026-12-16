package infinityitemeditor.core;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the fields of a component mean, so the form can show them with plain labels, a help line
 * and the right control (slider, switch, choice, id picker) instead of raw keys. Field names,
 * ranges and defaults follow the game's codecs (26.3).
 */
public final class ComponentSchemas {
    public enum Type {
        INT, SHORT, FLOAT, DOUBLE, BOOL, ENUM,
        /** A registry id; {@link Field#source} names the picker list. */
        ID,
        /** An id or a #tag (a HolderSet). */
        SET,
        TEXT, OBJECT, LIST
    }

    /**
     * One field. {@code min}/{@code max} bound numbers (NaN: unbounded), {@code options} are the
     * enum values, {@code source} the id picker list, {@code sub} the schema of an object or of each
     * list entry, {@code element} the spec of each entry of a list of plain values.
     */
    public record Field(String key, String label, String help, Type type, boolean required, String defaultSnbt,
                        double min, double max, List<String> options, @Nullable String source,
                        @Nullable Schema sub, @Nullable Field element) {
        public boolean bounded() {
            return !Double.isNaN(min) && !Double.isNaN(max);
        }
    }

    /**
     * The fields of an object, in display order. A dispatched schema picks its fields by the value
     * of {@code dispatchKey} (like a consume effect's "type").
     */
    public record Schema(List<Field> fields, @Nullable String dispatchKey, Map<String, Schema> cases) {
        public @Nullable Field field(String key) {
            for (Field f : fields) if (f.key().equals(key)) return f;
            return null;
        }

        public boolean dispatched() {
            return dispatchKey != null;
        }

        /** The defaults of every required field, as SNBT. */
        public String defaultSnbt() {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Field f : fields) {
                if (!f.required()) continue;
                if (!first) sb.append(',');
                first = false;
                sb.append(f.key()).append(':').append(f.defaultSnbt());
            }
            return sb.append('}').toString();
        }
    }

    private static final double NO = Double.NaN;
    private static final Map<DataComponentType<?>, Schema> OBJECTS = new IdentityHashMap<>();
    /** Components whose value is a single plain value (a number, id, enum...). */
    private static final Map<DataComponentType<?>, Field> VALUES = new IdentityHashMap<>();

    private ComponentSchemas() {
    }

    // ---------------------------------------------------------------- builders

    static Field i(String key, String label, String help, boolean req, int def, double min, double max) {
        return new Field(key, label, help, Type.INT, req, Integer.toString(def), min, max, List.of(), null, null, null);
    }

    static Field s(String key, String label, String help, boolean req, int def, double min, double max) {
        return new Field(key, label, help, Type.SHORT, req, def + "s", min, max, List.of(), null, null, null);
    }

    static Field f(String key, String label, String help, boolean req, double def, double min, double max) {
        return new Field(key, label, help, Type.FLOAT, req, def + "f", min, max, List.of(), null, null, null);
    }

    static Field d(String key, String label, String help, boolean req, double def, double min, double max) {
        return new Field(key, label, help, Type.DOUBLE, req, def + "d", min, max, List.of(), null, null, null);
    }

    static Field b(String key, String label, String help, boolean req, boolean def) {
        return new Field(key, label, help, Type.BOOL, req, def ? "1b" : "0b", NO, NO, List.of(), null, null, null);
    }

    static Field e(String key, String label, String help, boolean req, String def, String... options) {
        return new Field(key, label, help, Type.ENUM, req, "\"" + def + "\"", NO, NO, List.of(options), null, null, null);
    }

    static Field id(String key, String label, String help, boolean req, String source, String def) {
        return new Field(key, label, help, Type.ID, req, "\"" + def + "\"", NO, NO, List.of(), source, null, null);
    }

    static Field set(String key, String label, String help, boolean req, String source, String def) {
        return new Field(key, label, help, Type.SET, req, "\"" + def + "\"", NO, NO, List.of(), source, null, null);
    }

    static Field t(String key, String label, String help, boolean req, String def) {
        return new Field(key, label, help, Type.TEXT, req, "\"" + def + "\"", NO, NO, List.of(), null, null, null);
    }

    static Field obj(String key, String label, String help, boolean req, Schema sub) {
        return new Field(key, label, help, Type.OBJECT, req, sub.defaultSnbt(), NO, NO, List.of(), null, sub, null);
    }

    /** A list of objects. */
    static Field list(String key, String label, String help, boolean req, Schema entry) {
        return new Field(key, label, help, Type.LIST, req, "[]", NO, NO, List.of(), null, entry, null);
    }

    /** A list of plain values. */
    static Field values(String key, String label, String help, boolean req, Field element) {
        return new Field(key, label, help, Type.LIST, req, "[]", NO, NO, List.of(), null, null, element);
    }

    static Schema schema(Field... fields) {
        return new Schema(List.of(fields), null, Map.of());
    }

    static Schema dispatch(String key, Map<String, Schema> cases) {
        List<Field> head = new ArrayList<>();
        String first = cases.keySet().iterator().next();
        head.add(e(key, "Type", "What kind of entry this is.", true, first, cases.keySet().toArray(new String[0])));
        return new Schema(head, key, cases);
    }

    // ---------------------------------------------------------------- shared shapes

    private static final String[] ANIMATIONS = {"none", "eat", "drink", "block", "bow", "trident", "crossbow", "spyglass", "toot_horn", "brush", "bundle", "spear"};
    private static final String[] SLOTS = {"mainhand", "offhand", "feet", "legs", "chest", "head", "body", "saddle"};

    static Schema effectInstance() {
        return schema(
                id("id", "Effect", "Which effect.", true, "effect", "minecraft:speed"),
                i("amplifier", "Level", "0 is level I, 1 is level II...", false, 0, 0, 255),
                i("duration", "Duration (ticks)", "20 ticks = 1 second; -1 is infinite.", false, 200, -1, NO),
                b("ambient", "Ambient", "Like a beacon effect: fainter particles.", false, false),
                b("show_particles", "Particles", "Show the effect particles.", false, true),
                b("show_icon", "Icon", "Show the effect icon in the HUD.", false, true));
    }

    static Schema consumeEffect() {
        Map<String, Schema> cases = new LinkedHashMap<>();
        cases.put("minecraft:apply_effects", schema(
                list("effects", "Effects", "Effects given.", true, effectInstance()),
                f("probability", "Chance", "Chance the effects are given (0 to 1).", false, 1.0, 0, 1)));
        cases.put("minecraft:remove_effects", schema(
                set("effects", "Effects removed", "An effect, a list, or a #tag.", true, "effect", "minecraft:poison")));
        cases.put("minecraft:clear_all_effects", schema());
        cases.put("minecraft:teleport_randomly", schema(
                f("diameter", "Range", "How far it can teleport, in blocks.", false, 16.0, 0.01, NO),
                b("directional_particles", "Particles", "Show the teleport particles.", false, true)));
        cases.put("minecraft:play_sound", schema(
                id("sound", "Sound", "Sound played.", true, "sound", "minecraft:entity.player.burp")));
        return dispatch("type", cases);
    }

    static Schema itemStack() {
        return schema(
                id("id", "Item", "Which item.", true, "item", "minecraft:stone"),
                i("count", "Count", "How many (1 to 99).", false, 1, 1, 99));
    }

    static Schema kineticCondition() {
        return schema(
                i("max_duration_ticks", "Max duration (ticks)", "How long the charge counts.", true, 20, 0, NO),
                f("min_speed", "Min speed", "Speed needed.", false, 0.0, NO, NO),
                f("min_relative_speed", "Min relative speed", "Speed relative to the target needed.", false, 0.0, NO, NO));
    }

    static Schema swing() {
        return schema(
                e("type", "Animation", "The swing played.", false, "whack", "none", "whack", "stab"),
                i("duration", "Duration (ticks)", "How long the swing lasts.", false, 6, 0, NO));
    }

    static Schema entityData() {
        return schema(
                id("id", "Entity", "Which entity it spawns.", true, "entity", "minecraft:pig"),
                t("CustomName", "Name", "Name shown above it.", false, ""),
                b("CustomNameVisible", "Always show name", "Name visible without looking at it.", false, false),
                b("NoAI", "No AI", "It does not move or think.", false, false),
                b("Silent", "Silent", "Makes no sound.", false, false),
                b("Invulnerable", "Invulnerable", "Takes no damage (except /kill and the void).", false, false),
                b("Glowing", "Glowing", "Outline visible through walls.", false, false),
                b("NoGravity", "No gravity", "Floats in place.", false, false),
                b("PersistenceRequired", "Never despawns", "Stays when far away.", false, false),
                b("CanPickUpLoot", "Picks up items", "Picks up and wears items it finds.", false, false),
                b("LeftHanded", "Left handed", "Holds items in the left hand.", false, false),
                b("HasVisualFire", "Looks on fire", "Shows flames without burning.", false, false),
                b("IsBaby", "Baby", "Zombies, piglins and other mobs that save babies this way.", false, false),
                i("Age", "Age (ticks)", "Negative is a baby that grows up after that many ticks.", false, 0, NO, NO),
                f("Health", "Health", "Current health points (2 = one heart).", false, 20.0, 0, 1024),
                s("Fire", "Fire (ticks)", "Ticks it keeps burning; -1 is not burning.", false, -1, -32768, 32767),
                s("Air", "Air (ticks)", "Breath left underwater.", false, 300, -32768, 32767),
                values("Motion", "Motion", "Starting speed x, y, z.", false, d("", "", "", true, 0.0, NO, NO)),
                values("Rotation", "Rotation", "Yaw and pitch, in degrees.", false, f("", "", "", true, 0.0, NO, NO)),
                values("Tags", "Tags", "Scoreboard tags for commands.", false, t("", "", "", true, "tag")),
                list("attributes", "Attributes", "Base values: max health, speed, scale, armor...", false, schema(
                        id("id", "Attribute", "Which attribute.", true, "attribute", "minecraft:max_health"),
                        d("base", "Base value", "The value before modifiers.", true, 20.0, NO, NO))),
                list("active_effects", "Effects", "Potion effects it has.", false, effectInstance()),
                obj("equipment", "Equipment", "What it holds and wears.", false, schema(
                        obj("mainhand", "Main hand", "", false, itemStack()),
                        obj("offhand", "Off hand", "", false, itemStack()),
                        obj("head", "Head", "", false, itemStack()),
                        obj("chest", "Chest", "", false, itemStack()),
                        obj("legs", "Legs", "", false, itemStack()),
                        obj("feet", "Feet", "", false, itemStack()),
                        obj("body", "Body", "Horse armor, wolf armor...", false, itemStack()),
                        obj("saddle", "Saddle", "", false, itemStack()))),
                obj("drop_chances", "Drop chances", "Chance (0 to 1) each slot's item drops; above 1 drops undamaged.", false, schema(
                        f("mainhand", "Main hand", "", false, 0.085, 0, 2), f("offhand", "Off hand", "", false, 0.085, 0, 2),
                        f("head", "Head", "", false, 0.085, 0, 2), f("chest", "Chest", "", false, 0.085, 0, 2),
                        f("legs", "Legs", "", false, 0.085, 0, 2), f("feet", "Feet", "", false, 0.085, 0, 2),
                        f("body", "Body", "", false, 0.085, 0, 2))),
                t("Team", "Team", "Scoreboard team it joins.", false, ""));
    }

    // ---------------------------------------------------------------- the schemas

    static {
        OBJECTS.put(DataComponents.WEAPON, schema(
                i("item_damage_per_attack", "Durability per hit", "Durability lost each time it hits.", false, 1, 0, 100),
                f("disable_blocking_for_seconds", "Disables shields for", "Seconds a hit shield cannot block (axes: 5).", false, 0.0, 0, 60)));
        OBJECTS.put(DataComponents.TOOL, schema(
                list("rules", "Mining rules", "Speed and drops for blocks; the first rule that matches a block wins.", true, schema(
                        set("blocks", "Blocks", "A block, a list, or a #tag such as #minecraft:mineable/pickaxe.", true, "block", "#minecraft:mineable/pickaxe"),
                        f("speed", "Speed", "Mining speed on these blocks (wood 2, stone 4, iron 6, diamond 8, netherite 9, gold 12).", false, 8.0, 0.01, 100),
                        b("correct_for_drops", "Drops items", "Breaking these blocks drops them.", false, true))),
                f("default_mining_speed", "Default speed", "Mining speed on blocks no rule matches.", false, 1.0, 0, 100),
                i("damage_per_block", "Durability per block", "Durability lost per block mined.", false, 1, 0, 100),
                b("can_destroy_blocks_in_creative", "Breaks in creative", "Can break blocks in creative mode (swords cannot).", false, true)));
        OBJECTS.put(DataComponents.FOOD, schema(
                i("nutrition", "Hunger restored", "Half shanks of hunger restored (steak: 8).", true, 4, 0, 40),
                f("saturation", "Saturation", "Saturation given (steak: 12.8).", true, 2.4, 0, 40),
                b("can_always_eat", "Eat when full", "Can be eaten with a full hunger bar.", false, false)));
        OBJECTS.put(DataComponents.CONSUMABLE, schema(
                f("consume_seconds", "Time to eat", "Seconds it takes to consume (food 1.6, potions 1.6, dried kelp 0.8).", false, 1.6, 0, 60),
                e("animation", "Animation", "How the player holds it while using.", false, "eat", ANIMATIONS),
                id("sound", "Sound", "Sound while consuming.", false, "sound", "minecraft:entity.generic.eat"),
                b("has_consume_particles", "Particles", "Show item particles while consuming.", false, true),
                list("on_consume_effects", "Effects when consumed", "Effects, teleporting, sounds, clearing effects...", false, consumeEffect())));
        OBJECTS.put(DataComponents.DEATH_PROTECTION, schema(
                list("death_effects", "Effects when it saves you", "What happens when it saves the holder from death.", false, consumeEffect())));
        OBJECTS.put(DataComponents.EQUIPPABLE, schema(
                e("slot", "Slot", "Where it is worn.", true, "head", SLOTS),
                id("equip_sound", "Equip sound", "Sound when put on.", false, "sound", "minecraft:item.armor.equip_generic"),
                t("asset_id", "Armor model", "Equipment model: minecraft:leather, chainmail, iron, gold, diamond, netherite, turtle_scute, armadillo_scute, elytra...", false, "minecraft:diamond"),
                t("camera_overlay", "Screen overlay", "Texture drawn over the screen when worn (carved pumpkin: misc/pumpkinblur).", false, "minecraft:misc/pumpkinblur"),
                set("allowed_entities", "Who can wear it", "An entity, a list, or a #tag; leave out for anyone.", false, "entity", "minecraft:player"),
                b("dispensable", "Dispensers equip it", "A dispenser puts it on a mob in front.", false, true),
                b("swappable", "Swap by right-click", "Right-clicking swaps it with what is worn.", false, true),
                b("damage_on_hurt", "Damaged when hit", "Loses durability when the wearer is hurt.", false, true),
                b("equip_on_interact", "Equip on mobs", "Right-clicking a mob puts it on that mob.", false, false),
                b("can_be_sheared", "Shears remove it", "Shears take it off a mob.", false, false),
                id("shearing_sound", "Shearing sound", "Sound when sheared off.", false, "sound", "minecraft:entity.sheep.shear")));
        OBJECTS.put(DataComponents.USE_COOLDOWN, schema(
                f("seconds", "Cooldown (seconds)", "Time before it can be used again.", true, 1.0, 0.05, 3600),
                t("cooldown_group", "Cooldown group", "Items in the same group share the cooldown (an id).", false, "minecraft:my_group")));
        OBJECTS.put(DataComponents.USE_EFFECTS, schema(
                b("can_sprint", "Sprint while using", "Can sprint while using it.", false, false),
                b("interact_vibrations", "Makes vibrations", "Using it can trigger sculk.", false, true),
                f("speed_multiplier", "Speed while using", "Walk speed while using (0 to 1; 0.2 is normal).", false, 0.2, 0, 1)));
        OBJECTS.put(DataComponents.ENCHANTABLE, schema(
                i("value", "Enchantability", "How good enchanting table offers are (wood 15, iron 9, gold 22, diamond 10).", true, 15, 1, 255)));
        OBJECTS.put(DataComponents.REPAIRABLE, schema(
                set("items", "Repaired with", "An item, a list, or a #tag used to repair it in an anvil.", true, "item", "minecraft:diamond")));
        OBJECTS.put(DataComponents.DAMAGE_RESISTANT, schema(
                set("types", "Immune to", "Damage types the dropped item survives (#minecraft:is_fire, #minecraft:is_explosion...).", true, "damage type", "#minecraft:is_fire")));
        OBJECTS.put(DataComponents.BLOCKS_ATTACKS, schema(
                f("block_delay_seconds", "Raise time", "Seconds after raising before it blocks.", false, 0.25, 0, 60),
                f("disable_cooldown_scale", "Axe stun scale", "How long an axe disables it (0 = never).", false, 1.0, 0, 10),
                list("damage_reductions", "Damage blocked", "How much damage is blocked, per damage type.", false, schema(
                        f("horizontal_blocking_angle", "Angle", "Angle in front that is covered, in degrees.", false, 90.0, 0.01, 360),
                        set("type", "Damage types", "Leave out for all damage.", false, "damage type", "#minecraft:is_projectile"),
                        f("base", "Base blocked", "Damage always blocked.", true, 0.0, NO, NO),
                        f("factor", "Fraction blocked", "Fraction of the rest blocked (1 = all).", true, 1.0, NO, NO))),
                obj("item_damage", "Durability used", "Durability lost when blocking.", false, schema(
                        f("threshold", "Threshold", "Damage below this costs no durability.", true, 3.0, 0, NO),
                        f("base", "Base", "Durability always lost.", true, 1.0, NO, NO),
                        f("factor", "Factor", "Durability lost per point of damage.", true, 1.0, NO, NO))),
                set("bypassed_by", "Not blocked", "Damage types that go through.", false, "damage type", "#minecraft:bypasses_shield"),
                id("block_sound", "Block sound", "Sound when it blocks.", false, "sound", "minecraft:item.shield.block"),
                id("disabled_sound", "Disabled sound", "Sound when an axe disables it.", false, "sound", "minecraft:item.shield.break")));
        OBJECTS.put(DataComponents.ATTACK_RANGE, schema(
                f("min_reach", "Min reach", "Closest it can hit, in blocks.", false, 0.0, 0, 64),
                f("max_reach", "Max reach", "Farthest it can hit, in blocks (3 is normal).", false, 3.0, 0, 64),
                f("min_creative_reach", "Min reach (creative)", "", false, 0.0, 0, 64),
                f("max_creative_reach", "Max reach (creative)", "", false, 5.0, 0, 64),
                f("hitbox_margin", "Hitbox margin", "Extra size of targets when aiming.", false, 0.3, 0, 1),
                f("mob_factor", "Mob reach factor", "Reach multiplier when a mob uses it.", false, 1.0, 0, 2)));
        OBJECTS.put(DataComponents.PIERCING_WEAPON, schema(
                b("deals_knockback", "Knockback", "Pushes hit targets back.", false, true),
                b("dismounts", "Dismounts", "Knocks riders off.", false, false),
                id("sound", "Sound", "Sound of the jab.", false, "sound", "minecraft:item.spear.attack"),
                id("hit_sound", "Hit sound", "Sound when it hits.", false, "sound", "minecraft:item.spear.hit")));
        OBJECTS.put(DataComponents.KINETIC_WEAPON, schema(
                i("contact_cooldown_ticks", "Hit cooldown (ticks)", "Ticks before the same target can be hit again.", false, 10, 0, NO),
                i("delay_ticks", "Delay (ticks)", "Ticks before the charge starts.", false, 0, 0, NO),
                obj("dismount_conditions", "Dismount when", "Charge needed to knock riders off.", false, kineticCondition()),
                obj("knockback_conditions", "Knockback when", "Charge needed to push back.", false, kineticCondition()),
                obj("damage_conditions", "Damage when", "Charge needed to deal damage.", false, kineticCondition()),
                f("forward_movement", "Lunge", "How far the user moves forward.", false, 0.0, NO, NO),
                f("damage_multiplier", "Damage multiplier", "Damage per unit of speed.", false, 1.0, NO, NO),
                id("sound", "Sound", "", false, "sound", "minecraft:item.spear.attack"),
                id("hit_sound", "Hit sound", "", false, "sound", "minecraft:item.spear.hit")));
        OBJECTS.put(DataComponents.ATTACK_ANIMATION, swing());
        OBJECTS.put(DataComponents.INTERACT_ANIMATION, swing());
        OBJECTS.put(DataComponents.COOKING_FUEL, schema(
                i("burn_time", "Burn time (ticks)", "How long it burns (coal: 1600).", true, 1600, 0, NO),
                f("speed_multiplier", "Cooking speed", "Smelting speed multiplier.", true, 1.0, 0, NO)));
        OBJECTS.put(DataComponents.BREWING_FUEL, schema(
                i("uses", "Uses", "Brews it powers (blaze powder: 20).", true, 20, 0, NO),
                f("speed_multiplier", "Brewing speed", "Brewing speed multiplier.", true, 1.0, 0, NO)));
        OBJECTS.put(DataComponents.COMPOSTABLE, schema(
                i("layers", "Compost layers", "Layers added to a composter.", true, 1, 0, 7)));
        OBJECTS.put(DataComponents.MOB_VISIBILITY, schema(
                set("targeting_entity_types", "Mobs", "Mobs whose sight it changes.", true, "entity", "minecraft:zombie"),
                f("visibility", "Visibility", "How visible the wearer is to them (1 normal, 0 invisible).", true, 0.5, 0, 10)));
        OBJECTS.put(DataComponents.VILLAGER_FOOD, schema(
                i("nutrition", "Food value", "How much it feeds a villager.", true, 4, 1, 100)));
        OBJECTS.put(DataComponents.LODESTONE_TRACKER, schema(
                obj("target", "Target", "Where the compass points.", false, schema(
                        id("dimension", "Dimension", "", true, "dimension", "minecraft:overworld"),
                        new Field("pos", "Position", "Block position as [I;x,y,z].", Type.TEXT, true, "[I;0,64,0]", NO, NO, List.of(), null, null, null))),
                b("tracked", "Needs the lodestone", "Stops pointing when the lodestone is broken.", false, true)));
        OBJECTS.put(DataComponents.CUSTOM_MODEL_DATA, schema(
                values("floats", "Numbers", "Numbers resource packs read.", false, f("", "", "", true, 1.0, NO, NO)),
                values("flags", "Flags", "On/off values.", false, b("", "", "", true, true)),
                values("strings", "Strings", "Text values.", false, t("", "", "", true, "")),
                values("colors", "Colors", "Colors as numbers (0xRRGGBB).", false, i("", "", "", true, 0xFFFFFF, NO, NO))));
        OBJECTS.put(DataComponents.CONTAINER_LOOT, schema(
                id("loot_table", "Loot table", "Loot generated on first open.", true, "loot table", "minecraft:chests/simple_dungeon"),
                new Field("seed", "Seed", "Same seed, same loot (0 is random).", Type.INT, false, "0L", NO, NO, List.of(), null, null, null)));
        OBJECTS.put(DataComponents.ENTITY_DATA, entityData());
        OBJECTS.put(DataComponents.BUCKET_ENTITY_DATA, schema(
                b("NoAI", "No AI", "", false, false), b("Silent", "Silent", "", false, false),
                b("NoGravity", "No gravity", "", false, false), b("Glowing", "Glowing", "", false, false),
                b("Invulnerable", "Invulnerable", "", false, false), f("Health", "Health", "", false, 3.0, 0, 1024),
                i("Age", "Age (ticks)", "Negative: a baby.", false, 0, NO, NO)));
        OBJECTS.put(DataComponents.BLOCK_ENTITY_DATA, schema(
                id("id", "Block entity", "Which block entity the data is for.", true, "block entity", "minecraft:chest"),
                t("CustomName", "Name", "Name of the container.", false, ""),
                t("lock", "Lock", "Opens only with a matching item (edit in the lock editor).", false, "")));

        VALUES.put(DataComponents.MAX_STACK_SIZE, i("", "Max stack size", "How many fit in one slot.", true, 64, 1, 99));
        VALUES.put(DataComponents.MAX_DAMAGE, i("", "Max durability", "Uses before it breaks.", true, 100, 1, 100000));
        VALUES.put(DataComponents.DAMAGE, i("", "Damage", "Uses already taken.", true, 0, 0, 100000));
        VALUES.put(DataComponents.REPAIR_COST, i("", "Repair cost", "Extra levels anvils charge.", true, 0, 0, 100));
        VALUES.put(DataComponents.MINIMUM_ATTACK_CHARGE, f("", "Minimum attack charge", "How charged the attack must be (0 to 1).", true, 0.5, 0, 1));
        VALUES.put(DataComponents.POTION_DURATION_SCALE, f("", "Duration scale", "Multiplies the length of its effects.", true, 1.0, 0, 100));
        VALUES.put(DataComponents.OMINOUS_BOTTLE_AMPLIFIER, i("", "Bad Omen level", "0 is level I.", true, 0, 0, 4));
        VALUES.put(DataComponents.MAP_ID, i("", "Map id", "Which map it shows.", true, 0, 0, NO));
        VALUES.put(DataComponents.ITEM_MODEL, id("", "Model", "Item whose model it uses (or a resource pack model id).", true, "item", "minecraft:diamond"));
        VALUES.put(DataComponents.TOOLTIP_STYLE, t("", "Tooltip style", "Resource pack tooltip id.", true, "minecraft:diamond"));
        VALUES.put(DataComponents.DAMAGE_TYPE, id("", "Damage type", "Kind of damage its hits deal.", true, "damage type", "minecraft:generic"));
        VALUES.put(DataComponents.BREAK_SOUND, id("", "Break sound", "Sound when it breaks.", true, "sound", "minecraft:entity.item.break"));
        VALUES.put(DataComponents.NOTE_BLOCK_SOUND, id("", "Note block sound", "Sound a head plays on a note block.", true, "sound", "minecraft:entity.pig.ambient"));
        VALUES.put(DataComponents.JUKEBOX_PLAYABLE, id("", "Song", "Song it plays in a jukebox.", true, "jukebox song", "minecraft:cat"));
        VALUES.put(DataComponents.INSTRUMENT, id("", "Horn sound", "Goat horn sound.", true, "instrument", "minecraft:ponder_goat_horn"));
        VALUES.put(DataComponents.PROVIDES_TRIM_MATERIAL, id("", "Trim material", "Material it gives in a smithing table.", true, "trim material", "minecraft:diamond"));
        VALUES.put(DataComponents.PROVIDES_BANNER_PATTERNS, set("", "Banner patterns", "A pattern, a list or a #tag it unlocks in the loom.", true, "banner pattern", "#minecraft:pattern_item/flower"));
        VALUES.put(DataComponents.USE_REMAINDER, id("", "Leaves behind", "Item left after it is used up.", true, "item", "minecraft:bowl"));
        VALUES.put(DataComponents.RARITY, e("", "Rarity", "Name color.", true, "common", "common", "uncommon", "rare", "epic"));
        VALUES.put(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, b("", "Glint", "Force the enchantment shine on or off.", true, true));
        VALUES.put(DataComponents.BASE_COLOR, e("", "Base color", "", true, "white", dyes()));
        VALUES.put(DataComponents.DYE, e("", "Dye color", "", true, "white", dyes()));

        // Mob variants: on spawn eggs, buckets and paintings the mob (or painting) comes out as this.
        String mob = "The mob that comes out of this item looks like this.";
        VALUES.put(DataComponents.AXOLOTL_VARIANT, e("", "Axolotl color", mob, true, "lucy", names(net.minecraft.world.entity.animal.axolotl.Axolotl.Variant.values())));
        VALUES.put(DataComponents.FOX_VARIANT, e("", "Fox variant", mob, true, "red", names(net.minecraft.world.entity.animal.fox.Fox.Variant.values())));
        VALUES.put(DataComponents.SALMON_SIZE, e("", "Salmon size", mob, true, "medium", names(net.minecraft.world.entity.animal.fish.Salmon.Variant.values())));
        VALUES.put(DataComponents.PARROT_VARIANT, e("", "Parrot variant", mob, true, "red_blue", names(net.minecraft.world.entity.animal.parrot.Parrot.Variant.values())));
        VALUES.put(DataComponents.TROPICAL_FISH_PATTERN, e("", "Tropical fish pattern", mob, true, "kob", names(net.minecraft.world.entity.animal.fish.TropicalFish.Pattern.values())));
        VALUES.put(DataComponents.TROPICAL_FISH_BASE_COLOR, e("", "Tropical fish body color", mob, true, "white", dyes()));
        VALUES.put(DataComponents.TROPICAL_FISH_PATTERN_COLOR, e("", "Tropical fish pattern color", mob, true, "white", dyes()));
        VALUES.put(DataComponents.MOOSHROOM_VARIANT, e("", "Mooshroom variant", mob, true, "red", names(net.minecraft.world.entity.animal.cow.MushroomCow.Variant.values())));
        VALUES.put(DataComponents.RABBIT_VARIANT, e("", "Rabbit variant", mob, true, "brown", names(net.minecraft.world.entity.animal.rabbit.Rabbit.Variant.values())));
        VALUES.put(DataComponents.HORSE_VARIANT, e("", "Horse color", mob, true, "white", names(net.minecraft.world.entity.animal.equine.Variant.values())));
        VALUES.put(DataComponents.LLAMA_VARIANT, e("", "Llama color", mob, true, "creamy", names(net.minecraft.world.entity.animal.equine.Llama.Variant.values())));
        VALUES.put(DataComponents.WOLF_COLLAR, e("", "Wolf collar", mob, true, "red", dyes()));
        VALUES.put(DataComponents.CAT_COLLAR, e("", "Cat collar", mob, true, "red", dyes()));
        VALUES.put(DataComponents.SHEEP_COLOR, e("", "Sheep wool color", mob, true, "white", dyes()));
        VALUES.put(DataComponents.SHULKER_COLOR, e("", "Shulker color", mob, true, "purple", dyes()));
        VALUES.put(DataComponents.VILLAGER_VARIANT, id("", "Villager type", mob, true, "villager type", "minecraft:plains"));
        VALUES.put(DataComponents.PAINTING_VARIANT, id("", "Painting", "The painting it places.", true, "painting", "minecraft:kebab"));
        VALUES.put(DataComponents.WOLF_VARIANT, id("", "Wolf variant", mob, true, "wolf variant", "minecraft:pale"));
        VALUES.put(DataComponents.WOLF_SOUND_VARIANT, id("", "Wolf sound", mob, true, "wolf sound", "minecraft:classic"));
        VALUES.put(DataComponents.CAT_VARIANT, id("", "Cat variant", mob, true, "cat variant", "minecraft:tabby"));
        VALUES.put(DataComponents.CAT_SOUND_VARIANT, id("", "Cat sound", mob, true, "cat sound", "minecraft:classic"));
        VALUES.put(DataComponents.FROG_VARIANT, id("", "Frog variant", mob, true, "frog variant", "minecraft:temperate"));
        VALUES.put(DataComponents.PIG_VARIANT, id("", "Pig variant", mob, true, "pig variant", "minecraft:temperate"));
        VALUES.put(DataComponents.PIG_SOUND_VARIANT, id("", "Pig sound", mob, true, "pig sound", "minecraft:classic"));
        VALUES.put(DataComponents.COW_VARIANT, id("", "Cow variant", mob, true, "cow variant", "minecraft:temperate"));
        VALUES.put(DataComponents.COW_SOUND_VARIANT, id("", "Cow sound", mob, true, "cow sound", "minecraft:classic"));
        VALUES.put(DataComponents.CHICKEN_VARIANT, id("", "Chicken variant", mob, true, "chicken variant", "minecraft:temperate"));
        VALUES.put(DataComponents.CHICKEN_SOUND_VARIANT, id("", "Chicken sound", mob, true, "chicken sound", "minecraft:classic"));
        VALUES.put(DataComponents.ZOMBIE_NAUTILUS_VARIANT, id("", "Zombie nautilus variant", mob, true, "zombie nautilus variant", "minecraft:temperate"));
    }

    private static String[] names(net.minecraft.util.StringRepresentable[] values) {
        String[] out = new String[values.length];
        for (int k = 0; k < values.length; k++) out[k] = values[k].getSerializedName();
        return out;
    }

    private static String[] dyes() {
        net.minecraft.world.item.DyeColor[] all = net.minecraft.world.item.DyeColor.values();
        String[] out = new String[all.length];
        for (int k = 0; k < all.length; k++) out[k] = all[k].getSerializedName();
        return out;
    }

    /** The schema of a component whose value is an object, or null. */
    public static @Nullable Schema object(DataComponentType<?> type) {
        return OBJECTS.get(type);
    }

    /** The spec of a component whose value is a single plain value, or null. */
    public static @Nullable Field value(DataComponentType<?> type) {
        return VALUES.get(type);
    }

    public static boolean has(DataComponentType<?> type) {
        return OBJECTS.containsKey(type) || VALUES.containsKey(type);
    }
}
