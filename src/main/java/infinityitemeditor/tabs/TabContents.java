package infinityitemeditor.tabs;

import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.config.Config;
import infinityitemeditor.core.ItemData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** What each tab shows. Every method checks for a missing world and catches per item. */
final class TabContents {
    private static final int MAX_BLOCK_ENTITIES = 1024;

    private TabContents() {
    }

    // ---------------------------------------------------------------- hidden items

    /** Every item that no other creative tab shows, plus a few useful variants of hidden things. */
    static void hidden(CreativeModeTab.ItemDisplayParameters params, SafeOutput out) {
        Set<Item> shown = new HashSet<>();
        for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
            if (tab.getType() != CreativeModeTab.Type.CATEGORY || ModTabs.isDynamic(tab)) continue;
            for (ItemStack stack : tab.getDisplayItems()) shown.add(stack.getItem());
        }
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR || shown.contains(item)) continue;
            out.accept(new ItemStack(item));
        }
        // As the original: "Invisible" + the item's own name, both translated.
        for (String frameId : new String[]{"item_frame", "glow_item_frame"}) {
            ItemStack frame = preset(params, frameId, "{\"minecraft:entity_data\":{id:\"minecraft:" + frameId + "\",Invisible:1b}}");
            if (frame.isEmpty()) continue;
            frame.set(DataComponents.CUSTOM_NAME, Component.empty().withStyle(s -> s.withItalic(false))
                    .append(Component.translatable("item.tag.invisible")).append(" ")
                    .append(Component.translatable("item.minecraft." + frameId)));
            out.accept(frame);
        }
        for (int level = 0; level <= 15; level++) {
            out.accept(preset(params, "light", "{\"minecraft:block_state\":{level:\"" + level + "\"}}"));
        }
    }

    // ---------------------------------------------------------------- survival-unobtainable

    /** Items survival never gives you (only creative, commands or world generation). */
    private static final String[] UNOBTAINABLE_ITEMS = {
            "bedrock", "end_portal_frame", "reinforced_deepslate", "budding_amethyst", "farmland", "dirt_path", "frogspawn",
            "chorus_plant", "spawner", "trial_spawner", "vault", "suspicious_sand", "suspicious_gravel", "petrified_oak_slab",
            "infested_stone", "infested_cobblestone", "infested_stone_bricks", "infested_mossy_stone_bricks",
            "infested_cracked_stone_bricks", "infested_chiseled_stone_bricks", "infested_deepslate",
            "command_block", "chain_command_block", "repeating_command_block", "command_block_minecart",
            "barrier", "light", "structure_block", "structure_void", "jigsaw", "test_block", "test_instance_block",
            "debug_stick", "knowledge_book", "player_head", "dragon_egg"
    };

    /** {egg, entity_data, name}: mobs and mob states no egg or natural spawn gives you. */
    private static final String[][] SPECIAL_MOBS = {
            {"zombie_spawn_egg", "{id:\"minecraft:giant\"}", "&fGiant"},
            {"pillager_spawn_egg", "{id:\"minecraft:illusioner\"}", "&fIllusioner"},
            {"creeper_spawn_egg", "{id:\"minecraft:creeper\",powered:1b}", "&bCharged Creeper"},
            {"creeper_spawn_egg", "{id:\"minecraft:creeper\",ignited:1b}", "&cLit Creeper"},
            {"rabbit_spawn_egg", "{id:\"minecraft:rabbit\",RabbitType:99}", "&cThe Killer Bunny"},
            {"skeleton_horse_spawn_egg", "{id:\"minecraft:skeleton_horse\",SkeletonTrap:1b}", "&7Skeleton Trap Horse"},
            {"chicken_spawn_egg", "{id:\"minecraft:chicken\",IsChickenJockey:1b,Passengers:[{id:\"minecraft:zombie\",IsBaby:1b}]}", "&2Chicken Jockey"},
            {"spider_spawn_egg", "{id:\"minecraft:spider\",Passengers:[{id:\"minecraft:skeleton\"}]}", "&8Spider Jockey"},
            {"strider_spawn_egg", "{id:\"minecraft:strider\",Passengers:[{id:\"minecraft:zombified_piglin\"}]}", "&6Strider Jockey"},
            {"vindicator_spawn_egg", "{id:\"minecraft:vindicator\",Johnny:1b}", "&cJohnny"},
            {"sheep_spawn_egg", "{id:\"minecraft:sheep\",CustomName:\"jeb_\"}", "&djeb_ Sheep"},
            {"rabbit_spawn_egg", "{id:\"minecraft:rabbit\",CustomName:\"Toast\"}", "&fToast"},
            {"cow_spawn_egg", "{id:\"minecraft:cow\",CustomName:\"Dinnerbone\"}", "&fDinnerbone Cow"},
            {"sheep_spawn_egg", "{id:\"minecraft:sheep\",Color:6b}", "&dPink Sheep"},
            {"zombie_spawn_egg", "{id:\"minecraft:zombie\",IsBaby:1b,Passengers:[{id:\"minecraft:chicken\"}]}", "&2Baby Zombie on a Chicken"},
            {"armor_stand", "{id:\"minecraft:armor_stand\",Invisible:1b}", "&7Invisible Armor Stand"},
            {"armor_stand", "{id:\"minecraft:armor_stand\",Small:1b,ShowArms:1b}", "&7Small Armor Stand"},
            {"armor_stand", "{id:\"minecraft:armor_stand\",Marker:1b,Invisible:1b}", "&7Marker Armor Stand"},
            // Blocks with no item: a falling block that lands where the egg is used and places it.
            {"ghast_spawn_egg", portal("nether_portal", "{axis:\"x\"}"), "&5Nether Portal &7(X axis)"},
            {"ghast_spawn_egg", portal("nether_portal", "{axis:\"z\"}"), "&5Nether Portal &7(Z axis)"},
            {"ender_dragon_spawn_egg", portal("end_portal", "{}"), "&3End Portal"},
            {"ender_dragon_spawn_egg", portal("end_gateway", "{}"), "&3End Gateway"},
            {"blaze_spawn_egg", portal("fire", "{}"), "&6Fire"},
            {"blaze_spawn_egg", portal("soul_fire", "{}"), "&bSoul Fire"},
            {"drowned_spawn_egg", portal("bubble_column", "{drag:\"true\"}"), "&9Bubble Column &7(down)"},
            {"drowned_spawn_egg", portal("bubble_column", "{drag:\"false\"}"), "&9Bubble Column &7(up)"},
    };

    private static String portal(String block, String properties) {
        return "{id:\"minecraft:falling_block\",Time:1,DropItem:0b,HurtEntities:0b,"
                + "BlockState:{Name:\"minecraft:" + block + "\",Properties:" + properties + "}}";
    }

    /** {block, loot table}: suspicious blocks as they generate in each structure. */
    private static final String[][] SUSPICIOUS = {
            {"suspicious_sand", "minecraft:archaeology/desert_pyramid"},
            {"suspicious_sand", "minecraft:archaeology/desert_well"},
            {"suspicious_sand", "minecraft:archaeology/ocean_ruin_warm"},
            {"suspicious_gravel", "minecraft:archaeology/ocean_ruin_cold"},
            {"suspicious_gravel", "minecraft:archaeology/trail_ruins_common"},
            {"suspicious_gravel", "minecraft:archaeology/trail_ruins_rare"},
    };

    private static final Item[] POTION_FORMS = {Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION, Items.TIPPED_ARROW};
    private static final String[] POTION_FORM_NAMES = {"Potion of ", "Splash Potion of ", "Lingering Potion of ", "Arrow of "};

    /**
     * Everything survival cannot give you: blocks you cannot pick up, a potion for every effect no
     * brewing gives, stews of every effect, every painting, a spawner for every mob, special mobs
     * and suspicious blocks with their loot.
     */
    static void unobtainable(CreativeModeTab.ItemDisplayParameters params, SafeOutput out) {
        for (String id : UNOBTAINABLE_ITEMS) out.accept(preset(params, id, "{}"));
        for (String[] mob : SPECIAL_MOBS) {
            ItemStack egg = preset(params, mob[0], "{\"minecraft:entity_data\":" + mob[1] + "}");
            if (!egg.isEmpty()) out.accept(name(egg, mob[2]));
        }

        // Potions of effects no brewing gives (plus luck, which has a potion but no recipe), in every form.
        params.holders().lookup(Registries.MOB_EFFECT).ifPresent(effects -> {
            Set<String> brewable = new HashSet<>();
            params.holders().lookup(Registries.POTION).ifPresent(potions -> potions.listElements().forEach(p -> {
                if (ItemData.holderId(p).equals("minecraft:luck")) return;
                for (var e : p.value().getEffects()) brewable.add(ItemData.holderId(e.getEffect()));
            }));
            effects.listElements().forEach(effect -> {
                if (brewable.contains(ItemData.holderId(effect))) return;
                int duration = effect.value().isInstantaneous() ? 1 : 3600;
                for (int i = 0; i < POTION_FORMS.length; i++) {
                    ItemStack potion = new ItemStack(POTION_FORMS[i]);
                    potion.set(DataComponents.POTION_CONTENTS, new net.minecraft.world.item.alchemy.PotionContents(Optional.empty(), Optional.empty(),
                            List.of(new net.minecraft.world.effect.MobEffectInstance(effect, duration, 0)), Optional.empty()));
                    potion.set(DataComponents.ITEM_NAME, Component.literal(POTION_FORM_NAMES[i]).append(Component.translatable(effect.value().getDescriptionId())));
                    out.accept(potion);
                }
            });
            // Suspicious stew of every effect, not only the flowers' eight.
            effects.listElements().forEach(effect -> {
                ItemStack stew = new ItemStack(Items.SUSPICIOUS_STEW);
                stew.set(DataComponents.SUSPICIOUS_STEW_EFFECTS, new net.minecraft.world.item.component.SuspiciousStewEffects(
                        List.of(new net.minecraft.world.item.component.SuspiciousStewEffects.Entry(effect, effect.value().isInstantaneous() ? 1 : 200))));
                stew.set(DataComponents.ITEM_NAME, Component.literal("Suspicious Stew of ").append(Component.translatable(effect.value().getDescriptionId())));
                out.accept(stew);
            });
        });
        params.holders().lookup(Registries.POTION).ifPresent(potions -> potions.listElements().forEach(p -> {
            if (!ItemData.holderId(p).equals("minecraft:luck")) return;
            for (Item form : POTION_FORMS) {
                ItemStack luck = new ItemStack(form);
                luck.set(DataComponents.POTION_CONTENTS, new net.minecraft.world.item.alchemy.PotionContents(p));
                out.accept(luck);
            }
        }));

        // Every painting, including the ones that never hang in the world on their own.
        params.holders().lookup(Registries.PAINTING_VARIANT).ifPresent(variants -> variants.listElements().forEach(v -> {
            ItemStack painting = new ItemStack(Items.PAINTING);
            painting.set(DataComponents.PAINTING_VARIANT, v);
            out.accept(painting);
        }));

        // A spawner for every mob that has a spawn egg, plus the two that have none.
        Set<String> mobs = new java.util.LinkedHashSet<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (!(item instanceof net.minecraft.world.item.SpawnEggItem)) continue;
            try {
                mobs.add(ItemData.entityTypeId(ItemData.entityType(new ItemStack(item), EntityTypes.PIG)));
            } catch (RuntimeException ignored) {
                // skip
            }
        }
        mobs.add("minecraft:giant");
        mobs.add("minecraft:illusioner");
        for (String mob : mobs) {
            ItemStack spawner = preset(params, "spawner", "{\"minecraft:block_entity_data\":{id:\"minecraft:mob_spawner\",SpawnData:{entity:{id:\"" + mob + "\"}}}}");
            if (spawner.isEmpty()) continue;
            Optional<net.minecraft.world.entity.EntityType<?>> type = ItemData.entityTypeById(mob);
            Component mobName = type.<Component>map(t -> Component.translatable(t.getDescriptionId())).orElse(Component.literal(mob));
            spawner.set(DataComponents.ITEM_NAME, Component.empty().append(mobName).append(" Spawner"));
            out.accept(spawner);
        }

        // Suspicious blocks with their structure loot, and one with a diamond waiting inside.
        for (String[] s : SUSPICIOUS) {
            ItemStack block = preset(params, s[0], "{\"minecraft:block_entity_data\":{id:\"minecraft:brushable_block\",LootTable:\"" + s[1] + "\"}}");
            if (block.isEmpty()) continue;
            String where = s[1].substring(s[1].indexOf('/') + 1).replace('_', ' ');
            block.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                    Component.literal("Loot: " + where).withStyle(s2 -> s2.withItalic(false).withColor(net.minecraft.ChatFormatting.GRAY)))));
            out.accept(block);
        }
        for (String id : new String[]{"suspicious_sand", "suspicious_gravel"}) {
            out.accept(name(preset(params, id, "{\"minecraft:block_entity_data\":{id:\"minecraft:brushable_block\",item:{id:\"minecraft:diamond\",count:1}}}"),
                    "&bSuspicious " + (id.endsWith("sand") ? "Sand" : "Gravel") + " (Diamond)"));
        }
    }

    // ---------------------------------------------------------------- block states

    /** Combinations the per-property scan below cannot make: several properties at once. */
    private static final String[][] STATE_COMBOS = {
            {"minecraft:candle", "lit=true,candles=4"},
            {"minecraft:sea_pickle", "pickles=4,waterlogged=false"},
            {"minecraft:brown_mushroom_block", "north=false,south=false,east=false,west=false,up=false,down=false"},
            {"minecraft:red_mushroom_block", "north=false,south=false,east=false,west=false,up=false,down=false"},
            {"minecraft:mushroom_stem", "north=false,south=false,east=false,west=false,up=false,down=false"},
            {"minecraft:chiseled_bookshelf", "slot_0_occupied=true,slot_1_occupied=true,slot_2_occupied=true,slot_3_occupied=true,slot_4_occupied=true,slot_5_occupied=true"},
            {"minecraft:brewing_stand", "has_bottle_0=true,has_bottle_1=true,has_bottle_2=true"},
            {"minecraft:creaking_heart", "creaking_heart_state=awake,natural=true"},
            {"minecraft:glow_berries", "berries=true,age=25"},
            {"minecraft:mangrove_propagule", "hanging=true,age=4"},
            {"minecraft:pointed_dripstone", "thickness=tip_merge,vertical_direction=down"},
    };

    /** On/off states worth having the other way round. */
    private static final Set<String> BOOLEAN_STATES = Set.of("lit", "open", "can_summon", "unstable", "extended", "eye", "snowy",
            "ominous", "hanging", "conditional", "inverted", "enabled", "triggered", "signal_fire", "berries", "bloom", "shrieking",
            "cracked", "crafting", "natural", "persistent", "attached", "disarmed", "tip", "map", "locked", "has_book", "has_record");
    /** Blocks whose "powered" state is worth a variant (the rest are buttons, doors and plates). */
    private static final Set<String> POWERED_BLOCKS = Set.of("minecraft:lever", "minecraft:lightning_rod", "minecraft:observer",
            "minecraft:repeater", "minecraft:comparator", "minecraft:copper_bulb", "minecraft:exposed_copper_bulb",
            "minecraft:weathered_copper_bulb", "minecraft:oxidized_copper_bulb", "minecraft:note_block", "minecraft:dispenser", "minecraft:dropper");
    /** Number states: the variant takes the far end of the range (full, grown, charged...). */
    private static final Set<String> NUMBER_STATES = Set.of("age", "bites", "candles", "eggs", "hatch", "layers", "level", "honey_level",
            "moisture", "pickles", "charges", "hydration", "dusted", "flower_amount", "segment_amount", "stage", "power", "delay");
    /** Mode states: every value gets its own variant. */
    private static final Set<String> MODE_STATES = Set.of("mode", "tilt", "sculk_sensor_phase", "trial_spawner_state", "vault_state",
            "creaking_heart_state", "copper_golem_pose", "attachment", "potent_sulfur_state", "leaves", "thickness", "orientation");

    /**
     * Every block item in states survival never gives you: lit, open, grown, filled, charged,
     * double slabs, every mode... found from the blocks' own properties, so new blocks and other
     * mods' blocks are covered too. Each carries a gray lore line naming its state.
     */
    static void blockStates(CreativeModeTab.ItemDisplayParameters params, SafeOutput out) {
        Set<String> done = new HashSet<>();
        for (String[] combo : STATE_COMBOS) {
            if (done.add(combo[0] + "|" + combo[1])) variant(params, out, combo[0], combo[1]);
        }
        for (net.minecraft.world.level.block.Block block : BuiltInRegistries.BLOCK) {
            if (!(block.asItem() instanceof net.minecraft.world.item.BlockItem blockItem) || blockItem.getBlock() != block) continue;
            String id = BuiltInRegistries.ITEM.getKey(blockItem).toString();
            if (id.equals("minecraft:light")) continue; // all 16 levels are in the hidden tab
            BlockState def = block.defaultBlockState();
            for (net.minecraft.world.level.block.state.properties.Property<?> p : block.getStateDefinition().getProperties()) {
                for (String value : interestingValues(id, def, p)) {
                    String state = p.getName() + "=" + value;
                    if (done.add(id + "|" + state)) variant(params, out, id, state);
                }
            }
        }
    }

    private static <T extends Comparable<T>> List<String> interestingValues(String blockId, BlockState def,
                                                                            net.minecraft.world.level.block.state.properties.Property<T> p) {
        List<String> out = new ArrayList<>();
        String name = p.getName();
        T current = def.getValue(p);
        List<T> values = new ArrayList<>(p.getPossibleValues());
        if (p instanceof net.minecraft.world.level.block.state.properties.BooleanProperty) {
            if (BOOLEAN_STATES.contains(name) || (name.equals("powered") && POWERED_BLOCKS.contains(blockId))) {
                out.add(p.getName(Boolean.TRUE.equals(current) ? (T) Boolean.FALSE : (T) Boolean.TRUE));
            }
        } else if (p instanceof net.minecraft.world.level.block.state.properties.IntegerProperty) {
            if (NUMBER_STATES.contains(name) && values.size() > 1) {
                T far = current.equals(values.getLast()) ? values.getFirst() : values.getLast();
                out.add(p.getName(far));
            }
        } else if (current instanceof net.minecraft.world.level.block.state.properties.SlabType) {
            out.add("double");
        } else if (MODE_STATES.contains(name)) {
            for (T v : values) if (!v.equals(current)) out.add(p.getName(v));
        }
        return out;
    }

    /** The block item with a block_state, and a gray lore line naming the state. */
    private static void variant(CreativeModeTab.ItemDisplayParameters params, SafeOutput out, String id, String state) {
        StringBuilder props = new StringBuilder();
        for (String pair : state.split(",")) {
            int eq = pair.indexOf('=');
            if (props.length() > 0) props.append(',');
            props.append(pair, 0, eq).append(":\"").append(pair.substring(eq + 1)).append('"');
        }
        String lore = state.replace(",", ", ").replace("=", ": ");
        out.accept(presetFull(params, id.contains(":") ? id : "minecraft:" + id, "{\"minecraft:block_state\":{" + props + "},"
                + "\"minecraft:lore\":[{text:\"" + lore + "\",color:\"gray\",italic:false}]}"));
    }

    // ---------------------------------------------------------------- nearby blocks

    static void nearbyBlocks(CreativeModeTab.ItemDisplayParameters params, SafeOutput out) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) return;
        int r = Config.get().nearbyBlocksTabRadius;
        HolderLookup.Provider registries = level.registryAccess();
        BlockPos center = player.blockPosition();
        // As in the original: each block counted, fluid sources as buckets, block entities with
        // their data, bedrock skipped, rarest first. The count is the stack size.
        Map<Item, Integer> counts = new LinkedHashMap<>();
        Set<ItemStack> withData = net.minecraft.world.item.ItemStackLinkedSet.createTypeAndComponentsSet();
        List<ItemStack> dataStacks = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx < r; dx++) {
            for (int dy = -r; dy < r; dy++) {
                for (int dz = -r; dz < r; dz++) {
                    pos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (level.isOutsideBuildHeight(pos) || !level.isLoaded(pos)) continue;
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || state.is(net.minecraft.world.level.block.Blocks.BEDROCK)) continue;
                    Item item = state.getBlock().asItem();
                    if (state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) {
                        if (!state.getFluidState().isSource()) continue;
                        item = infinityitemeditor.compat.McCompat.bucket(state.getFluidState().getType());
                    }
                    if (item == Items.AIR) continue;
                    if (state.hasBlockEntity()) {
                        BlockEntity be = level.getBlockEntity(pos);
                        if (be != null) {
                            try {
                                ItemStack stack = blockEntityStack(be, registries);
                                if (!stack.isEmpty()) {
                                    if (withData.add(stack)) {
                                        dataStacks.add(stack);
                                    } else {
                                        for (ItemStack ex : dataStacks) {
                                            if (ItemStack.isSameItemSameComponents(ex, stack)) {
                                                ex.setCount(Math.min(ex.getMaxStackSize(), ex.getCount() + 1));
                                                break;
                                            }
                                        }
                                    }
                                    continue;
                                }
                            } catch (RuntimeException e) {
                                // Fall back to the plain item below.
                            }
                        }
                    }
                    counts.merge(item, 1, Integer::sum);
                }
            }
        }
        for (ItemStack stack : dataStacks) out.accept(stack, stack.getCount());
        // Plain vanilla items (no marker data), rarest first, each as a stack of how many were
        // found nearby (up to the item's max stack size).
        counts.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .forEach(e -> out.accept(new ItemStack(e.getKey()), e.getValue()));
    }

    // ---------------------------------------------------------------- mob variants

    /**
     * Every variant the game has, ready to take: an axolotl bucket per color, the 22 named
     * tropical fish, salmon sizes, and a spawn egg per variant of every mob that has them (wolves,
     * cats, frogs, pigs, cows, chickens, villager types, foxes, parrots, rabbits, horses, llamas,
     * mooshrooms, sheep and shulker colors...). Each is named after its variant.
     */
    static void variants(CreativeModeTab.ItemDisplayParameters params, SafeOutput out) {
        for (var v : net.minecraft.world.entity.animal.axolotl.Axolotl.Variant.values()) {
            variant(out, "axolotl_bucket", DataComponents.AXOLOTL_VARIANT, v, v.getSerializedName());
        }
        for (var v : net.minecraft.world.entity.animal.axolotl.Axolotl.Variant.values()) {
            variant(out, "axolotl_spawn_egg", DataComponents.AXOLOTL_VARIANT, v, v.getSerializedName());
        }
        List<net.minecraft.world.entity.animal.fish.TropicalFish.Variant> fish = net.minecraft.world.entity.animal.fish.TropicalFish.COMMON_VARIANTS;
        for (int i = 0; i < fish.size(); i++) {
            var v = fish.get(i);
            ItemStack bucket = itemOf("tropical_fish_bucket");
            if (bucket.isEmpty()) break;
            bucket.set(DataComponents.TROPICAL_FISH_PATTERN, v.pattern());
            bucket.set(DataComponents.TROPICAL_FISH_BASE_COLOR, v.baseColor());
            bucket.set(DataComponents.TROPICAL_FISH_PATTERN_COLOR, v.patternColor());
            bucket.set(DataComponents.ITEM_NAME, Component.translatable(net.minecraft.world.entity.animal.fish.TropicalFish.getPredefinedName(i))
                    .append(" ").append(Component.translatable("item.minecraft.bucket")));
            out.accept(bucket);
        }
        for (var v : net.minecraft.world.entity.animal.fish.Salmon.Variant.values()) {
            variant(out, "salmon_bucket", DataComponents.SALMON_SIZE, v, v.getSerializedName());
        }
        holders(out, "wolf_spawn_egg", DataComponents.WOLF_VARIANT, Registries.WOLF_VARIANT);
        holders(out, "cat_spawn_egg", DataComponents.CAT_VARIANT, Registries.CAT_VARIANT);
        holders(out, "frog_spawn_egg", DataComponents.FROG_VARIANT, Registries.FROG_VARIANT);
        holders(out, "pig_spawn_egg", DataComponents.PIG_VARIANT, Registries.PIG_VARIANT);
        holders(out, "cow_spawn_egg", DataComponents.COW_VARIANT, Registries.COW_VARIANT);
        holders(out, "chicken_spawn_egg", DataComponents.CHICKEN_VARIANT, Registries.CHICKEN_VARIANT);
        holders(out, "zombie_nautilus_spawn_egg", DataComponents.ZOMBIE_NAUTILUS_VARIANT, Registries.ZOMBIE_NAUTILUS_VARIANT);
        holders(out, "villager_spawn_egg", DataComponents.VILLAGER_VARIANT, Registries.VILLAGER_TYPE);
        holders(out, "zombie_villager_spawn_egg", DataComponents.VILLAGER_VARIANT, Registries.VILLAGER_TYPE);
        for (var v : net.minecraft.world.entity.animal.fox.Fox.Variant.values()) variant(out, "fox_spawn_egg", DataComponents.FOX_VARIANT, v, v.getSerializedName());
        for (var v : net.minecraft.world.entity.animal.parrot.Parrot.Variant.values()) variant(out, "parrot_spawn_egg", DataComponents.PARROT_VARIANT, v, v.getSerializedName());
        for (var v : net.minecraft.world.entity.animal.rabbit.Rabbit.Variant.values()) variant(out, "rabbit_spawn_egg", DataComponents.RABBIT_VARIANT, v, v.getSerializedName());
        for (var v : net.minecraft.world.entity.animal.equine.Variant.values()) variant(out, "horse_spawn_egg", DataComponents.HORSE_VARIANT, v, v.getSerializedName());
        for (var v : net.minecraft.world.entity.animal.equine.Llama.Variant.values()) {
            variant(out, "llama_spawn_egg", DataComponents.LLAMA_VARIANT, v, v.getSerializedName());
            variant(out, "trader_llama_spawn_egg", DataComponents.LLAMA_VARIANT, v, v.getSerializedName());
        }
        for (var v : net.minecraft.world.entity.animal.cow.MushroomCow.Variant.values()) variant(out, "mooshroom_spawn_egg", DataComponents.MOOSHROOM_VARIANT, v, v.getSerializedName());
        for (var c : net.minecraft.world.item.DyeColor.values()) variant(out, "sheep_spawn_egg", DataComponents.SHEEP_COLOR, c, c.getSerializedName());
        for (var c : net.minecraft.world.item.DyeColor.values()) variant(out, "shulker_spawn_egg", DataComponents.SHULKER_COLOR, c, c.getSerializedName());
    }

    private static ItemStack itemOf(String id) {
        return ItemData.itemById("minecraft:" + id).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    /** The item with one variant set and named after it: "Blue Axolotl Bucket". */
    private static <T> void variant(SafeOutput out, String itemId, net.minecraft.core.component.DataComponentType<T> type, T value, String label) {
        ItemStack stack = itemOf(itemId);
        if (stack.isEmpty()) return;
        try {
            Component base = stack.getHoverName();
            stack.set(type, value);
            stack.set(DataComponents.ITEM_NAME, Component.literal(pretty(label) + " ").append(base));
            out.accept(stack);
        } catch (RuntimeException e) {
            // A variant this version does not have.
        }
    }

    private static <T> void holders(SafeOutput out, String itemId, net.minecraft.core.component.DataComponentType<Holder<T>> type,
                                    net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<? extends T>> registry) {
        List<Holder<T>> all = new ArrayList<>(ItemData.<T>holders(registry));
        all.sort((a, b) -> ItemData.holderId(a).compareTo(ItemData.holderId(b)));
        for (Holder<T> h : all) {
            String id = ItemData.holderId(h);
            variant(out, itemId, type, h, id.substring(id.indexOf(':') + 1));
        }
    }

    /** "red_blue" -> "Red Blue". */
    private static String pretty(String id) {
        StringBuilder b = new StringBuilder();
        for (String part : id.split("[_/]")) {
            if (part.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return b.toString();
    }

    // ---------------------------------------------------------------- nearby players

    /**
     * Each nearby player's head (named), then their items: what they hold and wear, or with op
     * their whole inventory and ender chest, fetched from the server when the tab opens.
     */
    static void nearbyPlayers(CreativeModeTab.ItemDisplayParameters params, SafeOutput out) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer self = mc.player;
        if (level == null || self == null) return;
        List<net.minecraft.world.entity.player.Player> players = new ArrayList<>();
        for (net.minecraft.world.entity.player.Player p : level.players()) {
            if (p != self && p.distanceToSqr(self) <= 128 * 128) players.add(p);
        }
        players.sort((a, b) -> Double.compare(a.distanceToSqr(self), b.distanceToSqr(self)));
        for (net.minecraft.world.entity.player.Player p : players) {
            try {
                ItemStack head = new ItemStack(Items.PLAYER_HEAD);
                head.set(DataComponents.PROFILE, p.getProfile());
                head.set(DataComponents.CUSTOM_NAME, Component.literal(p.getName().getString())
                        .withStyle(s -> s.withItalic(false).withColor(net.minecraft.ChatFormatting.YELLOW)));
                out.accept(head);
                infinityitemeditor.core.InventoryCopy.Snapshot full = infinityitemeditor.core.InventoryCopy.fetched(p.getUUID());
                if (full != null) {
                    for (ItemStack s : full.inventory()) out.accept(s, s.getCount());
                    for (ItemStack s : full.ender()) out.accept(s, s.getCount());
                } else {
                    for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
                        ItemStack s = p.getItemBySlot(slot);
                        out.accept(s, s.getCount());
                    }
                }
            } catch (RuntimeException e) {
                // One odd player must not hide the others.
            }
        }
        if (!players.isEmpty()) {
            infinityitemeditor.core.InventoryCopy.fetchAll(mc, players, ModTabs::refreshNearbyPlayers);
        }
    }

    // ---------------------------------------------------------------- loaded block entities

    static void loadedBlockEntities(CreativeModeTab.ItemDisplayParameters params, SafeOutput out) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) return;
        HolderLookup.Provider registries = level.registryAccess();
        int radius = mc.options.getEffectiveRenderDistance();
        int pcx = player.blockPosition().getX() >> 4, pcz = player.blockPosition().getZ() >> 4;
        int count = 0;
        for (int cx = pcx - radius; cx <= pcx + radius && count < MAX_BLOCK_ENTITIES; cx++) {
            for (int cz = pcz - radius; cz <= pcz + radius && count < MAX_BLOCK_ENTITIES; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                for (BlockEntity be : new ArrayList<>(chunk.getBlockEntities().values())) {
                    try {
                        ItemStack stack = blockEntityStack(be, registries);
                        if (!stack.isEmpty()) {
                            out.accept(stack);
                            count++;
                        }
                    } catch (RuntimeException e) {
                        // One odd block entity must not hide the others.
                    }
                }
            }
        }
        // Armor stands: identical ones stack, as in the original tab.
        List<ItemStack> stands = new ArrayList<>();
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof ArmorStand stand) || entity.distanceToSqr(player) > 128 * 128) continue;
            try {
                TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
                stand.saveWithoutId(output);
                CompoundTag tag = output.buildResult();
                for (String key : new String[]{"Pos", "Motion", "UUID", "Rotation", "FallDistance", "Fire", "Air", "OnGround", "PortalCooldown", "fall_distance"}) {
                    tag.remove(key);
                }
                ItemStack stack = new ItemStack(Items.ARMOR_STAND);
                stack.set(DataComponents.ENTITY_DATA, TypedEntityData.of(EntityTypes.ARMOR_STAND, tag));
                if (stand.hasCustomName()) stack.set(DataComponents.CUSTOM_NAME, stand.getCustomName());
                boolean found = false;
                for (ItemStack ex : stands) {
                    if (ItemStack.isSameItemSameComponents(ex, stack)) {
                        ex.setCount(Math.min(ex.getMaxStackSize(), ex.getCount() + 1));
                        found = true;
                        break;
                    }
                }
                if (!found) stands.add(stack);
            } catch (RuntimeException e) {
                // skip
            }
        }
        for (ItemStack stack : stands) out.accept(stack, stack.getCount());
    }

    private static ItemStack blockEntityStack(BlockEntity be, HolderLookup.Provider registries) {
        // Exactly what vanilla's Ctrl + pick block builds (ServerGamePacketListenerImpl.addBlockDataToItem):
        // the block's own clone item, the block entity data without the parts that are already
        // item components, then those components. Keeping both copies made the item differ from a
        // vanilla one, and servers such as TotalFreedom deleted it as cursed.
        BlockState state = be.getBlockState();
        Item item = state.getBlock().asItem();
        if (item == Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = be.getLevel() != null ? state.getCloneItemStack(be.getLevel(), be.getBlockPos(), true) : new ItemStack(item);
        if (stack.isEmpty()) stack = new ItemStack(item);
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(be.problemPath(), InfinityItemEditor.LOGGER)) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            be.saveCustomOnly(output);
            be.removeComponentsFromTag(output);
            net.minecraft.world.item.BlockItem.setBlockEntityData(stack, be.getType(), output);
            stack.applyComponents(be.collectComponents());
        }
        stack.setCount(1);
        return ItemStack.validateStrict(stack).result().orElse(new ItemStack(item));
    }

    // ---------------------------------------------------------------- armor trims

    static void trims(CreativeModeTab.ItemDisplayParameters params, SafeOutput out) {
        Optional<? extends HolderLookup.RegistryLookup<TrimPattern>> patterns = params.holders().lookup(Registries.TRIM_PATTERN);
        Optional<? extends HolderLookup.RegistryLookup<TrimMaterial>> materials = params.holders().lookup(Registries.TRIM_MATERIAL);
        if (patterns.isEmpty() || materials.isEmpty()) return;
        List<Holder<TrimMaterial>> materialList = new ArrayList<>();
        materials.get().listElements().forEach(materialList::add);
        materialList.sort((a, b) -> ItemData.holderId(a).compareTo(ItemData.holderId(b)));
        List<Holder<TrimPattern>> patternList = new ArrayList<>();
        patterns.get().listElements().forEach(patternList::add);
        patternList.sort((a, b) -> ItemData.holderId(a).compareTo(ItemData.holderId(b)));
        Item[] pieces = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
        for (Holder<TrimPattern> pattern : patternList) {
            for (Holder<TrimMaterial> material : materialList) {
                for (Item piece : pieces) {
                    ItemStack stack = new ItemStack(piece);
                    stack.set(DataComponents.TRIM, new ArmorTrim(material, pattern));
                    out.accept(stack);
                }
            }
        }
    }

    // ---------------------------------------------------------------- Update Aquatic / Village & Pillage

    private static final String[] AQUATIC = {
            "blue_ice", "birch_button", "spruce_button", "jungle_button", "acacia_button", "dark_oak_button",
            "birch_pressure_plate", "spruce_pressure_plate", "jungle_pressure_plate", "acacia_pressure_plate", "dark_oak_pressure_plate",
            "birch_trapdoor", "spruce_trapdoor", "jungle_trapdoor", "acacia_trapdoor", "dark_oak_trapdoor",
            "carved_pumpkin", "conduit",
            "tube_coral", "brain_coral", "bubble_coral", "fire_coral", "horn_coral",
            "dead_tube_coral", "dead_brain_coral", "dead_bubble_coral", "dead_fire_coral", "dead_horn_coral",
            "tube_coral_block", "brain_coral_block", "bubble_coral_block", "fire_coral_block", "horn_coral_block",
            "dead_tube_coral_block", "dead_brain_coral_block", "dead_bubble_coral_block", "dead_fire_coral_block", "dead_horn_coral_block",
            "tube_coral_fan", "brain_coral_fan", "bubble_coral_fan", "fire_coral_fan", "horn_coral_fan",
            "dead_tube_coral_fan", "dead_brain_coral_fan", "dead_bubble_coral_fan", "dead_fire_coral_fan", "dead_horn_coral_fan",
            "dried_kelp_block", "kelp", "dried_kelp",
            "prismarine_stairs", "prismarine_slab", "dark_prismarine_stairs", "dark_prismarine_slab", "prismarine_brick_stairs", "prismarine_brick_slab",
            "seagrass", "sea_pickle", "purple_shulker_box",
            "stripped_oak_log", "stripped_spruce_log", "stripped_birch_log", "stripped_jungle_log", "stripped_acacia_log", "stripped_dark_oak_log",
            "stripped_oak_wood", "stripped_spruce_wood", "stripped_birch_wood", "stripped_jungle_wood", "stripped_acacia_wood", "stripped_dark_oak_wood",
            "oak_wood", "spruce_wood", "birch_wood", "jungle_wood", "acacia_wood", "dark_oak_wood",
            "turtle_egg",
            "potion|{\"minecraft:potion_contents\":{potion:\"minecraft:long_slow_falling\"}}",
            "potion|{\"minecraft:potion_contents\":{potion:\"minecraft:long_turtle_master\"}}",
            "tipped_arrow|{\"minecraft:potion_contents\":{potion:\"minecraft:long_slow_falling\"}}",
            "tipped_arrow|{\"minecraft:potion_contents\":{potion:\"minecraft:long_turtle_master\"}}",
            "cod_bucket", "salmon_bucket", "pufferfish_bucket", "tropical_fish_bucket", "heart_of_the_sea",
            "brown_mushroom_block", "red_mushroom_block", "mushroom_stem", "nautilus_shell", "petrified_oak_slab", "phantom_membrane",
            "turtle_scute",
            "smooth_stone", "smooth_quartz", "smooth_sandstone", "smooth_red_sandstone", "smooth_stone_slab",
            "drowned_spawn_egg", "phantom_spawn_egg", "dolphin_spawn_egg", "turtle_spawn_egg", "cod_spawn_egg", "salmon_spawn_egg",
            "pufferfish_spawn_egg", "tropical_fish_spawn_egg",
            "trident", "turtle_helmet",
            "enchanted_book|{\"minecraft:stored_enchantments\":{\"minecraft:channeling\":1}}",
            "enchanted_book|{\"minecraft:stored_enchantments\":{\"minecraft:impaling\":5}}",
            "enchanted_book|{\"minecraft:stored_enchantments\":{\"minecraft:loyalty\":3}}",
            "enchanted_book|{\"minecraft:stored_enchantments\":{\"minecraft:riptide\":3}}",
    };

    private static final String[] VILLAGE_AND_PILLAGE = {
            "bamboo", "barrel", "bell", "blast_furnace", "campfire", "cartography_table", "fletching_table",
            "cornflower", "lily_of_the_valley", "wither_rose", "grindstone", "jigsaw", "lantern", "lectern", "loom", "scaffolding",
            "spruce_sign", "birch_sign", "jungle_sign", "acacia_sign", "dark_oak_sign",
            "andesite_slab", "polished_andesite_slab", "diorite_slab", "polished_diorite_slab", "granite_slab", "polished_granite_slab",
            "mossy_stone_brick_slab", "mossy_cobblestone_slab", "smooth_sandstone_slab", "smooth_red_sandstone_slab", "smooth_quartz_slab",
            "red_nether_brick_slab", "end_stone_brick_slab",
            "andesite_stairs", "polished_andesite_stairs", "diorite_stairs", "polished_diorite_stairs", "granite_stairs", "polished_granite_stairs",
            "mossy_stone_brick_stairs", "mossy_cobblestone_stairs", "smooth_sandstone_stairs", "smooth_red_sandstone_stairs", "smooth_quartz_stairs",
            "red_nether_brick_stairs", "end_stone_brick_stairs",
            "smithing_table", "smoker", "sweet_berries",
            "brick_wall", "andesite_wall", "diorite_wall", "granite_wall", "prismarine_wall", "stone_brick_wall", "mossy_stone_brick_wall",
            "sandstone_wall", "red_sandstone_wall", "nether_brick_wall", "red_nether_brick_wall", "end_stone_brick_wall",
            // The original meant this to carry the globe pattern (left commented out there).
            "blue_banner|{\"minecraft:banner_patterns\":[{pattern:\"minecraft:globe\",color:\"lime\"}]}",
            "crossbow", "blue_dye", "brown_dye", "black_dye", "white_dye", "leather_horse_armor",
            "cat_spawn_egg", "fox_spawn_egg", "panda_spawn_egg", "pillager_spawn_egg", "ravager_spawn_egg",
            "trader_llama_spawn_egg", "wandering_trader_spawn_egg", "suspicious_stew",
    };

    static void aquatic(CreativeModeTab.ItemDisplayParameters params, SafeOutput out) {
        itemList(params, out, AQUATIC);
    }

    static void villageAndPillage(CreativeModeTab.ItemDisplayParameters params, SafeOutput out) {
        itemList(params, out, VILLAGE_AND_PILLAGE);
    }

    /** Entries are "id" or "id|{components}". Unknown ids are skipped. */
    private static void itemList(CreativeModeTab.ItemDisplayParameters params, SafeOutput out, String[] entries) {
        for (String entry : entries) {
            int bar = entry.indexOf('|');
            String id = bar < 0 ? entry : entry.substring(0, bar);
            String components = bar < 0 ? "{}" : entry.substring(bar + 1);
            out.accept(preset(params, id, components));
        }
    }

    // ---------------------------------------------------------------- presets

    static void presets(CreativeModeTab.ItemDisplayParameters params, SafeOutput out) {
        out.accept(name(preset(params, "netherite_sword", "{\"minecraft:unbreakable\":{},"
                + "\"minecraft:attribute_modifiers\":[{type:\"minecraft:attack_damage\",id:\"infinityitemeditor:preset_damage\",amount:1000.0d,operation:\"add_value\",slot:\"mainhand\"},"
                + "{type:\"minecraft:attack_speed\",id:\"infinityitemeditor:preset_speed\",amount:100.0d,operation:\"add_value\",slot:\"mainhand\"}]}"), "&cSword of Infinity"));
        out.accept(name(preset(params, "netherite_pickaxe", "{\"minecraft:unbreakable\":{},"
                + "\"minecraft:tool\":{rules:[{blocks:\"#minecraft:mineable/pickaxe\",speed:200.0f,correct_for_drops:true},"
                + "{blocks:\"#minecraft:mineable/shovel\",speed:200.0f,correct_for_drops:true},{blocks:\"#minecraft:mineable/axe\",speed:200.0f,correct_for_drops:true}]}}"), "&bInstant Mining Pickaxe"));
        out.accept(name(preset(params, "diamond_chestplate", "{\"minecraft:glider\":{},\"minecraft:unbreakable\":{}}"), "&eGlider Chestplate"));
        out.accept(name(preset(params, "elytra", "{\"minecraft:unbreakable\":{}}"), "&dUnbreakable Elytra"));
        out.accept(name(preset(params, "diamond", "{\"minecraft:food\":{nutrition:6,saturation:10.0f,can_always_eat:true},\"minecraft:consumable\":{}}"), "&bEdible Diamond"));
        out.accept(name(preset(params, "glass", "{\"minecraft:equippable\":{slot:\"head\"}}"), "&fGlass Helmet"));
        out.accept(name(preset(params, "stick", "{\"minecraft:enchantment_glint_override\":true}"), "&6Shiny Stick"));
        out.accept(name(preset(params, "totem_of_undying", "{\"minecraft:max_stack_size\":64}"), "&eStackable Totem"));
        out.accept(name(preset(params, "ender_pearl", "{\"minecraft:max_stack_size\":99,\"minecraft:use_cooldown\":{seconds:0.0001f}}"), "&5No-Cooldown Pearls"));
        out.accept(name(preset(params, "netherite_sword", "{\"minecraft:death_protection\":{}}"), "&6Totem Sword"));
        out.accept(name(preset(params, "firework_rocket", "{\"minecraft:fireworks\":{flight_duration:3b,explosions:[{shape:\"large_ball\",colors:[I;16711680,65280,255],has_trail:true,has_twinkle:true}]}}"), "&cBig Firework"));
        out.accept(preset(params, "debug_stick", "{}"));
        out.accept(preset(params, "knowledge_book", "{}"));
        out.accept(preset(params, "command_block", "{}"));
        out.accept(preset(params, "chain_command_block", "{}"));
        out.accept(preset(params, "repeating_command_block", "{}"));
        out.accept(preset(params, "command_block_minecart", "{}"));
        out.accept(preset(params, "structure_block", "{}"));
        out.accept(preset(params, "structure_void", "{}"));
        out.accept(preset(params, "jigsaw", "{}"));
        out.accept(preset(params, "barrier", "{}"));
        out.accept(preset(params, "spawner", "{}"));
        out.accept(preset(params, "dragon_egg", "{}"));
        out.accept(preset(params, "petrified_oak_slab", "{}"));
        // Every enchantment at its maximum level, on one book.
        params.holders().lookup(Registries.ENCHANTMENT).ifPresent(lookup -> {
            ItemEnchantments.Mutable all = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            lookup.listElements().forEach(e -> all.set(e, e.value().getMaxLevel()));
            ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
            book.set(DataComponents.STORED_ENCHANTMENTS, all.toImmutable());
            out.accept(name(book, "&dEvery Enchantment"));
            ItemEnchantments.Mutable max = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            lookup.listElements().forEach(e -> max.set(e, 255));
            ItemStack maxBook = new ItemStack(Items.ENCHANTED_BOOK);
            maxBook.set(DataComponents.STORED_ENCHANTMENTS, max.toImmutable());
            out.accept(name(maxBook, "&cEvery Enchantment 255"));
        });
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            out.accept(infinityitemeditor.collection.Heads.playerHead(mc.player.getGameProfile().name()));
        }
    }

    /** An item from its id and an SNBT compound of components. Empty if either is invalid. */
    static ItemStack preset(CreativeModeTab.ItemDisplayParameters params, String id, String components) {
        return presetFull(params, "minecraft:" + id, components);
    }

    /** As {@link #preset}, with a namespaced id. */
    static ItemStack presetFull(CreativeModeTab.ItemDisplayParameters params, String id, String components) {
        String snbt = "{id:\"" + id + "\",count:1,components:" + components + "}";
        try {
            var tag = ItemData.parseSnbt(snbt).result();
            if (tag.isEmpty()) return ItemStack.EMPTY;
            var ops = params.holders().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
            return ItemStack.CODEC.parse(ops, tag.get()).flatMap(ItemStack::validateStrict)
                    .resultOrPartial(err -> InfinityItemEditor.LOGGER.debug("Preset {} is invalid: {}", id, err))
                    .orElse(ItemStack.EMPTY);
        } catch (RuntimeException e) {
            return ItemStack.EMPTY;
        }
    }

    static ItemStack name(ItemStack stack, String legacyName) {
        if (!stack.isEmpty()) {
            stack.set(DataComponents.CUSTOM_NAME, Component.empty().withStyle(s -> s.withItalic(false)).append(infinityitemeditor.core.TextFormat.parse(legacyName)));
        }
        return stack;
    }

    @SuppressWarnings("unused")
    private static String enchantmentId(Holder<Enchantment> holder) {
        return ItemData.holderId(holder);
    }
}
