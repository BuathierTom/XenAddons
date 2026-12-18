package xenus.xenaddons.utils.slayer;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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

    private static final Pattern FORMATTING_CODE = Pattern.compile("§.");

    public static final Pattern BOSS_SPAWN_PATTERN = Pattern.compile("^SLAYER BOSS! (?:The|An?) (.+) spawned!$");

    private static final Pattern QUEST_CATEGORY_PATTERN = Pattern.compile(
            "(Revenant Horror|Atoned Horror|Tarantula Broodfather|Conjoined Brood|Sven Packmaster|Voidgloom Seraph|Inferno Demonlord|Riftstalker Bloodfiend|Bloodfiend)(?:\\s+(?:Tier\\s+)?([IVX]+|\\d+))?\\b");

    private static final List<String> REVENANT_AREAS = List.of("graveyard", "revenant cave", "crypts");
    private static final List<String> TARANTULA_AREAS = List.of("spider mound", "arachne's burrow", "arachne's sanctuary", "burning desert");
    private static final List<String> SVEN_AREAS = List.of("ruins", "howling cave", "soul cave", "spirit cave", "restless cave");
    private static final List<String> VOIDGLOOM_AREAS = List.of("void sepulture", "zealot bruiser hideout", "the end", "void slate");
    private static final List<String> INFERNO_AREAS = List.of("stronghold", "the wasteland", "smoldering tomb");
    private static final List<String> VAMPIRE_AREAS = List.of("stillgore chateau", "oubliette");

    private static final Map<String, List<String>> AREAS_BY_BOSS = Map.of(
            "Revenant Horror", REVENANT_AREAS,
            "Atoned Horror", REVENANT_AREAS,
            "Tarantula Broodfather", TARANTULA_AREAS,
            "Conjoined Brood", TARANTULA_AREAS,
            "Sven Packmaster", SVEN_AREAS,
            "Voidgloom Seraph", VOIDGLOOM_AREAS,
            "Inferno Demonlord", INFERNO_AREAS,
            "Bloodfiend", VAMPIRE_AREAS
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

    public static String findQuestCategory(String plain, boolean requireTier) {
        if (plain == null || plain.isEmpty()) return null;
        Matcher matcher = QUEST_CATEGORY_PATTERN.matcher(plain);
        if (!matcher.find()) return null;
        String tier = matcher.group(2);
        if (tier == null) return requireTier ? null : matcher.group(1);
        return matcher.group(1) + " " + tier;
    }

    public static boolean isSlayerArea(String category, String area) {
        if (category == null || area == null || area.isBlank()) return false;
        String normalized = Normalizer.normalize(area, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .trim()
                .toLowerCase(Locale.ROOT);

        for (Map.Entry<String, List<String>> entry : AREAS_BY_BOSS.entrySet()) {
            if (category.contains(entry.getKey())) return entry.getValue().contains(normalized);
        }
        return false;
    }

    public static boolean isTimerTag(String plain) {
        return plain != null && TIMER_PATTERN.matcher(plain).find();
    }

    public static String stripFormatting(String input) {
        if (input == null || input.isEmpty()) return "";
        return FORMATTING_CODE.matcher(input).replaceAll("");
    }

    public static String normalize(String input) {
        return stripFormatting(input).trim().toLowerCase(Locale.ROOT);
    }
}
