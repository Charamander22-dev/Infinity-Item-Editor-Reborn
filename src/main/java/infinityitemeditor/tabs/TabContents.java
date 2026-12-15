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
                        item = state.getFluidState().getType().getBucket();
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
        boolean multiple = Config.get().nearbyBlocksTabMultipleStacks;
        counts.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .forEach(e -> {
                    ItemStack base = new ItemStack(e.getKey());
                    int max = Math.max(1, base.getMaxStackSize());
                    int total = e.getValue();
                    out.accept(base, Math.min(total, max));
                    if (!multiple) return;
                    // Further full or partial stacks; each needs a marker to differ from the first.
                    int n = 1;
                    for (int left = total - max; left > 0 && n < 64; left -= max, n++) {
                        ItemStack extra = new ItemStack(e.getKey());
                        CompoundTag marker = new CompoundTag();
                        marker.putInt("infinityitemeditor_stack", n);
                        extra.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(marker));
                        out.accept(extra, Math.min(left, max));
                    }
                });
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
        BlockState state = be.getBlockState();
        Item item = state.getBlock().asItem();
        if (item == Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        stack.applyComponents(be.collectComponents());
        CompoundTag tag = be.saveCustomOnly(registries);
        if (!tag.isEmpty()) {
            stack.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(be.getType(), tag));
        }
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
        String snbt = "{id:\"minecraft:" + id + "\",count:1,components:" + components + "}";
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
