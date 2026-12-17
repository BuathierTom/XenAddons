package xenus.xenaddons.features.impl.slayer;

import java.util.regex.Pattern;

public class SlayerBossAlertModule extends SlayerAlertModule {

    private static final Pattern SPAWN_PATTERN = Pattern.compile("^SLAYER BOSS! (?:The|An?) (.+) spawned!$");

    public SlayerBossAlertModule() {
        super("Boss Alert", "Alerts when your slayer boss spawns",
                "&cBoss!", 140.0f, 3.0f);

        alertOnChat(SPAWN_PATTERN);
    }
}
