package infinityitemeditor.players;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.mojang.blaze3d.platform.NativeImage;
import infinityitemeditor.InfinityItemEditor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Extra information about players, read from infinityitemeditor-data/players/&lt;uuid&gt;.json
 * ({@code {"nameplate": "&6Builder", "cape": "mycape.png"}}). The nameplate is shown below the
 * player's name when you are close to them; the cape is drawn on the player (the original's
 * PlayerLayer). Files are read once and cached; {@link #reload()} clears the cache.
 */
public final class PlayerInfo {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<UUID, PlayerInfo> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, ClientAsset.Texture> CAPES = new ConcurrentHashMap<>();

    private final @Nullable String namePlate;
    private final @Nullable String cape;

    private PlayerInfo(@Nullable String namePlate, @Nullable String cape) {
        this.namePlate = namePlate;
        this.cape = cape;
    }

    public @Nullable String getNamePlate() {
        return namePlate;
    }

    public @Nullable String getCapeName() {
        return cape;
    }

    /** The cape texture, loaded on first use (call on the render thread). Null when there is none or it cannot be read. */
    public ClientAsset.@Nullable Texture getCape() {
        if (cape == null || cape.isBlank()) return null;
        ClientAsset.Texture texture = CAPES.get(cape);
        if (texture != null) return texture;
        texture = loadCape(cape);
        if (texture != null) CAPES.put(cape, texture);
        return texture;
    }

    private static ClientAsset.@Nullable Texture loadCape(String name) {
        Path file = capesDir().resolve(name).normalize();
        if (file.startsWith(capesDir()) && Files.isRegularFile(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                NativeImage image = NativeImage.read(in);
                String path = "capes/" + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
                Identifier id = Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, path);
                Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "infinityitemeditor cape " + name, image));
                return new ClientAsset.ResourceTexture(id, id);
            } catch (IOException | RuntimeException e) {
                InfinityItemEditor.LOGGER.warn("Could not load cape {}: {}", file, e.toString());
                return null;
            }
        }
        Identifier id = Identifier.tryParse(name);
        return id != null ? new ClientAsset.ResourceTexture(id, id) : null;
    }

    private static Path dataDir() {
        return FabricLoader.getInstance().getGameDir().resolve("infinityitemeditor-data");
    }

    private static Path dir() {
        return dataDir().resolve("players");
    }

    public static Path capesDir() {
        return dataDir().resolve("capes").toAbsolutePath().normalize();
    }

    public static PlayerInfo getByUUID(UUID uuid) {
        return CACHE.computeIfAbsent(uuid, PlayerInfo::read);
    }

    public static void reload() {
        CACHE.clear();
        CAPES.clear();
    }

    private static @Nullable PlayerInfoResponse readResponse(UUID uuid) {
        Path file = dir().resolve(uuid + ".json");
        if (!Files.isRegularFile(file)) return null;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return GSON.fromJson(reader, PlayerInfoResponse.class);
        } catch (IOException | JsonParseException e) {
            InfinityItemEditor.LOGGER.warn("Could not read player info {}: {}", file, e.toString());
            return null;
        }
    }

    private static PlayerInfo read(UUID uuid) {
        PlayerInfoResponse response = readResponse(uuid);
        return response == null ? new PlayerInfo(null, null) : new PlayerInfo(response.getNameplate(), response.getCape());
    }

    /** Writes a nameplate for a player, keeping their cape. */
    public static void setNamePlate(UUID uuid, @Nullable String namePlate) {
        PlayerInfoResponse response = readResponse(uuid);
        if (response == null) response = new PlayerInfoResponse();
        response.setNameplate(namePlate == null || namePlate.isBlank() ? null : namePlate);
        write(uuid, response);
    }

    /** Writes a cape for a player (a PNG name in infinityitemeditor-data/capes or a texture id), keeping their nameplate. */
    public static void setCape(UUID uuid, @Nullable String cape) {
        PlayerInfoResponse response = readResponse(uuid);
        if (response == null) response = new PlayerInfoResponse();
        response.setCape(cape == null || cape.isBlank() ? null : cape.trim());
        write(uuid, response);
        if (cape != null) CAPES.remove(cape.trim());
    }

    private static void write(UUID uuid, PlayerInfoResponse response) {
        Path file = dir().resolve(uuid + ".json");
        try {
            if (response.getNameplate() == null && response.getCape() == null) {
                Files.deleteIfExists(file);
            } else {
                Files.createDirectories(file.getParent());
                try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                    GSON.toJson(response, writer);
                }
            }
        } catch (IOException e) {
            InfinityItemEditor.LOGGER.warn("Could not save player info {}", file, e);
        }
        CACHE.remove(uuid);
    }
}
