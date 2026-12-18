package infinityitemeditor.gui.screen;

import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.ParentScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.ScrollList;
import infinityitemeditor.gui.widget.StyledCycle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A searchable list of every id of a registry (items, blocks, sounds, effects...), for filling a
 * text field in a form. The registry can be switched; items and blocks show their icon.
 */
public class IdPickerScreen extends ParentScreen {
    public record Source(String name, ResourceKey<? extends Registry<?>> key) {
    }

    public static final List<Source> SOURCES = List.of(
            new Source("item", Registries.ITEM),
            new Source("block", Registries.BLOCK),
            new Source("sound", Registries.SOUND_EVENT),
            new Source("effect", Registries.MOB_EFFECT),
            new Source("enchantment", Registries.ENCHANTMENT),
            new Source("attribute", Registries.ATTRIBUTE),
            new Source("entity", Registries.ENTITY_TYPE),
            new Source("particle", Registries.PARTICLE_TYPE),
            new Source("damage type", Registries.DAMAGE_TYPE),
            new Source("potion", Registries.POTION),
            new Source("trim pattern", Registries.TRIM_PATTERN),
            new Source("trim material", Registries.TRIM_MATERIAL),
            new Source("banner pattern", Registries.BANNER_PATTERN),
            new Source("instrument", Registries.INSTRUMENT),
            new Source("jukebox song", Registries.JUKEBOX_SONG),
            new Source("painting", Registries.PAINTING_VARIANT),
            new Source("block entity", Registries.BLOCK_ENTITY_TYPE),
            new Source("villager type", Registries.VILLAGER_TYPE),
            new Source("wolf variant", Registries.WOLF_VARIANT),
            new Source("wolf sound", Registries.WOLF_SOUND_VARIANT),
            new Source("cat variant", Registries.CAT_VARIANT),
            new Source("cat sound", Registries.CAT_SOUND_VARIANT),
            new Source("frog variant", Registries.FROG_VARIANT),
            new Source("pig variant", Registries.PIG_VARIANT),
            new Source("pig sound", Registries.PIG_SOUND_VARIANT),
            new Source("cow variant", Registries.COW_VARIANT),
            new Source("cow sound", Registries.COW_SOUND_VARIANT),
            new Source("chicken variant", Registries.CHICKEN_VARIANT),
            new Source("chicken sound", Registries.CHICKEN_SOUND_VARIANT),
            new Source("zombie nautilus variant", Registries.ZOMBIE_NAUTILUS_VARIANT),
            new Source("data component", Registries.DATA_COMPONENT_TYPE),
            new Source("loot table", Registries.LOOT_TABLE),
            new Source("dimension", Registries.DIMENSION),
            new Source("consume effect", Registries.CONSUME_EFFECT_TYPE),
            new Source("pottery pattern", Registries.DECORATED_POT_PATTERN),
            new Source("block transformer", Registries.BLOCK_TRANSFORMER),
            new Source("villager profession", Registries.VILLAGER_PROFESSION),
            new Source("map decoration", Registries.MAP_DECORATION_TYPE));

    /** The source with this name, or null. */
    public static @Nullable Source source(@Nullable String name) {
        if (name == null) return null;
        for (Source s : SOURCES) if (s.name().equals(name)) return s;
        return null;
    }

    /** Which registry a field most likely names, from its key (and its parent's key). */
    private static final Map<String, String> BY_KEY = Map.ofEntries(
            Map.entry("item", "item"), Map.entry("items", "item"), Map.entry("item_model", "item"), Map.entry("model", "item"),
            Map.entry("asset_id", "item"), Map.entry("tooltip_style", "item"), Map.entry("convert_into", "item"),
            Map.entry("block", "block"), Map.entry("blocks", "block"),
            Map.entry("sound", "sound"), Map.entry("sound_event", "sound"), Map.entry("equip_sound", "sound"), Map.entry("break_sound", "sound"),
            Map.entry("shearing_sound", "sound"), Map.entry("sound_id", "sound"),
            Map.entry("effect", "effect"), Map.entry("effects", "effect"), Map.entry("custom_effects", "effect"),
            Map.entry("enchantment", "enchantment"), Map.entry("enchantments", "enchantment"),
            Map.entry("attribute", "attribute"), Map.entry("attribute_modifiers", "attribute"), Map.entry("modifiers", "attribute"),
            Map.entry("entity", "entity"), Map.entry("entity_type", "entity"), Map.entry("allowed_entities", "entity"),
            Map.entry("particle", "particle"), Map.entry("damage_type", "damage type"), Map.entry("types", "damage type"),
            Map.entry("potion", "potion"), Map.entry("pattern", "banner pattern"), Map.entry("material", "trim material"),
            Map.entry("instrument", "instrument"), Map.entry("song", "jukebox song"), Map.entry("jukebox_playable", "jukebox song"),
            Map.entry("painting_variant", "painting"), Map.entry("villager_variant", "villager type"));

    /** The likely registry of a text field, or null when it does not look like an id field. */
    public static @Nullable Source guess(@Nullable String key, @Nullable String parentKey) {
        String name = null;
        if (key != null) name = BY_KEY.get(key);
        if (name == null && key != null && (key.equals("id") || key.equals("type")) && parentKey != null) name = BY_KEY.get(parentKey);
        if (name == null && key != null && key.endsWith("_sound")) name = "sound";
        if (name == null && (key == null || key.equals("id") || key.equals("type"))) name = "item";
        if (name == null) return null;
        for (Source s : SOURCES) if (s.name().equals(name)) return s;
        return null;
    }

    private Source source;
    private final String current;
    private final Consumer<String> onPick;
    private String search;
    private ScrollList<String> list;

    /** Also lists #tags (for fields that take an id, a list or a tag). */
    private final boolean withTags;

    public IdPickerScreen(@Nullable Screen parent, @Nullable Source source, String current, Consumer<String> onPick) {
        this(parent, source, current, false, onPick);
    }

    public IdPickerScreen(@Nullable Screen parent, @Nullable Source source, String current, boolean withTags, Consumer<String> onPick) {
        super(Component.translatable("gui.idpicker"), parent);
        this.source = source != null ? source : SOURCES.get(0);
        this.current = current;
        this.withTags = withTags;
        this.onPick = onPick;
        this.search = "";
    }

    /** Every id of a registry: the world's registries first (data-driven ones), else the built-in. */
    static List<String> ids(ResourceKey<? extends Registry<?>> key) {
        return ids(key, false);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static List<String> ids(ResourceKey<? extends Registry<?>> key, boolean withTags) {
        List<String> out = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        if (key == Registries.LOOT_TABLE) {
            // Loot tables live on the server; in singleplayer they can be listed.
            var server = mc.getSingleplayerServer();
            if (server != null) {
                server.reloadableRegistries().lookup().lookup(Registries.LOOT_TABLE)
                        .ifPresent(tables -> tables.listElementIds().forEach(k -> out.add(k.identifier().toString())));
            }
            out.sort(String::compareTo);
            return out;
        }
        if (key == Registries.DIMENSION) {
            if (mc.getConnection() != null) for (var level : mc.getConnection().levels()) out.add(level.identifier().toString());
            out.sort(String::compareTo);
            return out;
        }
        Registry<?> registry = null;
        if (mc.level != null) registry = (Registry<?>) mc.level.registryAccess().lookup((ResourceKey) key).orElse(null);
        if (registry == null) registry = BuiltInRegistries.REGISTRY.getValue(key.identifier());
        if (registry != null) {
            List<String> tags = new ArrayList<>();
            if (withTags) registry.getTags().forEach(named -> tags.add("#" + named.key().location()));
            tags.sort(String::compareTo);
            for (Identifier id : registry.keySet()) out.add(id.toString());
            out.sort(String::compareTo);
            out.addAll(0, tags);
        }
        return out;
    }

    @Override
    protected void init() {
        int w = Math.min(420, width - 20), left = width / 2 - w / 2;
        EditBox box = add(new EditBox(font, left, 24, w - 144, 18, Component.translatable("gui.wheel.search")));
        box.setHint(Component.translatable("gui.wheel.search").withStyle(ChatFormatting.DARK_GRAY));
        box.setValue(search);
        box.setResponder(v -> {
            search = v;
            refresh();
        });
        add(new StyledCycle<>(left + w - 140, 23, 140, 20, Component.empty(), SOURCES, source, s -> Component.literal(s.name()), s -> {
            source = s;
            refresh();
        }));
        list = add(new ScrollList<>(left, 50, w, height - 50 - 30, 18, (g, id, i, x, y, rw, h, hovered, mx, my) -> {
            if (id.equals(current)) g.fill(x, y, x + rw, y + h, 0x50FFFFFF);
            else if (hovered) g.fill(x, y, x + rw, y + h, 0x30FFFFFF);
            int tx = x + 3;
            if (source.key() == Registries.ITEM || source.key() == Registries.BLOCK) {
                Identifier itemId = id.startsWith("#") ? null : Identifier.tryParse(id);
                Item item = itemId != null ? BuiltInRegistries.ITEM.getValue(itemId) : null;
                if (item != null) g.item(new ItemStack(item), x + 1, y + 1);
                tx = x + 20;
            } else if (source.key() == Registries.ENTITY_TYPE && !id.startsWith("#")) {
                Identifier entityId = Identifier.tryParse(id);
                if (entityId != null) {
                    BuiltInRegistries.ENTITY_TYPE.getOptional(entityId).ifPresent(t -> g.item(MobPickerScreen.icon(t), x + 1, y + 1));
                }
                tx = x + 20;
            }
            g.text(font, GuiUtil.ellipsize(font, id, rw - (tx - x) - 2), tx, y + 5, 0xFFFFFFFF);
        }, (id, i, event, lx) -> {
            onPick.accept(id);
            onClose();
        }));
        refresh();
        backButton(width / 2 - 50, height - 24, 100);
        setInitialFocus(box);
    }

    private void refresh() {
        if (list == null) return;
        String q = search.toLowerCase(Locale.ROOT).trim();
        List<String> shown = new ArrayList<>();
        for (String id : ids(source.key(), withTags)) if (q.isEmpty() || id.contains(q)) shown.add(id);
        list.setEntries(shown);
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.text(font, Component.translatable("gui.idpicker.count", list.entries().size()), width / 2 - Math.min(420, width - 20) / 2, 44 - 2, StyleManager.get().mutedColor());
    }
}
