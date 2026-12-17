package xenus.xenaddons.features.impl.slayer;

import java.util.regex.Pattern;

public class SlayerMiniBossAlertModule extends SlayerAlertModule {

    private static final Pattern SPAWN_PATTERN = Pattern.compile("^MINIBOSS! (?:An?|The) (.+) spawned!$");

    public SlayerMiniBossAlertModule() {
        super("Mini-Boss Alert", "Alerts when a slayer mini-boss spawns",
                "&6Mini-Boss!", 165.0f, 3.0f);

        alertOnChat(SPAWN_PATTERN);
    }
}
