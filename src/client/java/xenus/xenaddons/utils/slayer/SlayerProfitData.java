package xenus.xenaddons.utils.slayer;

import java.util.LinkedHashMap;
import java.util.Map;

public final class SlayerProfitData {

    public long spawnCost;
    public long bossesKilled;
    public long uptimeMs;
    public Map<String, TrackedItem> items = new LinkedHashMap<>();

    public static final class TrackedItem {
        public String name;
        public long amount;
        public long timesGained;
    }

    public void addItem(String id, String name, long amount) {
        if (items == null) items = new LinkedHashMap<>();
        TrackedItem item = items.computeIfAbsent(id, key -> new TrackedItem());
        if (name != null && !name.isBlank()) item.name = name;
        item.amount += amount;
        item.timesGained++;
    }
}
