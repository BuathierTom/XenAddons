package xenus.xenaddons.utils;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ItemUpgradeValue {
    private static final Pattern FORMATTING_PATTERN = Pattern.compile("(?i)§[0-9A-FK-OR]");
    private static final Pattern RARITY_PATTERN = Pattern.compile(
        "\\b(VERY SPECIAL|SPECIAL|ULTIMATE|SUPREME|ADMIN|DIVINE|MYTHIC|LEGENDARY|EPIC|RARE|UNCOMMON|COMMON)\\b"
    );
    private static final List<String> RARITIES = List.of(
        "COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE", "SUPREME", "SPECIAL", "VERY_SPECIAL", "ULTIMATE", "ADMIN"
    );
    private static final int MYTHIC_INDEX = RARITIES.indexOf("MYTHIC");

    private static final Set<String> GEMSTONE_TYPES = Set.of(
        "RUBY", "AMETHYST", "JADE", "SAPPHIRE", "AMBER", "TOPAZ", "JASPER", "OPAL", "AQUAMARINE", "CITRINE", "ONYX", "PERIDOT"
    );
    private static final Set<String> GEMSTONE_QUALITIES = Set.of("ROUGH", "FLAWED", "FINE", "FLAWLESS", "PERFECT");
    private static final String[] MASTER_STARS = {
        "FIRST_MASTER_STAR", "SECOND_MASTER_STAR", "THIRD_MASTER_STAR", "FOURTH_MASTER_STAR", "FIFTH_MASTER_STAR"
    };
    private static final Pattern KUUDRA_ARMOR_PATTERN = Pattern.compile(
        "^(?:(HOT|BURNING|FIERY|INFERNAL)_)?(?:AURORA|CRIMSON|TERROR|HOLLOW|FERVOR)_(?:HELMET|CHESTPLATE|LEGGINGS|BOOTS)$"
    );
    private static final List<String> KUUDRA_TIERS = List.of("", "HOT", "BURNING", "FIERY", "INFERNAL");
    private static final Map<String, Map<String, Double>> KUUDRA_PRESTIGE_COSTS = Map.of(
        "HOT", Map.of("ESSENCE_CRIMSON", 150.0, "KUUDRA_TEETH", 10.0, "SKYBLOCK_COIN", 2_000_000.0),
        "BURNING", Map.of("ESSENCE_CRIMSON", 800.0, "KUUDRA_TEETH", 20.0, "SKYBLOCK_COIN", 5_000_000.0),
        "FIERY", Map.of("ESSENCE_CRIMSON", 4_500.0, "KUUDRA_TEETH", 50.0, "SKYBLOCK_COIN", 10_000_000.0),
        "INFERNAL", Map.of("ESSENCE_CRIMSON", 25_500.0, "KUUDRA_TEETH", 80.0, "SKYBLOCK_COIN", 20_000_000.0)
    );
    private static final String[] DRILL_PARTS = {"drill_part_upgrade_module", "drill_part_engine", "drill_part_fuel_tank"};
    private static final String[] ROD_PARTS = {"line", "hook", "sinker"};

    private static final Set<String> STACKING_ENCHANTS = Set.of(
        "absorb", "compact", "cultivating", "expertise", "hecatomb", "champion", "toxophilite"
    );
    private static final Set<String> ONLY_TIER_ONE_ENCHANTS = Set.of(
        "ultimate_chimera", "ultimate_fatal_tempo", "ultimate_flash", "divine_gift", "ice_cold"
    );
    private static final Set<String> ONLY_TIER_FIVE_ENCHANTS = Set.of(
        "ferocious_mana", "hardened_mana", "mana_vampire", "strong_mana"
    );
    private static final Map<String, AlwaysActiveEnchant> ALWAYS_ACTIVE_ENCHANTS = Map.of(
        "scavenger", new AlwaysActiveEnchant(5, Set.of(
            "CRYPT_DREADLORD_SWORD", "ZOMBIE_SOLDIER_CUTLASS", "CONJURING_SWORD", "EARTH_SHARD",
            "ZOMBIE_KNIGHT_SWORD", "SILENT_DEATH", "ZOMBIE_COMMANDER_WHIP", "ICE_SPRAY_WAND"
        )),
        "replenish", new AlwaysActiveEnchant(1, Set.of("ADVANCED_GARDENING_HOE", "ADVANCED_GARDENING_AXE"))
    );
    private static final List<Endcap> TURBO_ENDCAPS = List.of(
        new Endcap(5, "TURBO_GOURD"),
        new Endcap(6, "ENCHANTED_TURBO_GOURD")
    );
    private static final Map<String, List<Endcap>> ENDCAP_ENCHANTS = Map.ofEntries(
        Map.entry("bane_of_arthropods", List.of(new Endcap(6, "ENSNARED_SNAIL"))),
        Map.entry("charm", List.of(new Endcap(5, "CHAIN_END_TIMES"))),
        Map.entry("ender_slayer", List.of(new Endcap(6, "ENDSTONE_IDOL"))),
        Map.entry("forest_pledge", List.of(new Endcap(5, "WATER_HYACINTH"))),
        Map.entry("frail", List.of(new Endcap(6, "SEVERED_PINCER"))),
        Map.entry("karma", List.of(new Endcap(5, "FORESTS_FAVOR"))),
        Map.entry("luck_of_the_sea", List.of(new Endcap(6, "GOLD_BOTTLE_CAP"))),
        Map.entry("pesterminator", List.of(new Endcap(5, "PESTHUNTING_GUIDE"))),
        Map.entry("piscary", List.of(new Endcap(6, "TROUBLED_BUBBLE"))),
        Map.entry("scavenger", List.of(new Endcap(5, "GOLDEN_BOUNTY"))),
        Map.entry("scuba", List.of(new Endcap(5, "VIBRANT_CORAL"))),
        Map.entry("smite", List.of(new Endcap(6, "SEVERED_HAND"))),
        Map.entry("spiked_hook", List.of(new Endcap(6, "OCTOPUS_TENDRIL"))),
        Map.entry("stealth", List.of(new Endcap(5, "DISTANT_ECHO"))),
        Map.entry("thorns", List.of(new Endcap(3, "PRICKLY_CREEPER"))),
        Map.entry("turbo_cactus", TURBO_ENDCAPS),
        Map.entry("turbo_cane", TURBO_ENDCAPS),
        Map.entry("turbo_carrot", TURBO_ENDCAPS),
        Map.entry("turbo_coco", TURBO_ENDCAPS),
        Map.entry("turbo_melon", TURBO_ENDCAPS),
        Map.entry("turbo_moonflower", TURBO_ENDCAPS),
        Map.entry("turbo_mushrooms", TURBO_ENDCAPS),
        Map.entry("turbo_potato", TURBO_ENDCAPS),
        Map.entry("turbo_pumpkin", TURBO_ENDCAPS),
        Map.entry("turbo_rose", TURBO_ENDCAPS),
        Map.entry("turbo_sunflower", TURBO_ENDCAPS),
        Map.entry("turbo_warts", TURBO_ENDCAPS),
        Map.entry("turbo_wheat", TURBO_ENDCAPS),
        Map.entry("venomous", List.of(new Endcap(6, "FATEFUL_STINGER")))
    );

    private ItemUpgradeValue() {}

    public static Result calculate(ItemStack stack, String itemId) {
        if (stack == null || stack.isEmpty() || itemId == null || itemId.isBlank()) return null;

        CompoundTag extra = extraAttributes(stack);
        if (extra == null) return null;

        return calculate(extra, loreLines(stack), itemId);
    }

    static Result calculate(CompoundTag extra, List<String> lore, String itemId) {
        NeuRepoManager.Data repo = NeuRepoManager.data();
        Builder builder = new Builder();

        addReforge(builder, extra, lore, repo);

        builder.single("Recombobulator", extra.getIntOr("rarity_upgrades", 0) > 0, "RECOMBOBULATOR_3000");
        builder.single("Art of War", extra.getIntOr("art_of_war_count", 0) > 0, "THE_ART_OF_WAR");
        builder.single("Art of Peace", extra.getBooleanOr("artOfPeaceApplied", false), "THE_ART_OF_PEACE");
        if (extra.getBooleanOr("ethermerge", false)) {
            builder.items("Etherwarp", amounts("ETHERWARP_CONDUIT", "ETHERWARP_MERGER"));
        }

        String powerScroll = upper(extra.getStringOr("power_ability_scroll", ""));
        if (!powerScroll.isEmpty()) builder.single(displayName(powerScroll), true, powerScroll);

        builder.single("Wood Singularity", extra.getIntOr("wood_singularity_count", 0) > 0, "WOOD_SINGULARITY");
        builder.single("Jalapeno Book", extra.getIntOr("jalapeno_count", 0) > 0, "JALAPENO_BOOK");
        builder.single("Book of Stats", extra.contains("stats_book"), "BOOK_OF_STATS");

        String enrichment = upper(extra.getStringOr("talisman_enrichment", ""));
        if (!enrichment.isEmpty()) builder.single("Enrichment", true, "TALISMAN_ENRICHMENT_" + enrichment);

        builder.single("Divan Powder Coating", extra.getBooleanOr("divan_powder_coating", false), "DIVAN_POWDER_COATING");
        builder.single("Mithril Infusion", extra.getBooleanOr("mithril_infusion", false), "MITHRIL_INFUSION");
        builder.single("Free Will", extra.getBooleanOr("free_will", false), "FREE_WILL");

        addKuudraPrestige(builder, itemId);
        addStars(builder, extra, lore, itemId, repo);

        int potatoBooks = extra.getIntOr("hot_potato_count", 0);
        if (potatoBooks > 0) {
            builder.counted("Hot Potato Books", Math.min(potatoBooks, 10), 10, "HOT_POTATO_BOOK");
            builder.counted("Fuming Potato Books", Math.min(potatoBooks - 10, 5), 5, "FUMING_POTATO_BOOK");
        }

        builder.counted("Wet Books", extra.getIntOr("wet_book_count", 0), 5, "WET_BOOK");
        builder.counted("Farming for Dummies", extra.getIntOr("farming_for_dummies_count", 0), 5, "FARMING_FOR_DUMMIES");
        builder.counted("Overclocker 3000", extra.getIntOr("levelable_overclocks", 0), 10, "OVERCLOCKER_3000");
        addSilex(builder, extra, itemId);
        builder.counted("Transmission Tuners", extra.getIntOr("tuned_transmission", 0), 4, "TRANSMISSION_TUNER");
        builder.counted("Mana Disintegrators", extra.getIntOr("mana_disintegrator_count", 0), 10, "MANA_DISINTEGRATOR");
        builder.counted("Polarvoid Books", extra.getIntOr("polarvoid", 0), 5, "POLARVOID_BOOK");
        builder.counted("Bookworm's Favorite Books", extra.getIntOr("bookworm_books", 0), 5, "BOOKWORM_BOOK");
        builder.counted("Pocket Sack-in-a-Sack", extra.getIntOr("sack_pss", 0), 3, "POCKET_SACK_IN_A_SACK");

        String skin = upper(extra.getStringOr("skin", ""));
        if (!skin.isEmpty()) builder.single("Skin", true, skin);

        String dye = upper(extra.getStringOr("dye_item", ""));
        if (!dye.isEmpty()) builder.single("Dye", true, dye);

        addRune(builder, extra);

        builder.items("Ability Scrolls", abilityScrolls(extra));
        builder.items("Boosters", suffixedList(extra.getListOrEmpty("boosters"), "_BOOSTER"));
        builder.items("Drill Parts", drillParts(extra));
        builder.items("Rod Parts", rodParts(extra));

        addGemstoneSlots(builder, extra, itemId, repo);
        builder.items("Gemstones", gemstones(extra));
        builder.items("Enchantments", enchantments(extra, itemId));

        return builder.result();
    }

    private static void addReforge(Builder builder, CompoundTag extra, List<String> lore, NeuRepoManager.Data repo) {
        String modifier = extra.getStringOr("modifier", "");
        if (modifier.isBlank()) return;

        NeuRepoManager.ReforgeStone stone = repo.reforgeStones().get(modifier);
        if (stone == null) return;

        Double applyCost = reforgeApplyCost(stone, lore, extra.getIntOr("rarity_upgrades", 0) > 0);
        if (applyCost == null) return;

        Double stonePrice = CraftCostManager.getItemPrice(stone.stoneId());
        builder.add("Reforge " + stone.name(), stonePrice == null ? null : stonePrice + applyCost);
    }

    private static Double reforgeApplyCost(NeuRepoManager.ReforgeStone stone, List<String> lore, boolean recombobulated) {
        int rarity = rarityIndex(lore);
        if (rarity < 0) return null;

        if (rarity > MYTHIC_INDEX) {
            rarity = RARITIES.indexOf("LEGENDARY");
        } else if (recombobulated) {
            rarity--;
            if (rarity < 0) return null;
        }

        return stone.costs().get(RARITIES.get(rarity));
    }

    private static int rarityIndex(List<String> lore) {
        for (int i = lore.size() - 1; i >= 0; i--) {
            String line = lore.get(i);
            if (line.isBlank()) continue;

            Matcher matcher = RARITY_PATTERN.matcher(line);
            if (!matcher.find()) return -1;
            return RARITIES.indexOf(matcher.group(1).replace(' ', '_'));
        }
        return -1;
    }

    public static String baseItemId(String itemId) {
        if (itemId == null) return null;

        Matcher matcher = KUUDRA_ARMOR_PATTERN.matcher(itemId);
        if (!matcher.matches() || matcher.group(1) == null) return itemId;
        return itemId.substring(matcher.group(1).length() + 1);
    }

    private static int kuudraTier(String itemId) {
        Matcher matcher = KUUDRA_ARMOR_PATTERN.matcher(itemId);
        if (!matcher.matches()) return -1;
        return matcher.group(1) == null ? 0 : KUUDRA_TIERS.indexOf(matcher.group(1));
    }

    private static void addKuudraPrestige(Builder builder, String itemId) {
        int tier = kuudraTier(itemId);
        if (tier <= 0) return;

        Map<String, Double> cost = new LinkedHashMap<>();
        for (int i = 1; i <= tier; i++) {
            KUUDRA_PRESTIGE_COSTS.get(KUUDRA_TIERS.get(i)).forEach((id, amount) -> cost.merge(id, amount, Double::sum));
        }
        builder.items("Prestige " + displayName(KUUDRA_TIERS.get(tier)), cost);
    }

    private static void addKuudraStars(Builder builder, CompoundTag extra, String itemId, int tier, NeuRepoManager.Data repo) {
        String baseId = baseItemId(itemId);
        int stars = Math.max(0, extra.getIntOr("upgrade_level", 0));

        Map<String, Double> cost = new LinkedHashMap<>();
        int applied = 0;
        int max = 0;
        for (int i = 0; i < KUUDRA_TIERS.size(); i++) {
            String tierId = i == 0 ? baseId : KUUDRA_TIERS.get(i) + "_" + baseId;
            List<Map<String, Double>> tierCosts = repo.starCosts().get(tierId);
            if (tierCosts == null || tierCosts.isEmpty()) continue;

            max += tierCosts.size();
            int count = i < tier ? tierCosts.size() : i == tier ? Math.min(stars, tierCosts.size()) : 0;
            for (int star = 0; star < count; star++) {
                tierCosts.get(star).forEach((id, amount) -> cost.merge(id, amount, Double::sum));
            }
            applied += count;
        }

        if (applied > 0) builder.items("Stars " + applied + "/" + max, cost);
    }

    private static void addStars(Builder builder, CompoundTag extra, List<String> lore, String itemId, NeuRepoManager.Data repo) {
        int kuudraTier = kuudraTier(itemId);
        if (kuudraTier >= 0) {
            addKuudraStars(builder, extra, itemId, kuudraTier, repo);
            return;
        }

        boolean dungeonItem = lore.stream().anyMatch(line -> line.contains("DUNGEON "));

        int stars = extra.getIntOr("upgrade_level", 0);
        if (stars <= 0 && dungeonItem) stars = extra.getIntOr("dungeon_item_level", 0);
        if (stars <= 0) return;

        List<Map<String, Double>> tiers = repo.starCosts().get(itemId);
        if (tiers != null && !tiers.isEmpty()) {
            int applied = Math.min(stars, tiers.size());
            Map<String, Double> cost = new LinkedHashMap<>();
            for (int i = 0; i < applied; i++) {
                tiers.get(i).forEach((id, amount) -> cost.merge(id, amount, Double::sum));
            }
            builder.items("Stars " + applied + "/" + tiers.size(), cost);
        }

        if (!dungeonItem) return;
        int masterStars = Math.min(stars - 5, MASTER_STARS.length);
        if (masterStars <= 0) return;

        Map<String, Double> cost = new LinkedHashMap<>();
        for (int i = 0; i < masterStars; i++) cost.put(MASTER_STARS[i], 1.0);
        builder.items("Master Stars " + masterStars + "/" + MASTER_STARS.length, cost);
    }

    private static void addSilex(Builder builder, CompoundTag extra, String itemId) {
        int efficiency = extra.getCompoundOrEmpty("enchantments").getIntOr("efficiency", 0);
        int baseSilex = switch (itemId) {
            case "STONK_PICKAXE" -> 1;
            case "PROMISING_SPADE" -> 5;
            default -> 0;
        };

        int silex = efficiency - 5 - baseSilex;
        builder.counted("Silex", silex, "STONK_PICKAXE".equals(itemId) ? 4 : 5, "SIL_EX");
    }

    private static void addRune(Builder builder, CompoundTag extra) {
        CompoundTag runes = extra.getCompoundOrEmpty("runes");
        for (String runeName : runes.keySet()) {
            int level = runes.getIntOr(runeName, 0);
            String type = upper(runeName);
            if (level <= 0 || type.isEmpty()) continue;

            String runeId = "RUNE_" + type + "_" + level;
            if (CraftCostManager.getItemPrice(runeId) == null) runeId = "UNIQUE_RUNE_" + type + "_" + level;
            builder.single("Rune", true, runeId);
            return;
        }
    }

    private static void addGemstoneSlots(Builder builder, CompoundTag extra, String itemId, NeuRepoManager.Data repo) {
        Map<String, Map<String, Double>> slotCosts = repo.gemstoneSlotCosts().get(itemId);
        if (slotCosts == null) return;

        ListTag unlocked = extra.getCompoundOrEmpty("gems").getListOrEmpty("unlocked_slots");
        Map<String, Double> cost = new LinkedHashMap<>();
        int slots = 0;
        for (int i = 0; i < unlocked.size(); i++) {
            Map<String, Double> slotCost = slotCosts.get(unlocked.getStringOr(i, ""));
            if (slotCost == null) continue;
            slots++;
            slotCost.forEach((id, amount) -> cost.merge(id, amount, Double::sum));
        }

        if (slots > 0) builder.items("Gemstone Slots " + slots, cost);
    }

    private static Map<String, Double> gemstones(CompoundTag extra) {
        CompoundTag gems = extra.getCompoundOrEmpty("gems");
        Map<String, Double> out = new LinkedHashMap<>();

        for (String slot : gems.keySet()) {
            if (slot.endsWith("_gem") || "unlocked_slots".equals(slot)) continue;

            String quality = gems.getStringOr(slot, "");
            if (quality.isEmpty()) quality = gems.getCompoundOrEmpty(slot).getStringOr("quality", "");
            quality = upper(quality);
            if (!GEMSTONE_QUALITIES.contains(quality)) continue;

            String type = upper(slot.split("_")[0]);
            if (!GEMSTONE_TYPES.contains(type)) type = upper(gems.getStringOr(slot + "_gem", ""));
            if (!GEMSTONE_TYPES.contains(type)) continue;

            out.merge(quality + "_" + type + "_GEM", 1.0, Double::sum);
        }
        return out;
    }

    private static Map<String, Double> enchantments(CompoundTag extra, String itemId) {
        CompoundTag enchantments = extra.getCompoundOrEmpty("enchantments");
        Map<String, Double> out = new LinkedHashMap<>();

        for (String rawName : enchantments.keySet()) {
            int rawLevel = enchantments.getIntOr(rawName, 0);
            if (rawLevel <= 0 || "efficiency".equals(rawName)) continue;

            AlwaysActiveEnchant alwaysActive = ALWAYS_ACTIVE_ENCHANTS.get(rawName);
            if (alwaysActive != null && alwaysActive.level() == rawLevel && alwaysActive.items().contains(itemId)) continue;

            List<Endcap> endcaps = ENDCAP_ENCHANTS.get(rawName);
            int level = rawLevel;
            if (endcaps != null) {
                int minRequired = endcaps.stream().mapToInt(Endcap::requiredLevel).min().orElse(level);
                if (rawLevel >= minRequired) level = minRequired;
            }

            double multiplier = 1.0;
            if (ONLY_TIER_ONE_ENCHANTS.contains(rawName) && level >= 2 && level <= 5) {
                multiplier = 1 << (level - 1);
                level = 1;
            } else if (ONLY_TIER_FIVE_ENCHANTS.contains(rawName) && level >= 6 && level <= 10) {
                multiplier = 1 << (level - 5);
                level = 5;
            }
            if (STACKING_ENCHANTS.contains(rawName)) level = 1;

            if (endcaps != null) {
                for (Endcap endcap : endcaps) {
                    if (rawLevel >= endcap.requiredLevel() + 1) out.put(endcap.item(), 1.0);
                }
            }

            String bookId = "ENCHANTMENT_" + enchantmentName(rawName) + "_" + level;
            if (ItemPriceManager.getBazaarPrice(bookId) != null) out.put(bookId, multiplier);
        }
        return out;
    }

    private static String enchantmentName(String rawName) {
        String name = upper(rawName).replace("ULTIMATE_ULTIMATE_", "ULTIMATE_");
        return "ULTIMATE_DUPLEX".equals(name) ? "ULTIMATE_REITERATE" : name;
    }

    private static Map<String, Double> abilityScrolls(CompoundTag extra) {
        ListTag scrolls = extra.getListOrEmpty("ability_scroll");
        Set<String> ids = new LinkedHashSet<>();
        for (int i = 0; i < scrolls.size(); i++) {
            String scroll = upper(scrolls.getStringOr(i, ""));
            if (scroll.isEmpty()) continue;

            if ("ULTIMATE_WITHER_SCROLL".equals(scroll)) {
                ids.add("IMPLOSION_SCROLL");
                ids.add("WITHER_SHIELD_SCROLL");
                ids.add("SHADOW_WARP_SCROLL");
            } else {
                ids.add(scroll);
            }
        }
        return amounts(ids.toArray(String[]::new));
    }

    private static Map<String, Double> suffixedList(ListTag list, String suffix) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (int i = 0; i < list.size(); i++) {
            String value = upper(list.getStringOr(i, ""));
            if (!value.isEmpty()) out.merge(value + suffix, 1.0, Double::sum);
        }
        return out;
    }

    private static Map<String, Double> drillParts(CompoundTag extra) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (String key : DRILL_PARTS) {
            String part = upper(extra.getStringOr(key, ""));
            if (!part.isEmpty()) out.merge(part, 1.0, Double::sum);
        }
        return out;
    }

    private static Map<String, Double> rodParts(CompoundTag extra) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (String key : ROD_PARTS) {
            String part = upper(extra.getCompoundOrEmpty(key).getStringOr("part", ""));
            if (!part.isEmpty()) out.merge(part, 1.0, Double::sum);
        }
        return out;
    }

    private static Map<String, Double> amounts(String... ids) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (String id : ids) out.merge(id, 1.0, Double::sum);
        return out;
    }

    private static CompoundTag extraAttributes(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return null;

        CompoundTag root = customData.copyTag();
        if (root == null) return null;

        return root.getCompound("ExtraAttributes")
            .orElse(root.getCompound("extra_attributes").orElse(root));
    }

    private static List<String> loreLines(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null || lore.lines().isEmpty()) return List.of();

        List<String> lines = new ArrayList<>(lore.lines().size());
        for (Component line : lore.lines()) {
            if (line != null) lines.add(FORMATTING_PATTERN.matcher(line.getString()).replaceAll("").trim());
        }
        return lines;
    }

    private static String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private static String displayName(String id) {
        StringBuilder out = new StringBuilder();
        for (String part : id.toLowerCase(Locale.ROOT).split("_+")) {
            if (part.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return out.toString();
    }

    public record Entry(String label, Double price) {}

    public record Result(double total, List<Entry> entries) {}

    private record AlwaysActiveEnchant(int level, Set<String> items) {}

    private record Endcap(int requiredLevel, String item) {}

    private static final class Builder {
        private final List<Entry> entries = new ArrayList<>();
        private double total = 0.0;

        void add(String label, Double price) {
            entries.add(new Entry(label, price));
            if (price != null) total += price;
        }

        void single(String label, boolean applied, String itemId) {
            if (applied) add(label, CraftCostManager.getItemPrice(itemId));
        }

        void counted(String label, int count, int max, String itemId) {
            if (count <= 0) return;
            Double price = CraftCostManager.getItemPrice(itemId);
            add(label + " " + count + "/" + max, price == null ? null : price * count);
        }

        void items(String label, Map<String, Double> items) {
            if (items.isEmpty()) return;

            double sum = 0.0;
            boolean known = false;
            for (Map.Entry<String, Double> item : items.entrySet()) {
                Double price = CraftCostManager.getItemPrice(item.getKey());
                if (price == null) continue;
                sum += price * item.getValue();
                known = true;
            }
            add(label, known ? sum : null);
        }

        Result result() {
            return new Result(total, List.copyOf(entries));
        }
    }
}
