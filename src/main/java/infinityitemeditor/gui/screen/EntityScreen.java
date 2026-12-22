package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ItemData;
import infinityitemeditor.core.TextFormat;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.ContextMenu;
import infinityitemeditor.gui.widget.FormatPalette;
import infinityitemeditor.gui.widget.GlowPalette;
import infinityitemeditor.gui.widget.NumberSlider;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.gui.widget.StyledToggle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The mob a spawn egg (or any item with entity_data) spawns: its type, name, behaviour flags,
 * health, size, effects and equipment. Everything else of the entity is in the raw editor.
 */
public class EntityScreen extends ItemEditScreen {
    /** Boolean entity tags, as saved by the game. */
    private static final String[] FLAGS = {"NoAI", "Silent", "Invulnerable", "Glowing", "NoGravity", "PersistenceRequired",
            "CustomNameVisible", "LeftHanded", "CanPickUpLoot", "HasVisualFire", "IsBaby", "Tame"};

    /** Mobs that can be tamed. Most are tamed by having an Owner; horses also save Tame. */
    private static final java.util.Set<String> TAMEABLE = java.util.Set.of("minecraft:wolf", "minecraft:cat",
            "minecraft:parrot", "minecraft:horse", "minecraft:donkey", "minecraft:mule", "minecraft:llama",
            "minecraft:trader_llama", "minecraft:camel", "minecraft:skeleton_horse", "minecraft:zombie_horse",
            "minecraft:nautilus", "minecraft:zombie_nautilus");

    private boolean tameable() {
        return TAMEABLE.contains(ItemData.entityTypeId(type()));
    }

    private EditBox nameField;
    private EditBox ownerField;
    private int mobButtonX = -1, mobButtonY;
    private EntityType<?> shownType;
    private int ownerLabelX = -1, ownerLabelY;
    /** The online players matching the Owner field, while it has focus. */
    private ContextMenu ownerMenu;

    public EntityScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.entity"), parent, session);
    }

    private EntityType<?> type() {
        return ItemData.entityType(stack(), EntityTypes.PIG);
    }

    private CompoundTag data() {
        return ItemData.entityTag(stack());
    }

    private void write(EntityType<?> type, CompoundTag tag) {
        apply(ItemData.withEntityData(stack(), type, tag));
    }

    private void write(CompoundTag tag) {
        write(type(), tag);
    }

    // ---------------------------------------------------------------- attributes

    private static final String MAX_HEALTH = "minecraft:max_health";
    private static final String SCALE = "minecraft:scale";

    private double attribute(String id, double fallback) {
        ListTag list = data().getListOrEmpty("attributes");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag a = list.getCompoundOrEmpty(i);
            if (id.equals(a.getStringOr("id", ""))) return a.getDoubleOr("base", fallback);
        }
        return fallback;
    }

    private void setAttribute(String id, double base) {
        CompoundTag tag = data();
        ListTag list = tag.getListOrEmpty("attributes");
        ListTag out = new ListTag();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag a = list.getCompoundOrEmpty(i);
            if (!id.equals(a.getStringOr("id", ""))) out.add(a);
        }
        CompoundTag a = new CompoundTag();
        a.putString("id", id);
        a.putDouble("base", base);
        out.add(a);
        tag.put("attributes", out);
        write(tag);
    }

    // ---------------------------------------------------------------- widgets

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        int x = 50;
        int w = Math.min(300, width - 60);
        int y = 32;

        // The mob: a button showing it (egg icon and name) that opens the mob picker.
        mobButtonX = x;
        mobButtonY = y;
        shownType = type();
        add(StyledButton.of(x, y - 1, w - 84, 20, Component.literal("      " + type().getDescription().getString() + "  ▼"),
                () -> open(new MobPickerScreen(this, type(), t -> {
                    if (t == type()) return;
                    write(t, data());
                    // A spawn egg becomes that mob's egg, so its look matches what it spawns.
                    if (stack().getItem() instanceof SpawnEggItem && SpawnEggItem.byId(t).isPresent()) makeEgg();
                })))).tooltip(Component.translatable("gui.entity.pickmob", ItemData.entityTypeId(type())));
        add(StyledButton.of(x + w - 80, y - 1, 80, 20, Component.translatable("gui.entity.makeegg"), this::makeEgg))
                .tooltip(Component.translatable("gui.entity.makeegg.tooltip"));
        y += 30;

        nameField = add(new EditBox(font, x, y, w, 18, Component.translatable("gui.entity.name")));
        nameField.setMaxLength(1024);
        nameField.setHint(Component.translatable("gui.entity.name").withStyle(ChatFormatting.DARK_GRAY));
        Tag name = data().get("CustomName");
        if (name != null) {
            ComponentSerialization.CODEC.parse(ItemData.ops(), name).result().ifPresent(c -> nameField.setValue(TextFormat.toLegacy(c)));
        }
        nameField.setResponder(text -> {
            CompoundTag tag = data();
            if (text.isEmpty()) {
                tag.remove("CustomName");
            } else {
                var encoded = ComponentSerialization.CODEC.encodeStart(ItemData.ops(), TextFormat.parse(text));
                if (encoded.result().isEmpty()) return;
                tag.put("CustomName", encoded.result().get());
            }
            write(tag);
        });
        y += 20;
        add(new FormatPalette(this, x, y));
        y += 16;

        int cols = 3;
        int cw = (w - (cols - 1) * 4) / cols;
        CompoundTag tag = data();
        for (int i = 0; i < FLAGS.length; i++) {
            String flag = FLAGS[i];
            add(new StyledToggle(x + (i % cols) * (cw + 4), y + (i / cols) * 14, cw, 13, Component.literal(flag),
                    tag.getBooleanOr(flag, false) || flag.equals("Tame") && tameable() && tag.contains("Owner"), v -> {
                CompoundTag t = data();
                if (flag.equals("Tame") && tameable()) {
                    // Taming needs an owner: yourself unless one is already set.
                    if (!v) t.remove("Owner");
                    else if (!t.contains("Owner")) t.putIntArray("Owner", UUIDUtil.uuidToIntArray(minecraft.player.getUUID()));
                }
                if (v) t.putBoolean(flag, true);
                else t.remove(flag);
                if (flag.equals("IsBaby")) {
                    // Ageable mobs save babies as a negative age; zombies and piglins use IsBaby.
                    if (v) t.putInt("Age", -24000);
                    else t.remove("Age");
                }
                write(t);
                if (flag.equals("Tame")) rebuildWidgets();
            }));
        }
        y += ((FLAGS.length + cols - 1) / cols) * 14 + 1;

        // Glow Color, right under the Glowing toggle. A glowing mob takes the color of its team.
        y += 10; // the palette's label
        add(new GlowPalette(x, y, () -> GlowPalette.teamOf(stack()), team -> {
            apply(GlowPalette.withTeam(stack(), team));
            // Refreshes the Glowing toggle above.
            rebuildWidgets();
        }));
        y += 12;

        int third = (w - 8) / 3;
        add(new NumberSlider(x, y, third, 20, Component.translatable("gui.entity.health"), 0, 1024, tag.getFloatOr("Health", 20f), 1,
                v -> {
                    CompoundTag t = data();
                    t.putFloat("Health", (float) v);
                    write(t);
                }));
        add(new NumberSlider(x + third + 4, y, third, 20, Component.translatable("gui.entity.maxhealth"), 1, 1024, attribute(MAX_HEALTH, 20), 0,
                v -> setAttribute(MAX_HEALTH, v)));
        add(new NumberSlider(x + 2 * third + 8, y, third, 20, Component.translatable("gui.entity.scale"), 0.0625, 16, attribute(SCALE, 1), 2,
                v -> setAttribute(SCALE, v)));
        y += 22;

        add(StyledButton.of(x, y, third, 20, Component.translatable("gui.entity.effects"), () -> open(EffectScreen.forEntity(this, session))));
        add(StyledButton.of(x + third + 4, y, third, 20, Component.translatable(type() == EntityTypes.ARMOR_STAND ? "gui.armorstandequipment" : "gui.equipment"), () -> open(new ArmorStandEquipScreen(this, session))));
        add(StyledButton.of(x + 2 * third + 8, y, third, 20, Component.translatable("gui.entitydata"),
                () -> open(new ComponentFormScreen(this, session, DataComponents.ENTITY_DATA))));
        y += 22;
        add(StyledButton.of(x, y, third, 20, Component.translatable("gui.entity.clear"), () -> {
            write(new CompoundTag());
            rebuildWidgets();
        }));
        add(StyledButton.of(x + third + 4, y, third, 20, Component.literal("Summon Here"), this::summonHere))
                .tooltip(Component.literal("Run /summon " + ItemData.entityTypeId(type()) + " ~ ~ ~ with this entity's NBT"));
        add(StyledButton.of(x + 2 * third + 8, y, third, 20, Component.literal("Copy /summon"), this::copySummon))
                .tooltip(Component.literal("Copy /summon command to clipboard"));
        y += 22;

        // Owner UUID binder (pets, projectiles, vex, etc.)
        ownerLabelX = x;
        ownerLabelY = y + 4;
        int ownerLblW = font.width("Owner:") + 6;
        int setBtnW = 32;
        int meBtnW = 28;
        int clrBtnW = 18;
        int boxW = Math.max(60, w - ownerLblW - setBtnW - meBtnW - clrBtnW - 9);
        ownerField = add(new EditBox(font, x + ownerLblW, y, boxW, 16, Component.literal("Owner")));
        ownerField.setMaxLength(64);
        ownerField.setHint(Component.literal("Player name or UUID...").withStyle(ChatFormatting.DARK_GRAY));
        ownerField.setValue(currentOwnerDisplay(tag));
        int bx = x + ownerLblW + boxW + 3;
        add(StyledButton.of(bx, y - 1, setBtnW, 18, Component.literal("Set"), this::applyOwnerFromInput))
                .tooltip(Component.literal("Bind Owner UUID (online player name or UUID)"));
        add(StyledButton.of(bx + setBtnW + 3, y - 1, meBtnW, 18, Component.literal("Me"), this::bindOwnerToSelf))
                .tooltip(Component.literal("Bind Owner to your own UUID"));
        add(StyledButton.of(bx + setBtnW + meBtnW + 6, y - 1, clrBtnW, 18, Component.literal("x"), () -> {
            CompoundTag t = data();
            t.remove("Owner");
            if (tameable()) t.remove("Tame");
            write(t);
            rebuildWidgets();
            showOk(Component.literal("Cleared Owner"));
        })).tooltip(Component.literal("Remove Owner tag"));
        addFooter();
    }

    private String buildSummonCommand() {
        CompoundTag tag = data();
        String id = ItemData.entityTypeId(type());
        return tag.isEmpty() ? ("/summon " + id + " ~ ~ ~") : ("/summon " + id + " ~ ~ ~ " + tag);
    }

    private void summonHere() {
        if (minecraft == null || minecraft.getConnection() == null) {
            showError("Not connected to a world");
            return;
        }
        String cmd = buildSummonCommand();
        minecraft.getConnection().sendCommand(cmd.startsWith("/") ? cmd.substring(1) : cmd);
        showOk(Component.literal("Summoned " + type().getDescription().getString()));
    }

    private void copySummon() {
        if (minecraft == null) return;
        minecraft.keyboardHandler.setClipboard(buildSummonCommand());
        showOk(Component.literal("Copied /summon command!"));
    }

    private String currentOwnerDisplay(CompoundTag tag) {
        if (!(tag.get("Owner") instanceof IntArrayTag arr) || arr.getAsIntArray().length != 4) return "";
        UUID uuid = UUIDUtil.uuidFromIntArray(arr.getAsIntArray());
        if (minecraft != null && minecraft.getConnection() != null) {
            PlayerInfo info = minecraft.getConnection().getPlayerInfo(uuid);
            if (info != null && info.getProfile() != null && info.getProfile().name() != null) {
                return info.getProfile().name();
            }
        }
        return uuid.toString();
    }

    private void bindOwnerToSelf() {
        if (minecraft == null || minecraft.player == null) return;
        setOwnerUuid(minecraft.player.getUUID(), minecraft.player.getGameProfile().name());
    }

    private void applyOwnerFromInput() {
        if (ownerField == null) return;
        String input = ownerField.getValue().trim();
        if (input.isEmpty()) {
            CompoundTag t = data();
            t.remove("Owner");
            write(t);
            showOk(Component.literal("Cleared Owner"));
            return;
        }
        // Try parsing as a UUID directly first
        try {
            UUID parsed = UUID.fromString(input);
            setOwnerUuid(parsed, input);
            return;
        } catch (IllegalArgumentException ignored) {
        }
        // Try matching an online player by username (case-insensitive)
        if (minecraft != null && minecraft.getConnection() != null) {
            for (PlayerInfo info : minecraft.getConnection().getOnlinePlayers()) {
                if (info.getProfile() != null && input.equalsIgnoreCase(info.getProfile().name())) {
                    setOwnerUuid(info.getProfile().id(), info.getProfile().name());
                    return;
                }
            }
        }
        // Fallback: standard offline-mode UUID for that username
        UUID offline = UUIDUtil.createOfflinePlayerUUID(input);
        setOwnerUuid(offline, input + " (offline UUID)");
    }

    private void setOwnerUuid(UUID uuid, String label) {
        CompoundTag t = data();
        t.putIntArray("Owner", UUIDUtil.uuidToIntArray(uuid));
        if (tameable()) t.putBoolean("Tame", true);
        write(t);
        rebuildWidgets();
        if (ownerField != null) ownerField.setValue(label);
        showOk(Component.literal("Owner set to " + label));
    }

    private static final int OWNER_ROWS = 8;

    /** Online players whose name starts with the typed text, nearest first; unloaded ones last. */
    private ContextMenu buildOwnerMenu() {
        if (ownerField == null || !ownerField.isFocused() || minecraft.getConnection() == null
                || minecraft.player == null || minecraft.level == null) return null;
        String typed = ownerField.getValue().trim();
        List<PlayerInfo> players = new ArrayList<>();
        for (PlayerInfo info : minecraft.getConnection().getOnlinePlayers()) {
            if (info.getProfile().name().regionMatches(true, 0, typed, 0, typed.length())) players.add(info);
        }
        players.sort(Comparator.<PlayerInfo>comparingDouble(info -> {
            var player = minecraft.level.getPlayerByUUID(info.getProfile().id());
            return player == null ? Double.MAX_VALUE : player.distanceToSqr(minecraft.player);
        }).thenComparing(info -> info.getProfile().name(), String.CASE_INSENSITIVE_ORDER));
        List<ContextMenu.Option> options = new ArrayList<>();
        for (PlayerInfo info : players.subList(0, Math.min(OWNER_ROWS, players.size()))) {
            options.add(ContextMenu.Option.of(Component.literal(info.getProfile().name()), () -> {
                setOwnerUuid(info.getProfile().id(), info.getProfile().name());
                setFocused(null);
                ownerField.setFocused(false);
            }));
        }
        if (options.isEmpty()) return null;
        int h = options.size() * 12 + 4;
        int y = ownerField.getY() + 18;
        if (y + h > height) y = ownerField.getY() - h - 2;
        return new ContextMenu(font, options, ownerField.getX(), y, width, height);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (ownerMenu != null) {
            ContextMenu menu = ownerMenu;
            // false means a name was picked or the click was outside the menu
            boolean inMenu = menu.click(event.x(), event.y());
            if (inMenu || !ownerField.isFocused()) {
                ownerMenu = null;
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Turns the item into the spawn egg of the chosen mob, keeping its data. */
    private void makeEgg() {
        EntityType<?> type = type();
        Optional<Holder<Item>> egg = SpawnEggItem.byId(type);
        if (egg.isEmpty()) {
            showOk(Component.literal("No spawn egg for this entity: use Copy /summon or Summon Here"));
            return;
        }
        CompoundTag tag = data();
        if (apply(ItemData.withItem(stack(), egg.get().value()))) {
            write(type, tag);
            rebuildWidgets();
        }
    }

    @Override
    protected void onStackChanged() {
        // The mob button shows the mob's name: rebuild only when the mob changed (not while typing a name).
        if (shownType != null && shownType != type()) rebuildWidgets();
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        var style = StyleManager.get();
        if (mobButtonX >= 0) {
            g.text(font, Component.translatable("gui.entity.type"), mobButtonX, mobButtonY - 10, style.mutedColor());
            g.item(MobPickerScreen.icon(type()), mobButtonX + 3, mobButtonY + 1);
        }
        if (ownerLabelX >= 0) {
            g.text(font, Component.literal("Owner:"), ownerLabelX, ownerLabelY, style.mutedColor());
        }
        if (nameField != null) g.text(font, Component.translatable("gui.entity.name"), nameField.getX(), nameField.getY() - 9, style.mutedColor());
        if (!(stack().getItem() instanceof SpawnEggItem)) {
            g.text(font, Component.translatable("gui.entity.notegg").withStyle(ChatFormatting.GOLD), 50, 20, 0xFFFFFFFF);
        }
        ownerMenu = buildOwnerMenu();
        if (ownerMenu != null) ownerMenu.extract(g, mouseX, mouseY, width, height);
    }
}
