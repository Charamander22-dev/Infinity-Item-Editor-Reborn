package infinityitemeditor.collection;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.config.Config;
import infinityitemeditor.core.ItemData;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Custom heads from the Minecraft Heads API v2 (minecraft-heads.com), by category.
 * <p>
 * The API key (your own, from minecraft-heads.com) and the app UUID are set in the config. Downloads run in the
 * background and each category is cached on disk, so the collection keeps working offline or
 * without a key once it has been downloaded. A failed download only logs and keeps the cache.
 */
public final class Heads {
    private static final String TEXTURE_URL = "http://textures.minecraft.net/texture/";
    /** The API delivers at most this many records per page. */
    private static final int PAGE_SIZE = 10_000;
    private static final int MAX_PAGES = 20;

    /** The website's categories. v2 numbers them; they are matched to these by name. */
    public enum Category {
        ALPHABET("alphabet"), ANIMALS("animals"), BLOCKS("blocks"), DECORATION("decoration"), FOOD_DRINKS("food-drinks"),
        HELMETS("helmets"), HUMANS("humans"), HUMANOID("humanoid"), MISCELLANEOUS("miscellaneous"), MONSTERS("monsters"), PLANTS("plants");

        public final String id;

        Category(String id) {
            this.id = id;
        }

        public Component displayName() {
            return Component.translatable("gui.headcollection.category." + id);
        }

        /** A random head of the category, chosen once it is loaded (as the original's tab icon). */
        public ItemStack icon() {
            ItemStack chosen = ICONS.get(this);
            if (chosen != null) return chosen;
            List<Head> heads = get(this);
            if (heads.isEmpty()) return new ItemStack(Items.PLAYER_HEAD);
            ItemStack icon = heads.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(heads.size())).stack();
            ICONS.put(this, icon);
            return icon;
        }

        /** Letters only, so "Food & Drinks" matches "food-drinks". */
        private String key() {
            return normalize(id);
        }
    }

    public record Head(String name, String texture, List<String> tags, Category category) {
        /** The words of the name (and the API's tags), lower case: the local tags to filter by. */
        public List<String> words() {
            return WORDS.computeIfAbsent(this, h -> {
                java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
                for (String w : h.name.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
                    if (w.length() >= 3 && !STOP_WORDS.contains(w) && !w.chars().allMatch(Character::isDigit)) out.add(w);
                }
                for (String t : h.tags) out.add(t.toLowerCase(Locale.ROOT));
                return List.copyOf(out);
            });
        }

        public ItemStack stack() {
            return display().copy();
        }

        /** The shared stack, for drawing only: never modify or hand it out. */
        public ItemStack display() {
            return STACKS.computeIfAbsent(this, Head::build);
        }

        /** Name and tags in lower case, built once, for searching. */
        public String searchText() {
            return SEARCH.computeIfAbsent(this, h -> (h.name + "\n" + String.join("\n", h.tags)).toLowerCase(Locale.ROOT));
        }

        private ItemStack build() {
            ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
            CompoundTag property = new CompoundTag();
            property.putString("name", "textures");
            property.putString("value", texture);
            ListTag properties = new ListTag();
            properties.add(property);
            CompoundTag profile = new CompoundTag();
            profile.put("properties", properties);
            ItemData.decodeComponent(DataComponents.PROFILE, profile).result().ifPresent(p -> stack.set(DataComponents.PROFILE, p));
            stack.set(DataComponents.ITEM_NAME, Component.literal(name));
            return stack;
        }
    }

    public enum State { NOT_LOADED, LOADING, LOADED, FAILED }

    private static final Map<Category, List<Head>> HEADS = Collections.synchronizedMap(new EnumMap<>(Category.class));
    private static final Map<Category, State> STATES = Collections.synchronizedMap(new EnumMap<>(Category.class));
    private static final Map<Category, String> ERRORS = Collections.synchronizedMap(new EnumMap<>(Category.class));
    private static final Map<Head, ItemStack> STACKS = new ConcurrentHashMap<>();
    private static final Map<Category, ItemStack> ICONS = new ConcurrentHashMap<>();
    private static final Map<Head, String> SEARCH = new ConcurrentHashMap<>();
    private static final Map<Head, List<String>> WORDS = new ConcurrentHashMap<>();
    private static final java.util.Set<String> STOP_WORDS = java.util.Set.of(
            "the", "and", "with", "for", "from", "head", "heads", "der", "die", "das", "von", "mit", "und");
    /** Bumped whenever a category's heads change, so merged lists know to rebuild. */
    private static volatile int version;
    private static List<Head> allHeads = List.of();
    private static int allVersion = -1;
    /** Category -> API category id, from /api/heads/categories. */
    private static volatile Map<Category, Integer> categoryIds;
    private static HttpClient client;

    private Heads() {
    }

    public static List<Head> get(Category category) {
        return HEADS.getOrDefault(category, List.of());
    }

    /** Every loaded category's heads, in category order. */
    public static synchronized List<Head> all() {
        if (allVersion != version) {
            allVersion = version;
            List<Head> merged = new ArrayList<>();
            for (Category c : Category.values()) merged.addAll(get(c));
            allHeads = merged;
        }
        return allHeads;
    }

    /** True while any category is still loading. */
    public static boolean anyLoading() {
        for (Category c : Category.values()) if (state(c) == State.LOADING) return true;
        return false;
    }

    public static State state(Category category) {
        return STATES.getOrDefault(category, State.NOT_LOADED);
    }

    /** Why the last download of this category failed, or null. */
    public static String error(Category category) {
        return ERRORS.get(category);
    }

    private static Path cacheDir() {
        return FabricLoader.getInstance().getConfigDir().resolve(InfinityItemEditor.MODID).resolve("heads_v2");
    }

    private static Path cacheFile(Category category) {
        return cacheDir().resolve(category.id + ".json");
    }

    /** Loads every category: from the cache now, from the internet in the background. */
    public static void loadAll() {
        for (Category category : Category.values()) load(category, false);
    }

    public static void load(Category category, boolean forceDownload) {
        if (state(category) == State.LOADING) return;
        STATES.put(category, State.LOADING);
        CompletableFuture.runAsync(() -> {
            Path cache = cacheFile(category);
            try {
                if (!forceDownload && Files.isRegularFile(cache)) {
                    HEADS.put(category, parseHeads(JsonParser.parseString(Files.readString(cache, StandardCharsets.UTF_8)), category));
                    version++;
                    STATES.put(category, State.LOADED);
                    return;
                }
                JsonArray all = download(category);
                HEADS.put(category, parseHeads(all, category));
                version++;
                ERRORS.remove(category);
                STATES.put(category, State.LOADED);
                Files.createDirectories(cache.getParent());
                Files.writeString(cache, all.toString(), StandardCharsets.UTF_8);
            } catch (Exception e) {
                String message = e.getMessage() == null ? e.toString() : e.getMessage();
                InfinityItemEditor.LOGGER.warn("Could not load the '{}' heads: {}", category.id, message);
                ERRORS.put(category, message);
                STATES.put(category, HEADS.containsKey(category) ? State.LOADED : State.FAILED);
            }
        });
    }

    // ---- API v2 ----

    private static JsonArray download(Category category) throws IOException, InterruptedException {
        if (Config.get().headApiKey.isBlank()) {
            throw new IOException("No API key: put your minecraft-heads.com key in config/infinityitemeditor.json (headApiKey)");
        }
        Integer id = categoryIds(false).get(category);
        if (id == null) id = categoryIds(true).get(category);
        if (id == null) throw new IOException("The API has no category named " + category.id);

        JsonArray all = new JsonArray();
        for (int page = 1; page <= MAX_PAGES; page++) {
            JsonArray data = data(request("/api/heads/custom-heads", "category_id=" + id + (page > 1 ? "&page=" + page : "")));
            all.addAll(data);
            if (data.size() < PAGE_SIZE) break;
        }
        return all;
    }

    /** Maps the API's numbered categories to ours by name. Cached on disk. */
    private static synchronized Map<Category, Integer> categoryIds(boolean refresh) throws IOException, InterruptedException {
        if (categoryIds != null && !refresh) return categoryIds;
        Path cache = cacheDir().resolve("categories.json");
        JsonArray data = null;
        if (!refresh && Files.isRegularFile(cache)) {
            try {
                data = JsonParser.parseString(Files.readString(cache, StandardCharsets.UTF_8)).getAsJsonArray();
            } catch (RuntimeException ignored) {
                // Broken cache: download again.
            }
        }
        if (data == null) {
            data = data(request("/api/heads/categories", ""));
            Files.createDirectories(cache.getParent());
            Files.writeString(cache, data.toString(), StandardCharsets.UTF_8);
        }
        Map<String, Integer> byName = new HashMap<>();
        for (JsonElement element : data) {
            if (!element.isJsonObject()) continue;
            JsonObject o = element.getAsJsonObject();
            Integer catId = intOf(o, "id");
            String name = stringOf(o, "n");
            if (catId != null && name != null) byName.put(normalize(name), catId);
        }
        Map<Category, Integer> map = new EnumMap<>(Category.class);
        for (Category category : Category.values()) {
            Integer catId = byName.get(category.key());
            if (catId == null) {
                // Names that differ slightly, e.g. "Food and Drinks".
                for (Map.Entry<String, Integer> e : byName.entrySet()) {
                    if (e.getKey().replace("and", "").equals(category.key())) catId = e.getValue();
                }
            }
            if (catId != null) map.put(category, catId);
        }
        categoryIds = map;
        return map;
    }

    private static JsonElement request(String path, String query) throws IOException, InterruptedException {
        if (client == null) {
            client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();
        }
        Config config = Config.get();
        StringBuilder q = new StringBuilder();
        if (!config.headAppUuid.isEmpty()) q.append("app_uuid=").append(URLEncoder.encode(config.headAppUuid, StandardCharsets.UTF_8));
        if (!query.isEmpty()) q.append(q.isEmpty() ? "" : "&").append(query);
        String url = config.headApiBase + path + (q.isEmpty() ? "" : "?" + q);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
                .header("User-Agent", "InfinityItemEditor")
                .header("Accept", "application/json")
                .GET();
        if (!config.headApiKey.isEmpty()) {
            builder.header("api-key", config.headApiKey);
            builder.header("Authorization", "Bearer " + config.headApiKey);
        }
        HttpResponse<String> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        JsonElement body;
        try {
            body = JsonParser.parseString(response.body());
        } catch (RuntimeException e) {
            throw new IOException("HTTP " + response.statusCode() + ": not JSON");
        }
        if (response.statusCode() / 100 != 2) {
            String error = body.isJsonObject() ? stringOf(body.getAsJsonObject(), "error") : null;
            throw new IOException("HTTP " + response.statusCode() + (error != null ? ": " + error : ""));
        }
        if (body.isJsonObject() && body.getAsJsonObject().has("warnings")) {
            InfinityItemEditor.LOGGER.info("Heads API: {}", body.getAsJsonObject().get("warnings"));
        }
        return body;
    }

    /** The "data" array of a response. The examples show it sometimes nested one level deeper. */
    private static JsonArray data(JsonElement body) {
        JsonArray out = new JsonArray();
        if (!body.isJsonObject() || !body.getAsJsonObject().has("data") || !body.getAsJsonObject().get("data").isJsonArray()) return out;
        for (JsonElement element : body.getAsJsonObject().getAsJsonArray("data")) {
            if (element.isJsonArray()) out.addAll(element.getAsJsonArray());
            else out.add(element);
        }
        return out;
    }

    private static List<Head> parseHeads(JsonElement root, Category category) {
        JsonArray array = root.isJsonArray() ? root.getAsJsonArray() : data(root);
        List<Head> heads = new ArrayList<>(array.size());
        for (JsonElement element : array) {
            if (!element.isJsonObject()) continue;
            JsonObject o = element.getAsJsonObject();
            String name = stringOf(o, "n");
            String value = stringOf(o, "v");
            if (value == null || value.isEmpty()) {
                String url = stringOf(o, "u");
                if (url == null || url.isEmpty()) continue;
                if (!url.startsWith("http")) url = TEXTURE_URL + url;
                value = Base64.getEncoder().encodeToString(("{\"textures\":{\"SKIN\":{\"url\":\"" + url + "\"}}}").getBytes(StandardCharsets.UTF_8));
            }
            List<String> tags = new ArrayList<>();
            if (o.has("t") && o.get("t").isJsonArray()) {
                for (JsonElement t : o.getAsJsonArray("t")) {
                    if (t.isJsonPrimitive()) tags.add(t.getAsString());
                }
            }
            heads.add(new Head(name == null || name.isEmpty() ? "Head" : name, value, tags, category));
        }
        return heads;
    }

    private static String stringOf(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : null;
    }

    private static Integer intOf(JsonObject o, String key) {
        try {
            String s = stringOf(o, key);
            return s == null ? null : Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String normalize(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }

    /** A head that shows the given player's skin, resolved by the game when it is displayed. */
    public static ItemStack playerHead(String playerName) {
        ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
        stack.set(DataComponents.PROFILE, ResolvableProfile.createUnresolved(playerName));
        return stack;
    }
}
