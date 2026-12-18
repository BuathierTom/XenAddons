package xenus.xenaddons.features.impl.slayer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import xenus.xenaddons.features.Category;
import xenus.xenaddons.features.Module;
import xenus.xenaddons.features.ModuleManager;
import xenus.xenaddons.hud.HudRender;
import xenus.xenaddons.settings.ActionSetting;
import xenus.xenaddons.settings.BooleanSetting;
import xenus.xenaddons.settings.ModeSetting;
import xenus.xenaddons.settings.NumberSetting;
import xenus.xenaddons.utils.ChatUtils;
import xenus.xenaddons.utils.HypixelItemManager;
import xenus.xenaddons.utils.ItemPriceManager;
import xenus.xenaddons.utils.slayer.SlayerItemGains;
import xenus.xenaddons.utils.slayer.SlayerProfitData;
import xenus.xenaddons.utils.slayer.SlayerQuest;
import xenus.xenaddons.utils.slayer.SlayerStorage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

public class SlayerTrackerModule extends Module {

    private static final String COINS_ID = "SKYBLOCK_COIN";
    private static final String COINS_NAME = "§6Mob Kill Coins";
    private static final String MODE_TOTAL = "Total";
    private static final String MODE_SESSION = "Session";
    private static final String PRICE_INSTANT_SELL = "Instant Sell";
    private static final String PRICE_SELL_OFFER = "Sell Offer";
    private static final String PRICE_NPC = "NPC";
    private static final long ACTIVITY_WINDOW_MS = 180_000L;
    private static final long PENDING_SPAWN_COST_MS = 10_000L;
    private static final long RESET_CONFIRM_MS = 5_000L;
    private static final long LINES_REFRESH_MS = 250L;

    private static final List<String> PREVIEW_LINES = List.of(
            "§e§lInferno Demonlord IV Profit Tracker",
            " §7128x §9Derelict Ashe§7: §6640K",
            " §73x §5Archfiend Dice§7: §6450K",
            " §7214x §6Mob Kill Coins§7: §6230K",
            " §7Slayer Spawn Costs: §c-1.8M",
            "§7Bosses killed: §e12",
            "§eTotal Profit: §6-480,000 coins",
            "§7Profit per boss: §c-40K"
    );

    private final ModeSetting displayMode = new ModeSetting("Display Mode", MODE_TOTAL, MODE_TOTAL, MODE_SESSION);
    private final ModeSetting priceSource = new ModeSetting("Price Source", PRICE_INSTANT_SELL, PRICE_INSTANT_SELL, PRICE_SELL_OFFER, PRICE_NPC);
    private final NumberSetting itemsShown = new NumberSetting("Items Shown", 8.0, 1.0, 30.0, 1.0);
    private final BooleanSetting showRates = new BooleanSetting("Show Rates", true);
    private final BooleanSetting onlyInSlayerArea = new BooleanSetting("Only In Slayer Area", true);
    private final ActionSetting resetSession = new ActionSetting("Reset Session", this::resetSession);
    private final ActionSetting resetTotal = new ActionSetting("Reset Total", this::resetTotal);

    private final Map<String, SlayerProfitData> session = new HashMap<>();

    private double pendingSpawnCost = 0.0;
    private long pendingSpawnCostAt = 0L;
    private long lastActivityAt = 0L;
    private long lastTickAt = 0L;
    private long resetConfirmUntil = 0L;
    private List<String> cachedLines = List.of();
    private long cachedLinesAt = 0L;

    public SlayerTrackerModule() {
        super("Slayer Tracker", "Tracks the profit and the bosses killed for each slayer", Category.SLAYER);

        this.registerSetting(displayMode);
        this.registerSetting(priceSource);
        this.registerSetting(itemsShown);
        this.registerSetting(showRates);
        this.registerSetting(onlyInSlayerArea);
        this.registerSetting(resetSession);
        this.registerSetting(resetTotal);

        SlayerQuest.register(new SlayerQuest.Listener() {
            @Override
            public void onCategoryChange(String category) {
                if (category.isEmpty() || pendingSpawnCost <= 0.0) return;
                if (System.currentTimeMillis() - pendingSpawnCostAt <= PENDING_SPAWN_COST_MS) {
                    long cost = Math.round(pendingSpawnCost);
                    modify(category, data -> data.spawnCost -= cost);
                }
                pendingSpawnCost = 0.0;
            }

            @Override
            public void onSpawnCost(double coins) {
                if (!isEnabled()) return;
                String category = SlayerQuest.category();
                if (category.isEmpty()) {
                    pendingSpawnCost += coins;
                    pendingSpawnCostAt = System.currentTimeMillis();
                    return;
                }
                long cost = Math.round(coins);
                modify(category, data -> data.spawnCost -= cost);
            }

            @Override
            public void onMobKillCoins(double coins) {
                if (!isEnabled() || !isTrackingDrops()) return;
                long amount = Math.round(coins);
                modify(SlayerQuest.category(), data -> data.addItem(COINS_ID, COINS_NAME, amount));
            }

            @Override
            public void onQuestComplete(String category, long questDurationMs) {
                if (!isEnabled() || category.isEmpty()) return;
                modify(category, data -> data.bossesKilled++);
            }
        });

        SlayerItemGains.register((id, name, amount) -> {
            if (!isEnabled() || !isTrackingDrops()) return;
            modify(SlayerQuest.category(), data -> data.addItem(id, name, amount));
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> tick());

        hudElement("Slayer Tracker", (context, example) ->
                HudRender.lines(context, example ? PREVIEW_LINES : displayLines(), 0xFFFFFFFF))
                .visibleWhen(this::isTrackingDrops)
                .defaults(10.0f, 60.0f, 1.0f);
    }

    public static boolean isActive() {
        SlayerTrackerModule module = ModuleManager.getModule(SlayerTrackerModule.class);
        return module != null && module.isEnabled();
    }

    private void tick() {
        long now = System.currentTimeMillis();
        long elapsed = lastTickAt == 0L ? 0L : Math.min(now - lastTickAt, 1_000L);
        lastTickAt = now;
        if (!isEnabled()) return;

        ItemPriceManager.requestRefreshIfNeeded();

        if (!isTrackingDrops() || now - lastActivityAt > ACTIVITY_WINDOW_MS || elapsed <= 0L) return;
        String category = SlayerQuest.category();
        SlayerStorage.profit(category).uptimeMs += elapsed;
        session.computeIfAbsent(category, key -> new SlayerProfitData()).uptimeMs += elapsed;
        SlayerStorage.markDirty();
    }

    private void modify(String category, Consumer<SlayerProfitData> change) {
        if (category == null || category.isEmpty()) return;
        change.accept(SlayerStorage.profit(category));
        change.accept(session.computeIfAbsent(category, key -> new SlayerProfitData()));
        SlayerStorage.markDirty();
        lastActivityAt = System.currentTimeMillis();
        cachedLinesAt = 0L;
    }

    private boolean isTrackingDrops() {
        if (!SlayerQuest.hasActiveQuest()) return false;
        return !onlyInSlayerArea.getValue() || SlayerQuest.isInSlayerArea();
    }

    private List<String> displayLines() {
        long now = System.currentTimeMillis();
        if (now - cachedLinesAt < LINES_REFRESH_MS) return cachedLines;
        cachedLinesAt = now;

        String category = SlayerQuest.category();
        if (category.isEmpty()) {
            cachedLines = List.of();
            return cachedLines;
        }

        boolean sessionMode = MODE_SESSION.equals(displayMode.getValue());
        SlayerProfitData data = sessionMode
                ? session.computeIfAbsent(category, key -> new SlayerProfitData())
                : SlayerStorage.profit(category);
        cachedLines = buildLines(category, data, sessionMode ? MODE_SESSION : MODE_TOTAL);
        return cachedLines;
    }

    private record Row(String text, double value) {
    }

    private List<String> buildLines(String category, SlayerProfitData data, String mode) {
        List<String> lines = new ArrayList<>();
        lines.add("§e§l" + category + " Profit Tracker");

        List<Row> rows = new ArrayList<>();
        double profit = 0.0;
        if (data.items != null) {
            for (Map.Entry<String, SlayerProfitData.TrackedItem> entry : data.items.entrySet()) {
                SlayerProfitData.TrackedItem item = entry.getValue();
                boolean coins = COINS_ID.equals(entry.getKey());
                double value = pricePer(entry.getKey()) * item.amount;
                profit += value;

                long shownAmount = coins ? item.timesGained : item.amount;
                String name = item.name == null || item.name.isBlank() ? "§f" + entry.getKey() : item.name;
                rows.add(new Row(" §7" + separators(shownAmount) + "x " + name + "§7: §6" + ItemPriceManager.formatCoins(value), value));
            }
        }

        rows.sort((a, b) -> Double.compare(b.value(), a.value()));
        int limit = itemsShown.getValue().intValue();
        for (int i = 0; i < rows.size() && i < limit; i++) lines.add(rows.get(i).text());
        if (rows.size() > limit) lines.add(" §8+" + (rows.size() - limit) + " more");

        lines.add(" §7Slayer Spawn Costs: §c" + ItemPriceManager.formatCoins(data.spawnCost));
        profit += data.spawnCost;

        lines.add("§7Bosses killed: §e" + separators(data.bossesKilled));

        String profitColor = profit < 0.0 ? "§c" : "§6";
        lines.add("§e" + mode + " Profit: " + profitColor + separators(Math.round(profit)) + " coins");

        if (showRates.getValue()) {
            if (data.bossesKilled > 0L) {
                lines.add("§7Profit per boss: " + profitColor + ItemPriceManager.formatCoins(profit / data.bossesKilled));
            }
            if (data.uptimeMs >= 60_000L) {
                double hours = data.uptimeMs / 3_600_000.0;
                lines.add("§7Profit per hour: " + profitColor + ItemPriceManager.formatCoins(profit / hours));
                if (data.bossesKilled > 0L) {
                    lines.add("§7Bosses per hour: §e" + String.format(Locale.US, "%.1f", data.bossesKilled / hours));
                }
            }
        }

        return lines;
    }

    private double pricePer(String id) {
        if (COINS_ID.equals(id)) return 1.0;

        Double npcPrice = HypixelItemManager.npcPrice(id);
        double npc = npcPrice == null ? 0.0 : npcPrice;
        if (PRICE_NPC.equals(priceSource.getValue())) return npc;

        return Math.max(marketPrice(id), npc);
    }

    private double marketPrice(String id) {
        ItemPriceManager.BazaarPrice bazaar = ItemPriceManager.getBazaarPrice(id);
        if (bazaar != null) {
            boolean sellOffer = PRICE_SELL_OFFER.equals(priceSource.getValue());
            Double first = sellOffer ? bazaar.buy() : bazaar.sell();
            Double second = sellOffer ? bazaar.instaBuy() : bazaar.instaSell();
            if (first != null && first > 0.0) return first;
            if (second != null && second > 0.0) return second;
        }

        Double lowestBin = ItemPriceManager.getLowestBin(id);
        return lowestBin == null ? 0.0 : lowestBin;
    }

    private void resetSession() {
        String category = SlayerQuest.currentOrLastCategory();
        if (category.isEmpty()) {
            ChatUtils.error("No slayer quest found. Start the slayer you want to reset first.");
            return;
        }
        session.remove(category);
        cachedLinesAt = 0L;
        ChatUtils.success("Reset the session data of " + category + ".");
    }

    private void resetTotal() {
        String category = SlayerQuest.currentOrLastCategory();
        if (category.isEmpty()) {
            ChatUtils.error("No slayer quest found. Start the slayer you want to reset first.");
            return;
        }

        long now = System.currentTimeMillis();
        if (now > resetConfirmUntil) {
            resetConfirmUntil = now + RESET_CONFIRM_MS;
            ChatUtils.warning("Click Reset Total again within 5 seconds to erase all " + category + " data.");
            return;
        }

        resetConfirmUntil = 0L;
        SlayerStorage.resetProfit(category);
        session.remove(category);
        cachedLinesAt = 0L;
        ChatUtils.success("Reset all the data of " + category + ".");
    }

    private static String separators(long value) {
        return String.format(Locale.US, "%,d", value);
    }
}
