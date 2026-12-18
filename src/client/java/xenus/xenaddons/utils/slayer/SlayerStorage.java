package xenus.xenaddons.utils.slayer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import xenus.xenaddons.XenAddons;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SlayerStorage {

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("xenaddons").resolve("slayer.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final long SAVE_INTERVAL_MS = 30_000L;

    private static Root root = new Root();
    private static boolean dirty = false;
    private static long lastSaveAt = 0L;

    private static final class Root {
        Map<String, SlayerProfitData> profit = new LinkedHashMap<>();
        Map<String, Long> personalBests = new LinkedHashMap<>();
    }

    private SlayerStorage() {
    }

    public static void init() {
        load();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (dirty && System.currentTimeMillis() - lastSaveAt >= SAVE_INTERVAL_MS) save();
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            if (dirty) save();
        });
    }

    public static SlayerProfitData profit(String category) {
        return root.profit.computeIfAbsent(category, key -> new SlayerProfitData());
    }

    public static void resetProfit(String category) {
        root.profit.remove(category);
        markDirty();
    }

    public static Long personalBest(String boss) {
        return root.personalBests.get(boss);
    }

    public static void setPersonalBest(String boss, long timeMs) {
        root.personalBests.put(boss, timeMs);
        markDirty();
    }

    public static void markDirty() {
        dirty = true;
    }

    private static void load() {
        if (!Files.exists(FILE)) return;

        try {
            Root loaded = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), Root.class);
            if (loaded == null) return;
            if (loaded.profit == null) loaded.profit = new LinkedHashMap<>();
            if (loaded.personalBests == null) loaded.personalBests = new LinkedHashMap<>();
            root = loaded;
        } catch (Exception e) {
            XenAddons.LOGGER.warn("Failed to load slayer data", e);
        }
    }

    private static void save() {
        dirty = false;
        lastSaveAt = System.currentTimeMillis();

        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            XenAddons.LOGGER.warn("Failed to save slayer data", e);
        }
    }
}
