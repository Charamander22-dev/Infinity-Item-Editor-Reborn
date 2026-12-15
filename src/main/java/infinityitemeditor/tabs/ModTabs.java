package infinityitemeditor.tabs;

import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.collection.Heads;
import infinityitemeditor.collection.SavedItems;
import infinityitemeditor.config.Config;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * The editor's creative tabs. Tabs whose contents depend on the world (nearby blocks, loaded
 * block entities...) are rebuilt each time they are opened, and they never assume a world
 * exists: other mods (JEI, REI, EMI) and the search index may build tabs before a world is
 * loaded or from another thread, and that is what crashed the old version.
 */
public final class ModTabs {
    /** Tabs to rebuild when selected, because their contents change while playing. */
    private static final List<CreativeModeTab> DYNAMIC = new ArrayList<>();

    private ModTabs() {
    }

    public static void register() {
        Config config = Config.get();
        if (config.presetsTabEnabled) {
            register("presets", "itemGroup.infinityitemeditor.presets", () -> new ItemStack(Items.COMMAND_BLOCK), false, TabContents::presets);
        }
        if (config.armorTrimsTabEnabled) {
            register("armor_trims", "itemGroup.infinityitemeditor.trims", () -> new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE), false, TabContents::trims);
        }
        if (config.updateTabsEnabled) {
            register("aquatic", "itemGroup.aquatic", () -> new ItemStack(Items.TRIDENT), false, TabContents::aquatic);
            register("villageandpillage", "itemGroup.villageandpillage", () -> new ItemStack(Items.CROSSBOW), false, TabContents::villageAndPillage);
        }
        if (config.hiddenItemsTabEnabled) {
            register("hidden", "itemGroup.unavailable", () -> new ItemStack(Items.BARRIER), true, TabContents::hidden);
        }
        if (config.savedItemsTabEnabled) {
            register("saved", "itemGroup.ItemCollections", () -> new ItemStack(Items.ENDER_CHEST), true,
                    (params, out) -> {
                        SavedItems.items().forEach(out::accept);
                        infinityitemeditor.collection.LegacyCollections.boxes().forEach(out::accept);
                    });
        }
        if (config.nearbyBlocksTabEnabled) {
            register("nearby_blocks", "itemGroup.nearbyblocks", () -> new ItemStack(Items.GRASS_BLOCK), true, TabContents::nearbyBlocks);
        }
        if (config.loadedBlockEntitiesTabEnabled) {
            register("loaded_block_entities", "itemGroup.tileentities",
                    () -> new ItemStack(infinityitemeditor.core.ItemData.itemById("minecraft:lime_shulker_box").orElse(Items.CHEST)), true, TabContents::loadedBlockEntities);
        }
        if (config.headTabsEnabled) {
            for (Heads.Category category : Heads.Category.values()) {
                register("heads_" + category.id.replace('-', '_'), "gui.headcollection.category." + category.id, category::icon, true,
                        (params, out) -> Heads.get(category).forEach(head -> out.accept(head.stack())));
            }
        }
    }

    private static void register(String id, String titleKey, Supplier<ItemStack> icon, boolean dynamic,
                                 BiConsumer<CreativeModeTab.ItemDisplayParameters, SafeOutput> contents) {
        CreativeModeTab.Builder builder = FabricCreativeModeTab.builder();
        // Tabs with a search bar get the vanilla search background, which has the text field.
        if (dynamic) builder.backgroundTexture(CreativeModeTab.createTextureLocation("item_search"));
        CreativeModeTab tab = builder
                .title(Component.translatable(titleKey))
                .icon(() -> {
                    try {
                        ItemStack stack = icon.get();
                        return stack.isEmpty() ? new ItemStack(Items.BARRIER) : stack;
                    } catch (RuntimeException e) {
                        return new ItemStack(Items.BARRIER);
                    }
                })
                .displayItems((params, output) -> {
                    SafeOutput safe = new SafeOutput(output, dynamic ? CreativeModeTab.TabVisibility.PARENT_TAB_ONLY : CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
                    try {
                        contents.accept(params, safe);
                    } catch (RuntimeException e) {
                        InfinityItemEditor.LOGGER.warn("Creative tab {} failed to build: {}", id, e.toString());
                    }
                })
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, id), tab);
        if (dynamic) DYNAMIC.add(tab);
    }

    public static boolean isDynamic(CreativeModeTab tab) {
        return DYNAMIC.contains(tab);
    }

    /** Tabs with their own search bar: the saved, nearby, block entity, hidden and head tabs. */
    public static boolean isSearchable(CreativeModeTab tab) {
        return tab != null && DYNAMIC.contains(tab);
    }

    /** Rebuilds a dynamic tab with the current world. Called when the tab is selected. */
    public static void rebuild(CreativeModeTab tab) {
        Minecraft mc = Minecraft.getInstance();
        if (!isDynamic(tab) || mc.level == null || mc.player == null) return;
        try {
            boolean op = mc.options.operatorItemsTab().get();
            tab.buildContents(new CreativeModeTab.ItemDisplayParameters(mc.level.enabledFeatures(), op, mc.level.registryAccess()));
        } catch (RuntimeException e) {
            InfinityItemEditor.LOGGER.warn("Could not refresh a creative tab: {}", e.toString());
        }
    }
}
