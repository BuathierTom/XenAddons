package xenus.xenaddons.features.impl.slayer;

import xenus.xenaddons.utils.slayer.SlayerTypes;

public class SlayerBossAlertModule extends SlayerAlertModule {

    public SlayerBossAlertModule() {
        super("Boss Alert", "Alerts when your slayer boss spawns",
                "&cBoss!", 140.0f, 3.0f);

        alertOnChat(SlayerTypes.BOSS_SPAWN_PATTERN);
    }
}
