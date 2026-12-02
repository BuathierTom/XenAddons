package xenus.xenaddons.features.impl.dungeons;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import xenus.xenaddons.features.Category;
import xenus.xenaddons.features.Module;
import xenus.xenaddons.hud.HudElement;
import xenus.xenaddons.settings.BooleanSetting;
import xenus.xenaddons.settings.ColorSetting;
import xenus.xenaddons.utils.ChatUtils;
import xenus.xenaddons.utils.DungeonUtils;

import java.util.Locale;

public class StormTimerModule extends Module {
    private static final String STORM_START = "[BOSS] Storm: Pathetic Maxor, just like expected.";
    private static final String STORM_END = "[BOSS] Goldor: Who dares trespass into my domain?";
    private static final String PREFIX = "Storm: ";
    private static final int PREFIX_COLOR = 0xFF55FFFF;
    private static final long FINAL_DISPLAY_NANOS = 2_000_000_000L;
    private static final long NANOS_PER_CENTISECOND = 10_000_000L;
    private static final long EXAMPLE_NANOS = 34_230_000_000L;

    private final BooleanSetting showPrefix = new BooleanSetting("Storm Prefix", true);
    private final ColorSetting timerColor = new ColorSetting("Timer Color", 0xFFFFFFFF);
    private final BooleanSetting chatMessage = new BooleanSetting("Chat Message", true);

    private long startNanos = -1L;
    private long endNanos = -1L;

    public StormTimerModule() {
        super("Storm Timer", "Shows a live timer of the Storm phase in F7/M7", Category.DUNGEON);

        this.registerSetting(showPrefix);
        this.registerSetting(timerColor);
        this.registerSetting(chatMessage);

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay || !this.isEnabled()) return;
            handleChat(message.getString());
        });

        ClientReceiveMessageEvents.GAME_CANCELED.register((message, overlay) -> {
            if (overlay || !this.isEnabled()) return;
            handleChat(message.getString());
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (startNanos < 0L) return;
            if (!this.isEnabled() || client.level == null || !DungeonUtils.inDungeon()) {
                reset();
                return;
            }
            if (endNanos >= 0L && System.nanoTime() - endNanos > FINAL_DISPLAY_NANOS) reset();
        });

        hudElement("Storm Timer", this::render)
            .visibleWhen(() -> startNanos >= 0L)
            .centered()
            .defaults(HudElement.CENTER, 50.0f, 1.5f);
    }

    private void handleChat(String rawMessage) {
        if (rawMessage == null || !DungeonUtils.inDungeon()) return;
        String clean = rawMessage.replaceAll("§[0-9a-fk-or]", "").trim();

        if (STORM_START.equals(clean)) {
            startNanos = System.nanoTime();
            endNanos = -1L;
        } else if (STORM_END.equals(clean) && startNanos >= 0L && endNanos < 0L) {
            endNanos = System.nanoTime();
            if (chatMessage.getValue()) ChatUtils.info("Storm took §b" + formatTime(endNanos - startNanos));
        }
    }

    private HudElement.Size render(GuiGraphicsExtractor context, boolean example) {
        String time = getTimeText(example);
        if (time.isEmpty()) return HudElement.Size.NONE;

        Font font = mc.font;
        String prefix = showPrefix.getValue() ? PREFIX : "";
        int prefixWidth = font.width(prefix);
        int width = prefixWidth + font.width(time);
        int x = -width / 2;

        if (!prefix.isEmpty()) context.text(font, prefix, x, 0, PREFIX_COLOR);
        context.text(font, time, x + prefixWidth, 0, timerColor.getValue());
        return new HudElement.Size(width, font.lineHeight);
    }

    private String getTimeText(boolean example) {
        if (example) return formatTime(EXAMPLE_NANOS);
        if (startNanos < 0L) return "";
        long end = endNanos >= 0L ? endNanos : System.nanoTime();
        return formatTime(end - startNanos);
    }

    private static String formatTime(long nanos) {
        long centiseconds = Math.max(0L, nanos) / NANOS_PER_CENTISECOND;
        return String.format(Locale.ROOT, "%d,%02ds", centiseconds / 100, centiseconds % 100);
    }

    private void reset() {
        startNanos = -1L;
        endNanos = -1L;
    }

    @Override
    public void onDisable() {
        reset();
    }
}
