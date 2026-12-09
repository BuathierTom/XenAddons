package xenus.xenaddons.utils;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CraftCostManager {
    private static final String COIN_ID = "SKYBLOCK_COIN";
    private static final String[] PET_RARITIES = {"COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC"};
    private static final Pattern NEU_DAMAGE_PATTERN = Pattern.compile("^(.+)-(\\d+)$");
    private static final Pattern HYPIXEL_DAMAGE_PATTERN = Pattern.compile("^(.+):(\\d+)$");

    private static final Map<String, Double> COST_CACHE = new HashMap<>();

    private static Map<String, List<NeuRepoManager.Recipe>> cachedRecipes = Map.of();
    private static int cachedPriceVersion = -1;

    private CraftCostManager() {}

    public static synchronized Double getRawCraftCost(String skyBlockId) {
        if (skyBlockId == null || skyBlockId.isBlank()) return null;

        Map<String, List<NeuRepoManager.Recipe>> recipes = currentRecipes();
        if (recipes.isEmpty()) return null;

        double cost = craftCost(toNeuId(skyBlockId), recipes, new HashSet<>());
        return Double.isNaN(cost) ? null : cost;
    }

    public static synchronized Double getMarketPrice(String itemId) {
        if (itemId == null || itemId.isBlank()) return null;
        return marketPrice(toNeuId(itemId));
    }

    public static synchronized Double getItemPrice(String itemId) {
        if (itemId == null || itemId.isBlank()) return null;

        String neuId = toNeuId(itemId);
        if (COIN_ID.equals(neuId)) return 1.0;

        Double market = marketPrice(neuId);
        if (market != null) return market;

        Map<String, List<NeuRepoManager.Recipe>> recipes = currentRecipes();
        if (recipes.isEmpty()) return null;

        double cost = craftCost(neuId, recipes, new HashSet<>());
        return Double.isNaN(cost) ? null : cost;
    }

    private static Map<String, List<NeuRepoManager.Recipe>> currentRecipes() {
        Map<String, List<NeuRepoManager.Recipe>> recipes = NeuRepoManager.data().recipes();
        int priceVersion = ItemPriceManager.dataVersion();
        if (recipes != cachedRecipes || priceVersion != cachedPriceVersion) {
            COST_CACHE.clear();
            cachedRecipes = recipes;
            cachedPriceVersion = priceVersion;
        }
        return recipes;
    }

    private static double craftCost(String id, Map<String, List<NeuRepoManager.Recipe>> recipes, Set<String> visiting) {
        Double cached = COST_CACHE.get(id);
        if (cached != null) return cached;

        List<NeuRepoManager.Recipe> options = recipes.get(id);
        if (options == null || !visiting.add(id)) return Double.NaN;

        double best = Double.NaN;
        for (NeuRepoManager.Recipe recipe : options) {
            double total = 0.0;
            for (Map.Entry<String, Double> input : recipe.inputs().entrySet()) {
                total += ingredientPrice(input.getKey(), recipes, visiting) * input.getValue();
            }

            double perItem = total / recipe.outputCount();
            if (perItem > 0.0 && (Double.isNaN(best) || perItem < best)) best = perItem;
        }

        visiting.remove(id);
        COST_CACHE.put(id, best);
        return best;
    }

    private static double ingredientPrice(String id, Map<String, List<NeuRepoManager.Recipe>> recipes, Set<String> visiting) {
        if (COIN_ID.equals(id)) return 1.0;

        Double market = marketPrice(id);
        if (market != null) return market;

        double crafted = craftCost(id, recipes, visiting);
        return Double.isNaN(crafted) ? 0.0 : crafted;
    }

    private static Double marketPrice(String neuId) {
        String hypixelId = toHypixelId(neuId);

        Double bazaar = bazaarInstantSellPrice(neuId);
        if (bazaar == null && !hypixelId.equals(neuId)) bazaar = bazaarInstantSellPrice(hypixelId);
        if (bazaar != null) return bazaar;

        Double lowestBin = ItemPriceManager.getLowestBin(neuId);
        if (lowestBin == null && !hypixelId.equals(neuId)) lowestBin = ItemPriceManager.getLowestBin(hypixelId);
        if (lowestBin != null) return lowestBin;

        int separator = neuId.indexOf(';');
        if (separator <= 0 || separator >= neuId.length() - 1) return null;

        String name = neuId.substring(0, separator);
        String suffix = neuId.substring(separator + 1);

        Double enchantment = bazaarInstantSellPrice("ENCHANTMENT_" + name + "_" + suffix);
        if (enchantment != null) return enchantment;

        int rarity = parseIndex(suffix);
        if (rarity < 0 || rarity >= PET_RARITIES.length) return null;
        return ItemPriceManager.getLowestBin(name + "_PET_" + PET_RARITIES[rarity]);
    }

    private static Double bazaarInstantSellPrice(String id) {
        ItemPriceManager.BazaarPrice price = ItemPriceManager.getBazaarPrice(id);
        if (price == null) return null;
        if (price.sell() != null && price.sell() > 0.0) return price.sell();
        if (price.instaSell() != null && price.instaSell() > 0.0) return price.instaSell();
        return null;
    }

    private static String toNeuId(String skyBlockId) {
        Matcher matcher = HYPIXEL_DAMAGE_PATTERN.matcher(skyBlockId);
        return matcher.matches() ? matcher.group(1) + "-" + matcher.group(2) : skyBlockId;
    }

    private static String toHypixelId(String neuId) {
        Matcher matcher = NEU_DAMAGE_PATTERN.matcher(neuId);
        return matcher.matches() ? matcher.group(1) + ":" + matcher.group(2) : neuId;
    }

    private static int parseIndex(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }
}
