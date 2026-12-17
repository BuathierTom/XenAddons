package xenus.xenaddons.utils.slayer;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Slayer boss names and the nametag shape Hypixel gives them.
 *
 * Name tables taken from Athen (BSD 3-Clause, Copyright (c) 2025-2026 Starred), themselves
 * derived from SkyblockAPI (MIT). Used with the author's permission.
 */
public final class SlayerTypes {

    // Both the base boss and the tier-5 variant, which carries a different name entirely.
    public static final List<String> BOSS_NAMES = List.of(
            "Revenant Horror", "Atoned Horror",
            "Tarantula Broodfather", "Conjoined Brood",
            "Sven Packmaster",
            "Voidgloom Seraph",
            "Inferno Demonlord",
            "Bloodfiend"
    );

    private static final Pattern OWNER_PATTERN = Pattern.compile("^(?:.*\\s)?(\\w+)['’]s? SLAYER BOSS$", Pattern.CASE_INSENSITIVE);
    private static final Pattern LEGACY_OWNER_PATTERN = Pattern.compile("^Spawned by: *(?:.*\\s)?(\\w+)$");
    private static final Pattern TIMER_PATTERN = Pattern.compile("\\d{1,2}:\\d{2}");

    private SlayerTypes() {
    }

    public static boolean isBossNametag(String plain) {
        return isMobNametag(plain) && containsBossName(plain);
    }

    public static boolean isMobNametag(String plain) {
        if (plain == null) return false;
        String text = plain.trim();
        if (text.isEmpty()) return false;
        return text.startsWith("[Lv") || text.startsWith("☠") || text.endsWith("❤") || text.endsWith("❤ ✯") || text.endsWith(" Hits");
    }

    public static boolean containsBossName(String plain) {
        if (plain == null) return false;
        for (String name : BOSS_NAMES) {
            if (plain.contains(name)) return true;
        }
        return false;
    }

    public static boolean isOwnerTag(String plain) {
        return ownerOf(plain) != null;
    }

    public static String ownerOf(String plain) {
        if (plain == null) return null;
        String text = plain.trim();
        if (text.isEmpty()) return null;

        Matcher matcher = OWNER_PATTERN.matcher(text);
        if (matcher.matches()) return matcher.group(1);

        matcher = LEGACY_OWNER_PATTERN.matcher(text);
        if (matcher.matches()) return matcher.group(1);

        return null;
    }

    public static boolean isTimerTag(String plain) {
        return plain != null && TIMER_PATTERN.matcher(plain).find();
    }

    public static String stripFormatting(String input) {
        if (input == null || input.isEmpty()) return "";
        return input.replaceAll("§[0-9a-fk-orA-FK-OR]", "");
    }

    public static String normalize(String input) {
        return stripFormatting(input).trim().toLowerCase(Locale.ROOT);
    }
}
