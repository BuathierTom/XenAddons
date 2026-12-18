package xenus.xenaddons.features.impl.slayer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import xenus.xenaddons.features.Category;
import xenus.xenaddons.features.Module;
import xenus.xenaddons.features.ModuleManager;
import xenus.xenaddons.settings.BooleanSetting;
import xenus.xenaddons.utils.ChatUtils;
import xenus.xenaddons.utils.slayer.SlayerQuest;
import xenus.xenaddons.utils.slayer.SlayerStorage;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SlayerTimeModule extends Module {

    private final BooleanSetting timeToKill = new BooleanSetting("Time to Kill", true);
    private final BooleanSetting personalBests = new BooleanSetting("Personal Bests", false);
    private final BooleanSetting questComplete = new BooleanSetting("Quest Complete", true);
    private final BooleanSetting compact = new BooleanSetting("Compact Messages", false);

    private final List<String> pendingMessages = new ArrayList<>();

    public SlayerTimeModule() {
        super("Slayer Time", "Sends the time to kill your slayer boss and your personal bests in chat", Category.SLAYER);

        this.registerSetting(timeToKill);
        this.registerSetting(personalBests);
        this.registerSetting(questComplete);
        this.registerSetting(compact);

        SlayerQuest.register(new SlayerQuest.Listener() {
            @Override
            public void onBossSlain(String bossName, long timeToKillMs) {
                if (isEnabled()) onBossKilled(bossName, timeToKillMs);
            }

            @Override
            public void onQuestComplete(String category, long questDurationMs) {
                if (!isEnabled() || !questComplete.getValue() || questDurationMs <= 0L) return;
                String duration = formatDuration(questDurationMs, false);
                pendingMessages.add(compact.getValue()
                        ? "Quest took §b" + duration + "§e in total."
                        : "Slayer quest took §b" + duration + "§e to complete.");
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (pendingMessages.isEmpty()) return;
            for (String message : pendingMessages) ChatUtils.info(message);
            pendingMessages.clear();
        });
    }

    public static boolean isActive() {
        SlayerTimeModule module = ModuleManager.getModule(SlayerTimeModule.class);
        return module != null && module.isEnabled();
    }

    private void onBossKilled(String bossName, long timeToKillMs) {
        boolean shortMessages = compact.getValue();
        String boss = "§6" + bossName;
        String time = formatSeconds(timeToKillMs);

        Long currentPb = SlayerStorage.personalBest(bossName);
        boolean newPb = currentPb == null || timeToKillMs / 100L < currentPb / 100L;
        if (newPb) SlayerStorage.setPersonalBest(bossName, timeToKillMs);

        List<String> parts = new ArrayList<>(2);
        boolean showTime = timeToKill.getValue();
        if (showTime) {
            parts.add(shortMessages
                    ? boss + " §etook §b" + time
                    : "It took §b" + time + "§e to kill " + boss);
        }

        if (personalBests.getValue()) {
            String pb = currentPb == null ? null : formatDuration(currentPb, true);
            parts.add(showTime
                    ? personalBestSuffix(shortMessages, newPb, pb, time)
                    : personalBestMessage(shortMessages, newPb, pb, time, boss));
        }

        if (!parts.isEmpty()) pendingMessages.add(String.join(" §7| ", parts));
    }

    private static String personalBestSuffix(boolean shortMessages, boolean newPb, String pb, String time) {
        if (newPb && pb == null) return shortMessages ? "§e§lNEW PB!" : "§e§lNEW PERSONAL BEST!";
        if (newPb) {
            return shortMessages
                    ? "§e§lNEW PB! §c" + pb + " §e-> §a" + time
                    : "§e§lNEW PERSONAL BEST! §7(Previous " + pb + ")";
        }
        return shortMessages ? "§ePB: §6" + pb : "§ePersonal best: §6" + pb;
    }

    private static String personalBestMessage(boolean shortMessages, boolean newPb, String pb, String time, String boss) {
        if (newPb && pb == null) {
            return shortMessages
                    ? "§e§lNEW PB! " + boss + " §ein §a" + time
                    : "§e§lNEW PERSONAL BEST! §a" + time + " §efor " + boss;
        }
        if (newPb) {
            return shortMessages
                    ? "§e§lNEW PB! " + boss + " §ein §c" + pb + " §e-> §a" + time
                    : "§e§lNEW PERSONAL BEST! §a" + time + " §7(Previous " + pb + ") §efor " + boss;
        }
        return shortMessages
                ? boss + " §ePB: §6" + pb
                : boss + " §ePersonal best: §6" + pb;
    }

    private static String formatSeconds(long millis) {
        return String.format(Locale.US, "%d.%ds", millis / 1_000L, (millis % 1_000L) / 100L);
    }

    private static String formatDuration(long millis, boolean showTenths) {
        long hours = millis / 3_600_000L;
        long minutes = (millis / 60_000L) % 60L;
        long seconds = (millis / 1_000L) % 60L;
        long tenths = (millis % 1_000L) / 100L;

        StringBuilder out = new StringBuilder();
        if (hours > 0L) out.append(hours).append("h ");
        if (minutes > 0L) out.append(minutes).append("m ");
        if (seconds > 0L || out.isEmpty()) {
            out.append(seconds);
            if (showTenths) out.append('.').append(tenths);
            out.append('s');
        }
        return out.toString().trim();
    }
}
