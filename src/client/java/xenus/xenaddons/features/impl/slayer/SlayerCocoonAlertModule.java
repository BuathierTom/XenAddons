package xenus.xenaddons.features.impl.slayer;

import xenus.xenaddons.settings.BooleanSetting;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Alerts on "CAUGHT! You cocooned a <mob>!", with an optional party announce naming the mob. */
public class SlayerCocoonAlertModule extends SlayerAlertModule {

    private static final Pattern COCOON_PATTERN = Pattern.compile("^CAUGHT! You cocooned a (.+)!$");
    // Hypixel throttles chat; never let a burst of catches turn into a burst of party messages.
    private static final long PARTY_COOLDOWN_MS = 3_000L;

    private final BooleanSetting announceInParty = new BooleanSetting("Announce in party chat", false);

    private long lastPartyAnnounceAt = 0L;

    public SlayerCocoonAlertModule() {
        super("Cocoon Alert", "Alerts when you cocoon a slayer mob",
                "&cCocoon!", 190.0f, 3.0f);

        this.registerSetting(announceInParty);

        alertOnChat(COCOON_PATTERN, this::onCocoon);
    }

    private void onCocoon(Matcher matcher) {
        if (!announceInParty.getValue()) return;

        long now = System.currentTimeMillis();
        if (now - lastPartyAnnounceAt < PARTY_COOLDOWN_MS) return;
        lastPartyAnnounceAt = now;
        announce(matcher.group(1).trim());
    }

    private void announce(String mobName) {
        if (mc.player == null || mc.player.connection == null) return;
        mc.player.connection.sendCommand("pc " + mobName + " cocooned!");
    }
}
