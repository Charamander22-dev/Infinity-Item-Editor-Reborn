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
    /** Tabs with their own search bar whose items also show in the vanilla search tab. */
    private static final java.util.Set<String> IN_VANILLA_SEARCH = java.util.Set.of(
            "hidden", "block_states", "unobtainable", "mob_variants", "sulfur_cubes", "banners", "fireworks", "void", "saved");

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
        if (config.bannersTabEnabled) {
            register("banners", "itemGroup.infinityitemeditor.banners",
                    () -> new ItemStack(infinityitemeditor.core.ItemData.itemById("minecraft:cyan_banner").orElse(Items.SHIELD)), true, TabContents::banners);
        }
        if (config.fireworksTabEnabled) {
            register("fireworks", "itemGroup.infinityitemeditor.fireworks", () -> new ItemStack(Items.FIREWORK_ROCKET), true, TabContents::fireworks);
        }
        if (config.voidTabEnabled) {
            register("void", "itemGroup.infinityitemeditor.void", () -> new ItemStack(Items.ENDER_EYE), true,
                    (params, out) -> infinityitemeditor.collection.VoidItems.items().forEach(out::accept));
        }
        if (config.updateTabsEnabled) {
            register("aquatic", "itemGroup.aquatic", () -> new ItemStack(Items.TRIDENT), false, TabContents::aquatic);
            register("villageandpillage", "itemGroup.villageandpillage", () -> new ItemStack(Items.CROSSBOW), false, TabContents::villageAndPillage);
        }
        if (config.hiddenItemsTabEnabled) {
            register("hidden", "itemGroup.unavailable", () -> new ItemStack(Items.BARRIER), true, TabContents::hidden);
            register("block_states", "itemGroup.infinityitemeditor.blockstates", () -> new ItemStack(Items.SCULK_SHRIEKER), true, TabContents::blockStates);
            register("unobtainable", "itemGroup.infinityitemeditor.unobtainable", () -> new ItemStack(Items.BEDROCK), true, TabContents::unobtainable);
        }
        if (config.savedItemsTabEnabled) {
            saved = register("saved", "itemGroup.ItemCollections", () -> new ItemStack(Items.ENDER_CHEST), true,
                    (params, out) -> {
                        SavedItems.items().forEach(out::accept);
                        infinityitemeditor.collection.LegacyCollections.boxes().forEach(out::accept);
                    });
        }
        if (config.nearbyBlocksTabEnabled) {
            register("nearby_blocks", "itemGroup.nearbyblocks", () -> new ItemStack(Items.GRASS_BLOCK), true, TabContents::nearbyBlocks);
        }
        if (config.variantsTabEnabled) {
            register("mob_variants", "itemGroup.infinityitemeditor.variants", () -> {
                ItemStack icon = new ItemStack(Items.AXOLOTL_BUCKET);
                icon.set(net.minecraft.core.component.DataComponents.AXOLOTL_VARIANT, net.minecraft.world.entity.animal.axolotl.Axolotl.Variant.BLUE);
                return icon;
            }, true, TabContents::variants);
        }
        if (config.sulfurCubesTabEnabled) {
            register("sulfur_cubes", "itemGroup.infinityitemeditor.sulfurcubes", () -> {
                ItemStack icon = new ItemStack(Items.SULFUR_CUBE_BUCKET);
                icon.set(net.minecraft.core.component.DataComponents.SULFUR_CUBE_CONTENT,
                        net.minecraft.world.item.component.SulfurCubeContent.ofNonEmpty(new ItemStack(Items.TNT)));
                return icon;
            }, true, TabContents::sulfurCubes);
        }
        if (config.nearbyPlayersTabEnabled) {
            nearbyPlayers = register("nearby_players", "itemGroup.infinityitemeditor.nearbyplayers", () -> new ItemStack(Items.PLAYER_HEAD), true,
                    TabContents::nearbyPlayers);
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

    private static @org.jspecify.annotations.Nullable CreativeModeTab saved;

    /** The Saved Items tab, or null when it is turned off in the config. */
    public static @org.jspecify.annotations.Nullable CreativeModeTab saved() {
        return saved;
    }

    /**
     * Saves the item to the Saved Items tab, or removes it when it is already saved, tells the
     * player which, and refreshes the tab if it is the one on screen.
     */
    public static void toggleSaved(ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        if (stack.isEmpty()) {
            if (mc.player != null) mc.player.sendOverlayMessage(Component.translatable("gui.saved.nothing"));
            return;
        }
        boolean removed = SavedItems.remove(stack);
        if (!removed) SavedItems.add(stack);
        if (mc.player != null) {
            mc.player.sendOverlayMessage(Component.translatable(removed ? "gui.saved.removed" : "gui.saved.added", stack.getHoverName()));
        }
        refreshSaved();
    }

    private static @org.jspecify.annotations.Nullable CreativeModeTab nearbyPlayers;

    /** Re-selects the Saved Items tab when it is open, so its contents match the file. */
    public static void refreshSaved() {
        refreshIfOpen(saved);
    }

    /** Re-selects the Nearby Players tab when it is open, after the server sent inventories. */
    public static void refreshNearbyPlayers() {
        refreshIfOpen(nearbyPlayers);
    }

    private static void refreshIfOpen(@org.jspecify.annotations.Nullable CreativeModeTab tab) {
        Minecraft mc = Minecraft.getInstance();
        if (tab != null && mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen creative
                && infinityitemeditor.mixin.CreativeModeInventoryScreenAccessor.infinityitemeditor$selectedTab() == tab) {
            ((infinityitemeditor.mixin.CreativeModeInventoryScreenAccessor) creative).infinityitemeditor$selectTab(tab);
        }
    }

    private static CreativeModeTab register(String id, String titleKey, Supplier<ItemStack> icon, boolean dynamic,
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
                    // World-bound tabs (nearby, loaded) and the huge head tabs stay out of the vanilla search.
                    boolean inSearch = !dynamic || IN_VANILLA_SEARCH.contains(id);
                    SafeOutput safe = new SafeOutput(output, inSearch ? CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS : CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
                    try {
                        contents.accept(params, safe);
                    } catch (RuntimeException e) {
                        InfinityItemEditor.LOGGER.warn("Creative tab {} failed to build: {}", id, e.toString());
                    }
                })
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, id), tab);
        if (dynamic) DYNAMIC.add(tab);
        return tab;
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
