package infinityitemeditor.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import infinityitemeditor.config.Config;
import infinityitemeditor.core.ItemActions;
import infinityitemeditor.core.ItemData;
import infinityitemeditor.core.TextFormat;
import infinityitemeditor.collection.SavedItems;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.FormatPalette;
import infinityitemeditor.gui.widget.GlowPalette;
import infinityitemeditor.gui.widget.NumberSlider;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.gui.widget.StyledCycle;
import infinityitemeditor.gui.widget.StyledToggle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** The main editor: name, ID, count, damage and the doors to every other editor. */
public class MainScreen extends ItemEditScreen {
    private static final String[] LEFT_TABS = {"gui.main.nbt", "gui.main.tooltip", "gui.main.tools"};
    private static final String[] RIGHT_TABS = {"gui.main.display", "gui.main.data", "gui.main.other"};

    private EditBox nameField;
    private int glowPaletteX = -1, glowPaletteY;
    private EditBox idField;
    private String idText;
    private boolean focusIdAfterInit;

    public MainScreen(@Nullable Screen parent, EditSession session) {
        super(Component.translatable("gui.main"), parent, session);
    }

    public static MainScreen forHand(@Nullable Screen parent) {
        return new MainScreen(parent, EditSession.forHand());
    }

    /** An editor entry; {@code applies} says whether the item normally uses that editor. */
    private record Entry(String key, Supplier<Screen> opener, java.util.function.Predicate<ItemStack> applies) {
        Entry(String key, Supplier<Screen> opener) {
            this(key, opener, s -> true);
        }
    }

    /** Where the live NBT / tooltip pane starts under the left column (0: no room). */
    private int paneTop;
    private int paneX, paneW;
    private @Nullable ItemStack nbtLinesFor;
    private List<net.minecraft.util.FormattedCharSequence> nbtLines = List.of();

    @Override
    protected void init() {
        Config config = Config.get();
        int colW = 104;
        int leftX = 6;
        int rightX = width - colW - 6;
        int cx = width / 2;

        // One-click UI theme switch (Vanilla / Spectrum / Modern) in the top bar.
        add(StyledButton.of(width - 96, 2, 90, 15,
                Component.literal("UI: ").append(StyleManager.get().name()), () -> {
                    StyleManager.next();
                    showOk(Component.translatable("gui.main.stylechanged", StyleManager.get().name()));
                    rebuildWidgets();
                }));

        // Tabs
        int tabW = (colW - 4) / 3;
        for (int i = 0; i < 3; i++) {
            int tab = i;
            add(StyledButton.of(leftX + i * (tabW + 2), 20, tabW, 16, Component.translatable(LEFT_TABS[i]), () -> {
                config.mainLeftTab = tab;
                config.save();
                rebuildWidgets();
            }).selected(config.mainLeftTab == i));
            add(StyledButton.of(rightX + i * (tabW + 2), 20, tabW, 16, Component.translatable(RIGHT_TABS[i]), () -> {
                config.mainRightTab = tab;
                config.save();
                rebuildWidgets();
            }).selected(config.mainRightTab == i));
        }
        boolean pane = config.mainLivePane && config.mainLeftTab != 2;
        int leftEnd = addColumn(leftX, colW, leftEntries(config.mainLeftTab), pane);
        addColumn(rightX, colW, rightEntries(config.mainRightTab), false);
        // The 1.16 NBT and Tooltip tabs showed the item's live NBT / tooltip in the column.
        paneX = leftX;
        paneW = colW;
        paneTop = pane && height - 30 - leftEnd >= 40 ? leftEnd + 2 : 0;

        // Center
        previewScale = 2;
        previewX = cx - 16;
        previewY = 22;
        int fieldW = Math.min(200, width - 2 * colW - 30);
        int fx = cx - fieldW / 2;
        int y = 66;
        glowPaletteX = -1;

        nameField = add(new EditBox(font, fx, y, fieldW - 22, 18, Component.translatable("gui.main.name")));
        add(StyledButton.of(fx + fieldW - 20, y - 1, 20, 20, Component.literal("✕"), () -> {
            nameField.setValue("");
            setComponent(DataComponents.CUSTOM_NAME, null);
        })).tooltip(Component.translatable("gui.main.resetname"));
        nameField.setMaxLength(1024);
        nameField.setHint(Component.translatable("gui.main.name.hint").withStyle(ChatFormatting.DARK_GRAY));
        ItemStack s = stack();
        Component customName = s.get(DataComponents.CUSTOM_NAME);
        nameField.setValue(customName != null ? TextFormat.toLegacy(customName) : "");
        nameField.setResponder(this::onNameChanged);
        y += 20;
        add(new FormatPalette(this, cx - 110, y));
        y += 14;

        idField = add(new EditBox(font, fx, y, fieldW, 18, Component.translatable("gui.main.id")));
        idField.setMaxLength(256);
        idField.setValue(idText != null ? idText : ItemData.itemId(s.getItem()));
        idField.setResponder(this::onIdChanged);
        updateIdColor();
        y += 24;

        nbtLinesFor = null;
        int maxCount = 99;
        // A typed field beside each slider, as the 1.16 NumberField + slider pair.
        int numW = 32;
        NumberSlider countSlider = add(NumberSlider.ofInt(fx + numW + 2, y, fieldW - numW - 2, 20, Component.translatable("gui.main.count"), 1, maxCount, s.getCount(), this::onCountChanged));
        numberField(fx, y, numW, s.getCount(), 1, maxCount, countSlider, this::onCountChanged);
        y += 24;

        Integer maxDamage = s.get(DataComponents.MAX_DAMAGE);
        if (maxDamage != null && maxDamage > 0) {
            int dmg = s.getOrDefault(DataComponents.DAMAGE, 0);
            NumberSlider damageSlider = add(NumberSlider.ofInt(fx + numW + 2, y, fieldW - 44 - numW - 2, 20, Component.translatable("gui.main.damage"), 0, maxDamage, dmg,
                    v -> setComponent(DataComponents.DAMAGE, v)));
            numberField(fx, y, numW, dmg, 0, maxDamage, damageSlider, v -> setComponent(DataComponents.DAMAGE, v));
            add(StyledButton.of(fx + fieldW - 40, y, 40, 20, Component.translatable("gui.main.maxdamage"), () -> open(new ComponentFormScreen(this, session, DataComponents.MAX_DAMAGE))));
        } else {
            add(StyledButton.of(fx, y, fieldW, 20, Component.translatable("gui.main.makedamageable"), this::makeDamageable));
        }
        y += 24;

        add(new StyledToggle(fx, y, fieldW / 2 - 2, 20, Component.translatable("flag.unbreakable"), s.has(DataComponents.UNBREAKABLE),
                v -> setComponent(DataComponents.UNBREAKABLE, v ? Unit.INSTANCE : null)));
        Boolean glint = s.getComponentsPatch().split().added().get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
        add(new StyledCycle<>(fx + fieldW / 2 + 2, y, fieldW / 2 - 2, 20, Component.translatable("gui.main.glint"),
                Arrays.asList(null, Boolean.TRUE, Boolean.FALSE), glint,
                v -> v == null ? Component.translatable("gui.main.default") : (v ? Component.translatable("gui.toggle.on") : Component.translatable("gui.toggle.off")),
                v -> setComponent(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, v)));
        y += 24;

        List<Rarity> rarities = new ArrayList<>(Arrays.asList(Rarity.values()));
        add(new StyledCycle<>(fx, y, fieldW, 20, Component.translatable("gui.main.rarity"), rarities, s.getOrDefault(DataComponents.RARITY, Rarity.COMMON),
                r -> Component.literal(r.getSerializedName()).withStyle(r.color()), r -> setComponent(DataComponents.RARITY, r)));
        y += 24;

        add(new StyledToggle(fx, y, fieldW / 2 - 2, 20, Component.translatable("gui.main.namelore"), TooltipFlagsScreen.isNameLoreOnly(s), v -> {
            apply(ItemStack.validateStrict(TooltipFlagsScreen.withNameLoreOnly(stack(), v)));
            rebuildWidgets();
        })).tooltip(Component.translatable("gui.main.namelore.tooltip"));
        add(StyledButton.of(fx + fieldW / 2 + 2, y, fieldW / 2 - 2, 20, Component.translatable("gui.main.hidelines"), () -> open(new TooltipFlagsScreen(this, session))))
                .tooltip(Component.translatable("gui.main.hidelines.tooltip"));

        // A spawn egg: the Glow Color strip, as on the Spawn Egg screen (when there is room above the footer).
        if (s.getItem() instanceof net.minecraft.world.item.SpawnEggItem && y + 24 + 10 + 12 <= height - 28) {
            glowPaletteX = cx - GlowPalette.width() / 2;
            glowPaletteY = y + 34;
            add(new GlowPalette(glowPaletteX, glowPaletteY, () -> GlowPalette.teamOf(stack()), team -> {
                apply(GlowPalette.withTeam(stack(), team));
            }));
        }

        addFooter();

        if (focusIdAfterInit) {
            focusIdAfterInit = false;
            setFocused(idField);
            idField.moveCursorToEnd(false);
        }
    }

    /** A typed number field linked to a slider: typing moves the slider, the slider fills the field. */
    private void numberField(int x, int y, int w, int value, int min, int max, NumberSlider slider, java.util.function.IntConsumer onChange) {
        EditBox box = add(new EditBox(font, x, y + 1, w, 18, Component.empty()));
        box.setMaxLength(6);
        box.setValue(Integer.toString(value));
        box.setResponder(v -> {
            boolean ok = v.matches("[0-9]{1,6}");
            int n = ok ? Integer.parseInt(v) : 0;
            ok = ok && n >= min && n <= max;
            box.setTextColor(ok ? 0xFFE0E0E0 : 0xFFFF5555);
            if (ok && n != (int) slider.getNumber()) {
                slider.setNumber(n);
                onChange.accept(n);
            }
        });
        slider.setOnChange(v -> {
            int n = (int) Math.round(v);
            onChange.accept(n);
            if (!box.isFocused()) box.setValue(Integer.toString(n));
        });
    }

    /** Adds a column of entry buttons; returns the y below the last one. */
    private int addColumn(int x, int w, List<Entry> entries, boolean compact) {
        int y = 40;
        ItemStack s = stack();
        boolean hide = Config.get().hideInapplicableEditors;
        List<Entry> shown = new ArrayList<>();
        for (Entry entry : entries) {
            if (!hide || entry.applies().test(s)) shown.add(entry);
        }
        // Squeeze the buttons when the window is short, so no entry is ever hidden. With a
        // pane below, the buttons stay 16 high so the pane gets the rest.
        int step = shown.isEmpty() ? 20 : Math.max(12, Math.min(compact ? 18 : 20, (height - 28 - y) / shown.size()));
        int h = step - 2;
        for (Entry entry : shown) {
            boolean applies = entry.applies().test(s);
            StyledButton button = add(StyledButton.of(x, y, w, h, Component.translatable(entry.key()), () -> {
                Screen screen = entry.opener().get();
                if (screen != null) open(screen);
            })).dimmed(!applies);
            if (!applies) button.tooltip(Component.translatable("gui.main.notapplicable"));
            y += step;
        }
        return y;
    }

    /** Every editor this screen opens, by key, without the entries that act at once (copy, paste, give...). */
    public java.util.Map<String, Supplier<Screen>> editors() {
        java.util.Set<String> skip = java.util.Set.of("gui.main.style", "gui.main.savecollection", "gui.main.copysnbt",
                "gui.main.pastesnbt", "gui.main.copygive", "gui.main.give");
        java.util.Map<String, Supplier<Screen>> out = new java.util.LinkedHashMap<>();
        for (int tab = 0; tab < 3; tab++) {
            for (Entry e : leftEntries(tab)) if (!skip.contains(e.key())) out.putIfAbsent(e.key(), e.opener());
            for (Entry e : rightEntries(tab)) if (!skip.contains(e.key())) out.putIfAbsent(e.key(), e.opener());
        }
        return out;
    }

    private static java.util.function.Predicate<ItemStack> has(DataComponentType<?> type) {
        return s -> s.has(type);
    }

    private static java.util.function.Predicate<ItemStack> is(net.minecraft.world.item.Item... items) {
        return s -> {
            for (net.minecraft.world.item.Item item : items) if (s.is(item)) return true;
            return false;
        };
    }

    private Supplier<Screen> component(DataComponentType<?> type) {
        return () -> new ComponentFormScreen(this, session, type);
    }

    private List<Entry> leftEntries(int tab) {
        List<Entry> list = new ArrayList<>();
        switch (tab) {
            case 0 -> {
                list.add(new Entry("gui.abilities", () -> new AbilitiesScreen(this, session)));
                list.add(new Entry("gui.components", () -> new ComponentBrowserScreen(this, session)));
                list.add(new Entry("gui.nbt", () -> new NbtTreeScreen(this, session)));
                list.add(new Entry("gui.nbtwindows", () -> new NbtWindowsScreen(this, session)));
                list.add(new Entry("gui.rawnbt", () -> new RawNbtScreen(this, session)));
                list.add(new Entry("gui.jsoneditor", () -> new JsonEditorScreen(this, session)));
                list.add(new Entry("gui.iteminspector", () -> new ItemInspectorScreen(this, session)));
                list.add(new Entry("gui.customdata", component(DataComponents.CUSTOM_DATA)));
            }
            case 1 -> {
                list.add(new Entry("gui.loreeditor", () -> new LoreEditorScreen(this, session)));
                list.add(new Entry("gui.itemflag", () -> new TooltipFlagsScreen(this, session)));
                list.add(new Entry("gui.color", () -> new ColorScreen(this, session)));
                list.add(new Entry("gui.texteditor", () -> new TextEditorScreen(this, session, DataComponents.CUSTOM_NAME)));
                list.add(new Entry("gui.itemname", () -> new TextEditorScreen(this, session, DataComponents.ITEM_NAME)));
                list.add(new Entry("gui.tooltipstyle", component(DataComponents.TOOLTIP_STYLE)));
            }
            default -> {
                list.add(new Entry("gui.main.style", () -> {
                    StyleManager.next();
                    showOk(Component.translatable("gui.main.stylechanged", StyleManager.get().name()));
                    return null;
                }));
                list.add(new Entry("gui.headcollection", () -> new HeadCollectionScreen(this)));
                list.add(new Entry("gui.itemspawner", () -> new ItemSpawnerScreen(this)));
                list.add(new Entry("gui.tagexplorer", () -> new TagExplorerScreen(this, stack())));
                list.add(new Entry("gui.externalnbt", () -> new ExternalNbtScreen(this, session)));
                list.add(new Entry("gui.player", () -> new PlayerScreen(this)));
                list.add(new Entry("gui.playerattributes", () -> new PlayerAttributesScreen(this)));
                list.add(new Entry("gui.main.savecollection", () -> {
                    SavedItems.add(stack());
                    showOk(Component.translatable("gui.main.savedcollection"));
                    return null;
                }));
                list.add(new Entry("gui.main.copysnbt", () -> {
                    copySnbt();
                    return null;
                }));
                list.add(new Entry("gui.main.pastesnbt", () -> {
                    pasteSnbt();
                    return null;
                }));
                list.add(new Entry("gui.main.copygive", () -> {
                    ItemActions.copyGiveCommand(stack());
                    showOk(Component.translatable("gui.main.copied"));
                    return null;
                }));
                list.add(new Entry("gui.main.give", () -> {
                    ItemActions.give(stack());
                    return null;
                }));
                list.add(new Entry("gui.allwidgets", () -> new AllWidgetsScreen(this)));
            }
        }
        return list;
    }

    private List<Entry> rightEntries(int tab) {
        List<Entry> list = new ArrayList<>();
        switch (tab) {
            case 0 -> {
                list.add(new Entry("gui.enchantment", () -> new EnchantmentScreen(this, session, false)));
                list.add(new Entry("gui.storedenchants", () -> new EnchantmentScreen(this, session, true), has(DataComponents.STORED_ENCHANTMENTS)));
                list.add(new Entry("gui.trim", () -> new TrimScreen(this, session),
                        s -> s.has(DataComponents.TRIM) || s.is(net.minecraft.tags.ItemTags.TRIMMABLE_ARMOR)));
                list.add(new Entry("gui.dyecolor", () -> new ColorScreen(this, session),
                        s -> s.has(DataComponents.DYED_COLOR) || s.is(net.minecraft.tags.ItemTags.CAULDRON_CAN_REMOVE_DYE)));
                // The 1.16 map color: tints the filled map's drawing (see ColorScreen.Target.MAP).
                list.add(new Entry("gui.mapcolor", () -> new ColorScreen(this, session), is(net.minecraft.world.item.Items.FILLED_MAP)));
                list.add(new Entry("gui.itemmodel", component(DataComponents.ITEM_MODEL)));
                list.add(new Entry("gui.banner", () -> new BannerScreen(this, session),
                        s -> s.has(DataComponents.BANNER_PATTERNS) || s.getItem() instanceof net.minecraft.world.item.BannerItem || s.is(net.minecraft.world.item.Items.SHIELD)));
                list.add(new Entry("gui.fireworks", () -> new FireworkScreen(this, session),
                        s -> s.has(DataComponents.FIREWORKS) || s.is(net.minecraft.world.item.Items.FIREWORK_ROCKET)));
                list.add(new Entry("gui.firework_explosion", () -> new FireworkScreen(this, session),
                        s -> s.has(DataComponents.FIREWORK_EXPLOSION) || s.is(net.minecraft.world.item.Items.FIREWORK_STAR)));
                list.add(new Entry("gui.mapdecorations", component(DataComponents.MAP_DECORATIONS),
                        s -> s.has(DataComponents.MAP_DECORATIONS) || s.is(net.minecraft.world.item.Items.FILLED_MAP)));
                list.add(new Entry("gui.potdecorations", component(DataComponents.POT_DECORATIONS),
                        s -> s.has(DataComponents.POT_DECORATIONS) || s.is(net.minecraft.world.item.Items.DECORATED_POT)));
                list.add(new Entry("gui.signtext", component(DataComponents.SIGN_TEXT_FRONT),
                        s -> s.has(DataComponents.SIGN_TEXT_FRONT) || s.is(net.minecraft.tags.ItemTags.SIGNS) || s.is(net.minecraft.tags.ItemTags.HANGING_SIGNS)));
            }
            case 1 -> {
                list.add(new Entry("gui.abilities", () -> new AbilitiesScreen(this, session)));
                list.add(new Entry("gui.attributewheel", () -> new AttributeScreen(this, session)));
                list.add(new Entry("gui.potion", () -> new EffectScreen(this, session, false),
                        s -> s.has(DataComponents.POTION_CONTENTS) || s.has(DataComponents.CONSUMABLE)));
                list.add(new Entry("gui.entityeffects", () -> EffectScreen.forEntity(this, session), has(DataComponents.ENTITY_DATA)));
                list.add(new Entry("gui.stew", () -> new EffectScreen(this, session, true), has(DataComponents.SUSPICIOUS_STEW_EFFECTS)));
                list.add(new Entry("gui.canplaceon", () -> new BlockPredicateScreen(this, session, true),
                        s -> s.getItem() instanceof net.minecraft.world.item.BlockItem || s.has(DataComponents.CAN_PLACE_ON)));
                list.add(new Entry("gui.candestroy", () -> new BlockPredicateScreen(this, session, false)));
                list.add(new Entry("gui.book", () -> new BookScreen(this, session),
                        s -> s.has(DataComponents.WRITTEN_BOOK_CONTENT) || s.has(DataComponents.WRITABLE_BOOK_CONTENT)));
                list.add(new Entry("gui.head", () -> new HeadScreen(this, session), s -> s.has(DataComponents.PROFILE) || s.is(net.minecraft.world.item.Items.PLAYER_HEAD)));
                list.add(new Entry("gui.food", component(DataComponents.FOOD), has(DataComponents.FOOD)));
                list.add(new Entry("gui.consumable", component(DataComponents.CONSUMABLE), has(DataComponents.CONSUMABLE)));
                list.add(new Entry("gui.goathorn", component(DataComponents.INSTRUMENT),
                        s -> s.has(DataComponents.INSTRUMENT) || s.is(net.minecraft.world.item.Items.GOAT_HORN)));
                list.add(new Entry("gui.jukebox", component(DataComponents.JUKEBOX_PLAYABLE), has(DataComponents.JUKEBOX_PLAYABLE)));
                list.add(new Entry("gui.noteblocksound", component(DataComponents.NOTE_BLOCK_SOUND),
                        s -> s.has(DataComponents.NOTE_BLOCK_SOUND) || s.is(net.minecraft.world.item.Items.PLAYER_HEAD)));
                list.add(new Entry("gui.recipes", component(DataComponents.RECIPES),
                        s -> s.has(DataComponents.RECIPES) || s.is(net.minecraft.world.item.Items.KNOWLEDGE_BOOK)));
            }
            default -> {
                java.util.function.Predicate<ItemStack> entity = s -> s.has(DataComponents.ENTITY_DATA)
                        || s.getItem() instanceof net.minecraft.world.item.SpawnEggItem;
                list.add(new Entry("gui.entity", () -> new EntityScreen(this, session), entity));
                list.add(new Entry("gui.variants", () -> new VariantScreen(this, session),
                        entity.or(s -> s.getItem() instanceof net.minecraft.world.item.MobBucketItem)
                                .or(is(net.minecraft.world.item.Items.PAINTING))));
                list.add(new Entry("gui.armorstandeditor", () -> new ArmorStandScreen(this, session), is(net.minecraft.world.item.Items.ARMOR_STAND)));
                list.add(new Entry("gui.armorstandequipment", () -> new ArmorStandEquipScreen(this, session), entity.or(is(net.minecraft.world.item.Items.ARMOR_STAND))));
                list.add(new Entry("gui.container", () -> new ContainerScreen(this, session), has(DataComponents.CONTAINER)));
                list.add(new Entry("gui.bundle", () -> new BundleScreen(this, session), has(DataComponents.BUNDLE_CONTENTS)));
                list.add(new Entry("gui.genericblock", () -> new GenericBlockScreen(this, session), s -> s.getItem() instanceof net.minecraft.world.item.BlockItem));
                list.add(new Entry("gui.entitydata", component(DataComponents.ENTITY_DATA), entity));
                list.add(new Entry("gui.equippable", component(DataComponents.EQUIPPABLE), has(DataComponents.EQUIPPABLE)));
                list.add(new Entry("gui.tool", component(DataComponents.TOOL), has(DataComponents.TOOL)));
                list.add(new Entry("gui.weapon", component(DataComponents.WEAPON), has(DataComponents.WEAPON)));
                list.add(new Entry("gui.maxstack", component(DataComponents.MAX_STACK_SIZE)));
                list.add(new Entry("gui.lock", component(DataComponents.LOCK)));
                list.add(new Entry("gui.sulfurcube", () -> new SulfurCubeScreen(this, session)));
                list.add(new Entry("gui.mannequin", () -> new MannequinScreen(this, session)));
                list.add(new Entry("gui.projectiles", component(DataComponents.CHARGED_PROJECTILES),
                        s -> s.has(DataComponents.CHARGED_PROJECTILES) || s.is(net.minecraft.world.item.Items.CROSSBOW)));
                list.add(new Entry("gui.bees", component(DataComponents.BEES),
                        s -> s.has(DataComponents.BEES) || is(net.minecraft.world.item.Items.BEEHIVE, net.minecraft.world.item.Items.BEE_NEST).test(s)));
                list.add(new Entry("gui.lodestone", component(DataComponents.LODESTONE_TRACKER),
                        s -> s.has(DataComponents.LODESTONE_TRACKER) || s.is(net.minecraft.world.item.Items.COMPASS)));
                list.add(new Entry("gui.commandblock", () -> new CommandBlockScreen(this, session),
                        is(net.minecraft.world.item.Items.COMMAND_BLOCK, net.minecraft.world.item.Items.CHAIN_COMMAND_BLOCK,
                                net.minecraft.world.item.Items.REPEATING_COMMAND_BLOCK, net.minecraft.world.item.Items.COMMAND_BLOCK_MINECART)));
            }
        }
        return list;
    }

    // ---------------------------------------------------------------- field handlers

    private void onNameChanged(String text) {
        if (text.isEmpty()) {
            setComponent(DataComponents.CUSTOM_NAME, null);
        } else {
            setComponent(DataComponents.CUSTOM_NAME, TextFormat.parse(text));
        }
    }

    private void onIdChanged(String text) {
        idText = text;
        Optional<Item> item = ItemData.itemById(text);
        if (item.isPresent() && item.get() != stack().getItem()) {
            if (apply(ItemData.withItem(stack(), item.get()))) {
                // Rebuild so count/damage widgets match the new item, then return to the ID box.
                focusIdAfterInit = true;
                rebuildWidgets();
                return;
            }
        }
        updateIdColor();
    }

    private void updateIdColor() {
        if (idField == null) return;
        boolean valid = ItemData.itemById(idField.getValue()).isPresent();
        idField.setTextColor(valid ? 0xFFE0E0E0 : 0xFFFF5555);
    }

    private void onCountChanged(int count) {
        ItemStack copy = stack().copy();
        if (count > copy.getMaxStackSize()) {
            if (copy.has(DataComponents.MAX_DAMAGE)) {
                showError("Damageable items cannot stack");
                return;
            }
            copy.set(DataComponents.MAX_STACK_SIZE, Math.min(99, count));
        }
        copy.setCount(count);
        apply(ItemStack.validateStrict(copy));
    }

    private void makeDamageable() {
        ItemStack copy = stack().copy();
        copy.setCount(1);
        copy.set(DataComponents.MAX_STACK_SIZE, 1);
        copy.set(DataComponents.MAX_DAMAGE, 100);
        copy.set(DataComponents.DAMAGE, 0);
        if (apply(ItemStack.validateStrict(copy))) {
            rebuildWidgets();
        }
    }

    private void copySnbt() {
        minecraft.keyboardHandler.setClipboard(ItemData.toSnbt(stack()));
        showOk(Component.translatable("gui.main.copied"));
    }

    private void pasteSnbt() {
        String clip = minecraft.keyboardHandler.getClipboard();
        if (clip == null || clip.isBlank()) {
            showError("Clipboard is empty");
            return;
        }
        String text = clip.trim();
        // A /give command (the 1.16 editor's paste), item SNBT, or a bare id[components] argument.
        boolean command = text.startsWith("/give ") || text.startsWith("give ") || !text.startsWith("{");
        if (apply(command ? ItemData.fromGiveCommand(text) : ItemData.fromSnbt(text))) {
            idText = null;
            rebuildWidgets();
            showOk(Component.translatable("gui.main.pasted"));
        }
    }

    @Override
    protected void onStackChanged() {
        updateIdColor();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean typing = getFocused() instanceof EditBox;
        if (!typing) {
            if (event.isCopy()) {
                copySnbt();
                return true;
            }
            if (event.isPaste()) {
                pasteSnbt();
                return true;
            }
            if (event.key() == InputConstants.KEY_T) {
                if (train == null) train = Train.random();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    // ---------------------------------------------------------------- the train

    /** If a new train should be sent each time the last one has left (off, as in the original). */
    private static final boolean AUTOMATIC_TRAINS = false;
    private @Nullable Train train;

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        if (idField != null) {
            g.text(font, Component.translatable("gui.main.id"), idField.getX(), idField.getY() - 9, StyleManager.get().mutedColor());
        }
        if (glowPaletteX >= 0) {
            g.text(font, Component.translatable("gui.entity.glowpalette"), glowPaletteX, glowPaletteY - 10, StyleManager.get().mutedColor());
        }
        if (nameField != null) {
            g.text(font, Component.translatable("gui.main.name"), nameField.getX(), nameField.getY() - 9, StyleManager.get().mutedColor());
        }
        if (paneTop > 0) {
            int paneH = height - 30 - paneTop;
            if (Config.get().mainLeftTab == 1) {
                drawTooltipPane(g, paneX, paneTop, paneW, paneH);
            } else {
                // Live NBT, in the NBT colors.
                StyleManager.get().panel(g, paneX, paneTop, paneW, paneH);
                if (nbtLinesFor != stack()) {
                    nbtLinesFor = stack();
                    nbtLines = new ArrayList<>();
                    for (String raw : ItemData.toPrettySnbt(ItemData.toTag(stack())).split("\n")) {
                        nbtLines.addAll(font.split(ItemData.highlightSnbt(raw), paneW - 6));
                    }
                }
                int ly = paneTop + 3;
                for (var line : nbtLines) {
                    if (ly + 9 > paneTop + paneH - 2) break;
                    g.text(font, line, paneX + 3, ly, 0xFFFFFFFF);
                    ly += 9;
                }
            }
        }
        if (train != null && !train.draw(g, width)) {
            train = AUTOMATIC_TRAINS ? Train.random() : null;
        }
    }
}
