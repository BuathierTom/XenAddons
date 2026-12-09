package xenus.xenaddons.utils;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import xenus.xenaddons.XenAddons;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

public final class NeuRepoManager {
    private static final String REPO = "NotEnoughUpdates/NotEnoughUpdates-REPO";
    private static final String COMMIT_API_URL = "https://api.github.com/repos/" + REPO + "/commits/master";
    private static final String ARCHIVE_URL = "https://github.com/" + REPO + "/archive/%s.tar.gz";
    private static final String MASTER_REF = "refs/heads/master";
    private static final Path CACHE_FILE = FabricLoader.getInstance().getConfigDir().resolve("xenaddons").resolve("neu_repo.json");
    private static final int CACHE_VERSION = 1;
    private static final long CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L;
    private static final long RETRY_DELAY_MS = 5L * 60L * 1000L;
    private static final String ITEMS_DIR = "items/";
    private static final String REFORGE_STONES_FILE = "constants/reforgestones.json";
    private static final String ESSENCE_COSTS_FILE = "constants/essencecosts.json";
    private static final String GEMSTONE_COSTS_FILE = "constants/gemstonecosts.json";
    private static final String[] GRID_SLOTS = {"A1", "A2", "A3", "B1", "B2", "B3", "C1", "C2", "C3"};
    private static final Pattern SHA_PATTERN = Pattern.compile("^[0-9a-f]{40}$");

    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build();

    private static final AtomicBoolean LOADING = new AtomicBoolean(false);

    private static volatile Data data = Data.EMPTY;
    private static volatile boolean upToDate = false;
    private static volatile long nextAttemptAt = 0L;

    private NeuRepoManager() {}

    public static Data data() {
        return data;
    }

    public static void requestLoadIfNeeded() {
        if (upToDate || System.currentTimeMillis() < nextAttemptAt) return;
        if (!LOADING.compareAndSet(false, true)) return;

        Thread.ofVirtual().name("XenAddons-NeuRepo").start(() -> {
            try {
                upToDate = load();
            } catch (Exception e) {
                XenAddons.LOGGER.warn("Failed to load the NEU repo", e);
            } finally {
                if (!upToDate) nextAttemptAt = System.currentTimeMillis() + RETRY_DELAY_MS;
                LOADING.set(false);
            }
        });
    }

    private static boolean load() {
        CachedRepo cache = readCache();
        boolean hasCache = cache != null && !cache.data().recipes().isEmpty();
        if (hasCache) {
            data = cache.data();
            if (System.currentTimeMillis() - cache.checkedAt() < CACHE_MAX_AGE_MS) return true;
        }

        String latestSha = fetchLatestSha();
        if (hasCache) {
            if (latestSha == null) return true;
            if (latestSha.equals(cache.sha())) {
                writeCache(new CachedRepo(cache.sha(), System.currentTimeMillis(), cache.data()));
                return true;
            }
        }

        Data downloaded = download(latestSha == null ? MASTER_REF : latestSha);
        if (downloaded == null || downloaded.recipes().isEmpty()) return hasCache;

        data = downloaded;
        writeCache(new CachedRepo(latestSha == null ? "" : latestSha, System.currentTimeMillis(), downloaded));
        return true;
    }

    private static String fetchLatestSha() {
        HttpRequest request = HttpRequest.newBuilder(URI.create(COMMIT_API_URL))
            .timeout(Duration.ofSeconds(10))
            .header("Accept", "application/vnd.github.sha")
            .GET()
            .build();

        try {
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return null;
            String sha = response.body().trim().toLowerCase(Locale.ROOT);
            return SHA_PATTERN.matcher(sha).matches() ? sha : null;
        } catch (IOException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    private static Data download(String ref) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(String.format(Locale.ROOT, ARCHIVE_URL, ref)))
            .timeout(Duration.ofSeconds(30))
            .GET()
            .build();

        Map<String, List<Recipe>> recipes = new HashMap<>();
        Map<String, ReforgeStone> reforgeStones = Map.of();
        Map<String, List<Map<String, Double>>> starCosts = Map.of();
        Map<String, Map<String, Map<String, Double>>> gemstoneSlotCosts = Map.of();

        try {
            HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() != 200) {
                response.body().close();
                return null;
            }

            try (TarArchiveInputStream tar = new TarArchiveInputStream(new GZIPInputStream(new BufferedInputStream(response.body())))) {
                TarArchiveEntry entry;
                while ((entry = tar.getNextEntry()) != null) {
                    if (!entry.isFile()) continue;
                    String path = repoPath(entry.getName());
                    if (path == null) continue;

                    if (path.startsWith(ITEMS_DIR) && path.endsWith(".json") && path.indexOf('/', ITEMS_DIR.length()) < 0) {
                        String fileName = path.substring(ITEMS_DIR.length(), path.length() - ".json".length());
                        readItem(readJsonObject(tar), fileName, recipes);
                    } else if (REFORGE_STONES_FILE.equals(path)) {
                        reforgeStones = readReforgeStones(readJsonObject(tar));
                    } else if (ESSENCE_COSTS_FILE.equals(path)) {
                        starCosts = readStarCosts(readJsonObject(tar));
                    } else if (GEMSTONE_COSTS_FILE.equals(path)) {
                        gemstoneSlotCosts = readGemstoneSlotCosts(readJsonObject(tar));
                    }
                }
            }
        } catch (IOException e) {
            XenAddons.LOGGER.warn("Failed to download the NEU repo", e);
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }

        return new Data(freezeRecipes(recipes), reforgeStones, starCosts, gemstoneSlotCosts);
    }

    private static String repoPath(String entryName) {
        int rootEnd = entryName.indexOf('/');
        if (rootEnd < 0 || rootEnd >= entryName.length() - 1) return null;
        return entryName.substring(rootEnd + 1);
    }

    private static JsonObject readJsonObject(InputStream stream) throws IOException {
        String content = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        try {
            JsonElement root = JsonParser.parseString(content);
            return root.isJsonObject() ? root.getAsJsonObject() : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static void readItem(JsonObject item, String fileName, Map<String, List<Recipe>> out) {
        if (item == null) return;

        try {
            String internalName = readString(item, "internalname");
            if (internalName == null) internalName = fileName;

            if (item.has("recipe") && item.get("recipe").isJsonObject()) {
                addCraftingRecipe(item.getAsJsonObject("recipe"), internalName, out);
            }

            if (!item.has("recipes") || !item.get("recipes").isJsonArray()) return;
            for (JsonElement element : item.getAsJsonArray("recipes")) {
                if (!element.isJsonObject()) continue;
                JsonObject recipe = element.getAsJsonObject();
                String type = readString(recipe, "type");
                if (type == null) continue;

                switch (type) {
                    case "crafting" -> addCraftingRecipe(recipe, internalName, out);
                    case "forge" -> addForgeRecipe(recipe, internalName, out);
                    case "npc_shop" -> addNpcShopRecipe(recipe, out);
                    default -> {}
                }
            }
        } catch (RuntimeException ignored) {
        }
    }

    private static void addCraftingRecipe(JsonObject recipe, String internalName, Map<String, List<Recipe>> out) {
        Map<String, Double> inputs = new HashMap<>();
        for (String slot : GRID_SLOTS) addIngredient(inputs, readString(recipe, slot));

        String output = readString(recipe, "overrideOutputId");
        addRecipe(out, output == null ? internalName : output, readNumber(recipe, "count", 1.0), inputs);
    }

    private static void addForgeRecipe(JsonObject recipe, String internalName, Map<String, List<Recipe>> out) {
        Map<String, Double> inputs = new HashMap<>();
        addIngredients(inputs, recipe.get("inputs"));

        String output = readString(recipe, "overrideOutputId");
        addRecipe(out, output == null ? internalName : output, readNumber(recipe, "count", 1.0), inputs);
    }

    private static void addNpcShopRecipe(JsonObject recipe, Map<String, List<Recipe>> out) {
        Ingredient result = parseIngredient(readString(recipe, "result"));
        if (result == null) return;

        Map<String, Double> inputs = new HashMap<>();
        addIngredients(inputs, recipe.get("cost"));
        addRecipe(out, result.id(), result.amount(), inputs);
    }

    private static void addRecipe(Map<String, List<Recipe>> out, String output, double count, Map<String, Double> inputs) {
        if (output == null || output.isBlank() || inputs.isEmpty() || !(count > 0.0)) return;
        if (inputs.containsKey(output)) return;
        out.computeIfAbsent(output, key -> new ArrayList<>()).add(new Recipe(count, Map.copyOf(inputs)));
    }

    private static Map<String, ReforgeStone> readReforgeStones(JsonObject root) {
        if (root == null) return Map.of();

        Map<String, ReforgeStone> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            if (!entry.getValue().isJsonObject()) continue;
            JsonObject stone = entry.getValue().getAsJsonObject();

            String name = readString(stone, "reforgeName");
            if (name == null) continue;

            String stoneId = readString(stone, "internalName");
            if (stoneId == null) stoneId = entry.getKey();

            String modifier = readString(stone, "nbtModifier");
            if (modifier == null) {
                modifier = name.toLowerCase(Locale.ROOT)
                    .replaceAll("[^a-z0-9\\s_-]", "")
                    .replaceAll("[\\s-]", "_");
            }

            out.put(modifier, new ReforgeStone(stoneId, name, readAmounts(stone.get("reforgeCosts"))));
        }
        return Map.copyOf(out);
    }

    private static Map<String, List<Map<String, Double>>> readStarCosts(JsonObject root) {
        if (root == null) return Map.of();

        Map<String, List<Map<String, Double>>> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            if (!entry.getValue().isJsonObject()) continue;
            JsonObject costs = entry.getValue().getAsJsonObject();

            String type = readString(costs, "type");
            if (type == null) continue;
            String essenceId = "ESSENCE_" + type.toUpperCase(Locale.ROOT).replace(' ', '_');
            JsonObject extraItems = costs.has("items") && costs.get("items").isJsonObject() ? costs.getAsJsonObject("items") : null;

            List<Map<String, Double>> tiers = new ArrayList<>();
            for (int tier = 1; costs.has(Integer.toString(tier)); tier++) {
                Map<String, Double> tierCost = new HashMap<>();
                double essence = readNumber(costs, Integer.toString(tier), 0.0);
                if (essence > 0.0) tierCost.put(essenceId, essence);
                if (extraItems != null) addIngredients(tierCost, extraItems.get(Integer.toString(tier)));
                tiers.add(Map.copyOf(tierCost));
            }

            if (!tiers.isEmpty()) out.put(entry.getKey(), List.copyOf(tiers));
        }
        return Map.copyOf(out);
    }

    private static Map<String, Map<String, Map<String, Double>>> readGemstoneSlotCosts(JsonObject root) {
        if (root == null) return Map.of();

        Map<String, Map<String, Map<String, Double>>> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            if (!entry.getValue().isJsonObject()) continue;

            Map<String, Map<String, Double>> slots = new HashMap<>();
            for (Map.Entry<String, JsonElement> slot : entry.getValue().getAsJsonObject().entrySet()) {
                Map<String, Double> cost = new HashMap<>();
                addIngredients(cost, slot.getValue());
                slots.put(slot.getKey(), Map.copyOf(cost));
            }

            if (!slots.isEmpty()) out.put(entry.getKey(), Map.copyOf(slots));
        }
        return Map.copyOf(out);
    }

    private static void addIngredients(Map<String, Double> inputs, JsonElement element) {
        if (element == null) return;
        if (element.isJsonPrimitive()) {
            addIngredient(inputs, element.getAsString());
            return;
        }
        if (!element.isJsonArray()) return;

        for (JsonElement entry : element.getAsJsonArray()) {
            if (entry.isJsonPrimitive()) addIngredient(inputs, entry.getAsString());
        }
    }

    private static void addIngredient(Map<String, Double> inputs, String raw) {
        Ingredient ingredient = parseIngredient(raw);
        if (ingredient != null) inputs.merge(ingredient.id(), ingredient.amount(), Double::sum);
    }

    private static Ingredient parseIngredient(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return null;

        int split = trimmed.indexOf(':');
        String id = split < 0 ? trimmed : trimmed.substring(0, split).trim();
        if (id.isEmpty()) return null;

        double amount = 1.0;
        if (split >= 0) {
            String amountPart = trimmed.substring(split + 1).trim();
            if (!amountPart.isEmpty()) {
                try {
                    amount = Double.parseDouble(amountPart);
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }

        return amount > 0.0 ? new Ingredient(id, amount) : null;
    }

    private static Map<String, Double> readAmounts(JsonElement element) {
        if (element == null || !element.isJsonObject()) return Map.of();

        Map<String, Double> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            if (!entry.getValue().isJsonPrimitive()) continue;
            try {
                double amount = entry.getValue().getAsDouble();
                if (amount > 0.0) out.put(entry.getKey(), amount);
            } catch (NumberFormatException ignored) {
            }
        }
        return Map.copyOf(out);
    }

    private static Map<String, List<Recipe>> freezeRecipes(Map<String, List<Recipe>> source) {
        Map<String, List<Recipe>> frozen = new HashMap<>(source.size());
        for (Map.Entry<String, List<Recipe>> entry : source.entrySet()) {
            frozen.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        return Map.copyOf(frozen);
    }

    private static CachedRepo readCache() {
        if (!Files.isRegularFile(CACHE_FILE)) return null;

        try (Reader reader = Files.newBufferedReader(CACHE_FILE, StandardCharsets.UTF_8)) {
            JsonElement rootElement = JsonParser.parseReader(reader);
            if (!rootElement.isJsonObject()) return null;
            JsonObject root = rootElement.getAsJsonObject();
            if ((int) readNumber(root, "version", 0.0) != CACHE_VERSION) return null;

            Map<String, List<Recipe>> recipes = new HashMap<>();
            for (Map.Entry<String, JsonElement> entry : readObject(root, "recipes").entrySet()) {
                if (!entry.getValue().isJsonArray()) continue;
                for (JsonElement element : entry.getValue().getAsJsonArray()) {
                    if (!element.isJsonObject()) continue;
                    JsonObject recipe = element.getAsJsonObject();
                    addRecipe(recipes, entry.getKey(), readNumber(recipe, "count", 1.0), readAmounts(recipe.get("inputs")));
                }
            }

            Map<String, ReforgeStone> reforgeStones = new HashMap<>();
            for (Map.Entry<String, JsonElement> entry : readObject(root, "reforgeStones").entrySet()) {
                if (!entry.getValue().isJsonObject()) continue;
                JsonObject stone = entry.getValue().getAsJsonObject();
                String stoneId = readString(stone, "stone");
                String name = readString(stone, "name");
                if (stoneId == null || name == null) continue;
                reforgeStones.put(entry.getKey(), new ReforgeStone(stoneId, name, readAmounts(stone.get("costs"))));
            }

            Map<String, List<Map<String, Double>>> starCosts = new HashMap<>();
            for (Map.Entry<String, JsonElement> entry : readObject(root, "starCosts").entrySet()) {
                if (!entry.getValue().isJsonArray()) continue;
                List<Map<String, Double>> tiers = new ArrayList<>();
                for (JsonElement tier : entry.getValue().getAsJsonArray()) tiers.add(readAmounts(tier));
                if (!tiers.isEmpty()) starCosts.put(entry.getKey(), List.copyOf(tiers));
            }

            Map<String, Map<String, Map<String, Double>>> gemstoneSlotCosts = new HashMap<>();
            for (Map.Entry<String, JsonElement> entry : readObject(root, "gemstoneSlotCosts").entrySet()) {
                if (!entry.getValue().isJsonObject()) continue;
                Map<String, Map<String, Double>> slots = new HashMap<>();
                for (Map.Entry<String, JsonElement> slot : entry.getValue().getAsJsonObject().entrySet()) {
                    slots.put(slot.getKey(), readAmounts(slot.getValue()));
                }
                if (!slots.isEmpty()) gemstoneSlotCosts.put(entry.getKey(), Map.copyOf(slots));
            }

            String sha = readString(root, "sha");
            long checkedAt = (long) readNumber(root, "checkedAt", 0.0);
            Data cached = new Data(freezeRecipes(recipes), Map.copyOf(reforgeStones), Map.copyOf(starCosts), Map.copyOf(gemstoneSlotCosts));
            return new CachedRepo(sha == null ? "" : sha, checkedAt, cached);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static void writeCache(CachedRepo cache) {
        Data cached = cache.data();

        JsonObject recipes = new JsonObject();
        for (Map.Entry<String, List<Recipe>> entry : cached.recipes().entrySet()) {
            JsonArray array = new JsonArray();
            for (Recipe recipe : entry.getValue()) {
                JsonObject recipeJson = new JsonObject();
                recipeJson.addProperty("count", recipe.outputCount());
                recipeJson.add("inputs", toJson(recipe.inputs()));
                array.add(recipeJson);
            }
            recipes.add(entry.getKey(), array);
        }

        JsonObject reforgeStones = new JsonObject();
        for (Map.Entry<String, ReforgeStone> entry : cached.reforgeStones().entrySet()) {
            JsonObject stone = new JsonObject();
            stone.addProperty("stone", entry.getValue().stoneId());
            stone.addProperty("name", entry.getValue().name());
            stone.add("costs", toJson(entry.getValue().costs()));
            reforgeStones.add(entry.getKey(), stone);
        }

        JsonObject starCosts = new JsonObject();
        for (Map.Entry<String, List<Map<String, Double>>> entry : cached.starCosts().entrySet()) {
            JsonArray tiers = new JsonArray();
            for (Map<String, Double> tier : entry.getValue()) tiers.add(toJson(tier));
            starCosts.add(entry.getKey(), tiers);
        }

        JsonObject gemstoneSlotCosts = new JsonObject();
        for (Map.Entry<String, Map<String, Map<String, Double>>> entry : cached.gemstoneSlotCosts().entrySet()) {
            JsonObject slots = new JsonObject();
            entry.getValue().forEach((slot, cost) -> slots.add(slot, toJson(cost)));
            gemstoneSlotCosts.add(entry.getKey(), slots);
        }

        JsonObject root = new JsonObject();
        root.addProperty("version", CACHE_VERSION);
        root.addProperty("sha", cache.sha());
        root.addProperty("checkedAt", cache.checkedAt());
        root.add("recipes", recipes);
        root.add("reforgeStones", reforgeStones);
        root.add("starCosts", starCosts);
        root.add("gemstoneSlotCosts", gemstoneSlotCosts);

        try {
            Files.createDirectories(CACHE_FILE.getParent());
            Path temp = CACHE_FILE.resolveSibling(CACHE_FILE.getFileName() + ".tmp");
            Files.writeString(temp, root.toString(), StandardCharsets.UTF_8);
            Files.move(temp, CACHE_FILE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            XenAddons.LOGGER.warn("Failed to save the NEU repo cache", e);
        }
    }

    private static JsonObject toJson(Map<String, Double> amounts) {
        JsonObject object = new JsonObject();
        amounts.forEach((id, amount) -> object.addProperty(id, amount));
        return object;
    }

    private static JsonObject readObject(JsonObject object, String key) {
        if (object == null || !object.has(key) || !object.get(key).isJsonObject()) return new JsonObject();
        return object.getAsJsonObject(key);
    }

    private static String readString(JsonObject object, String key) {
        if (object == null || !object.has(key)) return null;
        JsonElement value = object.get(key);
        if (value == null || !value.isJsonPrimitive()) return null;
        String string = value.getAsString().trim();
        return string.isEmpty() ? null : string;
    }

    private static double readNumber(JsonObject object, String key, double fallback) {
        if (object == null || !object.has(key)) return fallback;
        JsonElement value = object.get(key);
        if (value == null || !value.isJsonPrimitive()) return fallback;
        try {
            return value.getAsDouble();
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    public record Recipe(double outputCount, Map<String, Double> inputs) {}

    public record ReforgeStone(String stoneId, String name, Map<String, Double> costs) {}

    public record Data(
        Map<String, List<Recipe>> recipes,
        Map<String, ReforgeStone> reforgeStones,
        Map<String, List<Map<String, Double>>> starCosts,
        Map<String, Map<String, Map<String, Double>>> gemstoneSlotCosts
    ) {
        static final Data EMPTY = new Data(Map.of(), Map.of(), Map.of(), Map.of());
    }

    private record Ingredient(String id, double amount) {}

    private record CachedRepo(String sha, long checkedAt, Data data) {}
}
