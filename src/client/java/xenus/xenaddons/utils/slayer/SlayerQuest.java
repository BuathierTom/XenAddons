package xenus.xenaddons.utils.slayer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import xenus.xenaddons.features.impl.slayer.SlayerTimeModule;
import xenus.xenaddons.features.impl.slayer.SlayerTrackerModule;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SlayerQuest {

    public interface Listener {
        default void onCategoryChange(String category) {
        }

        default void onQuestComplete(String category, long questDurationMs) {
        }

        default void onBossSlain(String bossName, long timeToKillMs) {
        }

        default void onSpawnCost(double coins) {
        }

        default void onMobKillCoins(double coins) {
        }
    }

    private static final Pattern QUEST_STARTED = Pattern.compile("^SLAYER QUEST STARTED!$");
    private static final Pattern QUEST_COMPLETE = Pattern.compile("^SLAYER QUEST COMPLETE!$");
    private static final Pattern QUEST_FAILED = Pattern.compile("^SLAYER QUEST FAILED!$");
    private static final Pattern BOSS_SLAIN = Pattern.compile("^NICE! SLAYER BOSS SLAIN!$");
    private static final Pattern AUTO_SLAYER_BANK = Pattern.compile("^Took (.+) coins from your bank for auto-slayer\\.\\.\\.$");
    private static final Pattern PURSE = Pattern.compile("^(?:Purse|Piggy): ([\\d,.]+)");
    private static final Pattern SCOREBOARD_NOISE = Pattern.compile("[\\x{10000}-\\x{10FFFF}\\x{2600}-\\x{27BF}]");

    private static final Pattern AREA_LINE = Pattern.compile("^[⏣ф\\x{E000}-\\x{F8FF}]\\s*(.+)$");
    private static final int SCAN_INTERVAL_TICKS = 5;
    private static final String PROGRESS_BOSS = "Slay the boss!";
    private static final String PROGRESS_SLAIN = "Boss slain!";

    private static final long SPAWN_COST_WINDOW_MS = 1_500L;
    private static final long SCREEN_GRACE_MS = 2_000L;
    private static final double MAX_SPAWN_COST = 350_000.0;
    private static final double MAX_MOB_KILL_COINS = 100_000.0;

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private static String category = "";
    private static String lastCategory = "";
    private static String progress = "";
    private static String area = "";
    private static List<String> sidebarLines = List.of();
    private static int ticks = 0;
    private static long questStartedAt = 0L;
    private static long bossSpawnedAt = 0L;
    private static String bossName = "";
    private static double purse = Double.NaN;
    private static long lastScreenAt = 0L;

    private SlayerQuest() {
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(SlayerQuest::tick);

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay || !isWanted()) return;
            onChat(SlayerTypes.stripFormatting(message.getString()).trim());
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            bossSpawnedAt = 0L;
            bossName = "";
            purse = Double.NaN;
        });
    }

    public static void register(Listener listener) {
        LISTENERS.add(listener);
    }

    public static boolean hasActiveQuest() {
        return !category.isEmpty();
    }

    public static String category() {
        return category;
    }

    public static String currentOrLastCategory() {
        return category.isEmpty() ? lastCategory : category;
    }

    private static boolean isWanted() {
        return SlayerTrackerModule.isActive() || SlayerTimeModule.isActive();
    }

    public static String area() {
        return area;
    }

    public static boolean isInSlayerArea() {
        return SlayerTypes.isSlayerArea(category, area);
    }

    public static List<String> debugLines() {
        List<String> lines = new ArrayList<>();
        lines.add("§7Quest: §e" + (category.isEmpty() ? "none" : category));
        lines.add("§7Progress: §e" + (progress.isEmpty() ? "-" : progress));
        lines.add("§7Area: §e" + (area.isEmpty() ? "unknown" : area) + " §7(slayer area: " + (isInSlayerArea() ? "§ayes" : "§cno") + "§7)");
        lines.add("§7Purse: §6" + (Double.isNaN(purse) ? "unknown" : String.format(Locale.US, "%,.0f", purse)));
        lines.add("§7Sidebar (" + sidebarLines.size() + " lines):");
        for (String line : sidebarLines) lines.add("§8- §f" + line);
        return lines;
    }

    private static void tick(Minecraft client) {
        if (!isWanted() || client.level == null || client.player == null) return;

        long now = System.currentTimeMillis();
        if (client.gui.screen() != null) lastScreenAt = now;
        if (ticks++ % SCAN_INTERVAL_TICKS != 0) return;

        sidebarLines = readSidebar(client);
        List<String> tabLines = readTabList(client);

        String newCategory = "";
        String newProgress = "";
        String newArea = "";
        for (String line : sidebarLines) {
            if (newCategory.isEmpty()) {
                String found = SlayerTypes.findQuestCategory(line, false);
                if (found != null) newCategory = found;
            }
            if (line.equals(PROGRESS_BOSS) || line.equals(PROGRESS_SLAIN)) newProgress = line;
            if (newArea.isEmpty()) newArea = areaOf(line);

            Matcher purseMatcher = PURSE.matcher(line);
            if (purseMatcher.find()) updatePurse(parseCoins(purseMatcher.group(1)), now);
        }

        for (String line : tabLines) {
            if (newCategory.isEmpty()) {
                String found = SlayerTypes.findQuestCategory(line, true);
                if (found != null) newCategory = found;
            }
            if (newProgress.isEmpty() && (line.equals(PROGRESS_BOSS) || line.equals(PROGRESS_SLAIN))) newProgress = line;
        }

        area = newArea;
        updateCategory(newCategory);
        updateProgress(newProgress, now);
    }

    private static List<String> readSidebar(Minecraft client) {
        Scoreboard scoreboard = client.level.getScoreboard();
        Objective objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (objective == null) return List.of();

        List<PlayerScoreEntry> entries = new ArrayList<>(scoreboard.listPlayerScores(objective));
        entries.sort((a, b) -> Integer.compare(b.value(), a.value()));

        List<String> lines = new ArrayList<>(entries.size());
        for (PlayerScoreEntry entry : entries) {
            if (entry.isHidden()) continue;
            PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
            String line = team == null
                    ? entry.ownerName().getString()
                    : team.getPlayerPrefix().getString() + entry.ownerName().getString() + team.getPlayerSuffix().getString();
            String clean = clean(line);
            if (!clean.isEmpty()) lines.add(clean);
        }
        return lines;
    }

    private static List<String> readTabList(Minecraft client) {
        if (client.getConnection() == null) return List.of();

        List<String> lines = new ArrayList<>();
        for (PlayerInfo info : client.getConnection().getListedOnlinePlayers()) {
            Component display = info.getTabListDisplayName();
            if (display == null) continue;
            String clean = clean(display.getString());
            if (!clean.isEmpty()) lines.add(clean);
        }
        return lines;
    }

    private static String clean(String line) {
        return SCOREBOARD_NOISE.matcher(SlayerTypes.stripFormatting(line)).replaceAll("").trim();
    }

    private static String areaOf(String line) {
        Matcher matcher = AREA_LINE.matcher(line);
        return matcher.matches() ? matcher.group(1).trim() : "";
    }

    private static void updateCategory(String newCategory) {
        if (newCategory.equals(category)) return;
        category = newCategory;
        if (!category.isEmpty()) lastCategory = category;
        for (Listener listener : LISTENERS) listener.onCategoryChange(category);
    }

    private static void updateProgress(String newProgress, long now) {
        if (newProgress.equals(progress)) return;
        progress = newProgress;

        if (progress.equals(PROGRESS_BOSS)) markBossSpawned(category, now);
        else if (progress.equals(PROGRESS_SLAIN)) markBossSlain(now);
    }

    private static void onChat(String message) {
        long now = System.currentTimeMillis();

        if (QUEST_STARTED.matcher(message).matches()) {
            questStartedAt = now;
            bossSpawnedAt = 0L;
            bossName = "";
            return;
        }

        if (QUEST_COMPLETE.matcher(message).matches()) {
            markBossSlain(now);
            long duration = questStartedAt > 0L ? now - questStartedAt : -1L;
            questStartedAt = 0L;
            String completed = currentOrLastCategory();
            for (Listener listener : LISTENERS) listener.onQuestComplete(completed, duration);
            return;
        }

        if (QUEST_FAILED.matcher(message).matches()) {
            questStartedAt = 0L;
            bossSpawnedAt = 0L;
            bossName = "";
            return;
        }

        if (BOSS_SLAIN.matcher(message).matches()) {
            markBossSlain(now);
            return;
        }

        Matcher spawn = SlayerTypes.BOSS_SPAWN_PATTERN.matcher(message);
        if (spawn.matches()) {
            markBossSpawned(spawn.group(1).trim(), now);
            return;
        }

        Matcher bank = AUTO_SLAYER_BANK.matcher(message);
        if (bank.matches()) {
            double cost = parseCoins(bank.group(1));
            if (cost > 0.0) {
                for (Listener listener : LISTENERS) listener.onSpawnCost(cost);
            }
        }
    }

    private static void markBossSpawned(String name, long now) {
        if (bossSpawnedAt != 0L) return;
        bossSpawnedAt = now;
        bossName = name == null ? "" : name;
    }

    private static void markBossSlain(long now) {
        if (bossSpawnedAt == 0L) return;
        long timeToKill = now - bossSpawnedAt;
        String name = !category.isEmpty() ? category : (bossName.isEmpty() ? lastCategory : bossName);
        bossSpawnedAt = 0L;
        bossName = "";
        if (name.isEmpty()) return;
        for (Listener listener : LISTENERS) listener.onBossSlain(name, timeToKill);
    }

    private static void updatePurse(double value, long now) {
        if (Double.isNaN(value)) return;
        if (Double.isNaN(purse)) {
            purse = value;
            return;
        }

        double diff = value - purse;
        if (diff == 0.0) return;
        purse = value;

        if (diff < 0.0) {
            if (now - questStartedAt < SPAWN_COST_WINDOW_MS && -diff <= MAX_SPAWN_COST) {
                for (Listener listener : LISTENERS) listener.onSpawnCost(-diff);
            }
            return;
        }

        if (diff == 1.0 || diff >= MAX_MOB_KILL_COINS) return;
        if (Minecraft.getInstance().gui.screen() != null || now - lastScreenAt < SCREEN_GRACE_MS) return;
        for (Listener listener : LISTENERS) listener.onMobKillCoins(diff);
    }

    public static double parseCoins(String text) {
        if (text == null) return Double.NaN;
        String value = text.trim().replace(",", "").toLowerCase(Locale.ROOT);
        if (value.isEmpty()) return Double.NaN;

        double multiplier = 1.0;
        char suffix = value.charAt(value.length() - 1);
        if (suffix == 'k') multiplier = 1_000.0;
        else if (suffix == 'm') multiplier = 1_000_000.0;
        else if (suffix == 'b') multiplier = 1_000_000_000.0;
        if (multiplier != 1.0) value = value.substring(0, value.length() - 1);

        try {
            return Double.parseDouble(value) * multiplier;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
