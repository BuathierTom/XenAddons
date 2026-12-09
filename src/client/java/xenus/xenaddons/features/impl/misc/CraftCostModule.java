package xenus.xenaddons.features.impl.misc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import xenus.xenaddons.compat.XenHandledScreenCompat;
import xenus.xenaddons.features.Category;
import xenus.xenaddons.features.Module;
import xenus.xenaddons.features.ModuleManager;
import xenus.xenaddons.features.impl.dungeons.LoadoutTitleModule;
import xenus.xenaddons.hud.HudElement;
import xenus.xenaddons.hud.HudResolution;
import xenus.xenaddons.settings.BooleanSetting;
import xenus.xenaddons.utils.CraftCostManager;
import xenus.xenaddons.utils.DungeonUtils;
import xenus.xenaddons.utils.ItemPriceManager;
import xenus.xenaddons.utils.ItemUpgradeValue;
import xenus.xenaddons.utils.NeuRepoManager;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class CraftCostModule extends Module {
    private static final Pattern WARDROBE_TITLE_PATTERN = Pattern.compile("^\\(\\d+/\\d+\\) (?:Armor|Equipment) Sets$");
    private static final int WARDROBE_BUTTON_ROW_START = 36;
    private static final int WARDROBE_COLUMNS = 9;
    private static final int WARDROBE_ARMOR_ROWS = 4;
    private static final List<Component> EXAMPLE_DETAILS = List.of(
        Component.literal("§dHyperion"),
        Component.literal(" §7Base Craft Cost: §6514.59M"),
        Component.literal(" §7Ability Scrolls: §6532.14M"),
        Component.literal(" §7Enchantments: §6218.24M"),
        Component.literal(" §7Master Stars 5/5: §6216.87M"),
        Component.literal("§b§lCraft Cost: §61.6B")
    );

    public final BooleanSetting hideHud = new BooleanSetting("Hide HUD", false);
    public final BooleanSetting hideHudInDungeons = new BooleanSetting("Hide HUD in Dungeons", true);
    public final BooleanSetting hideFromTooltip = new BooleanSetting("Hide from Tooltip", false);
    public final BooleanSetting wardrobePrice = new BooleanSetting("Wardrobe Price", false);

    private final HudElement craftCostDetails;
    private List<Component> detailLines = List.of();

    public CraftCostModule() {
        super("Craft Cost", "Shows the craft cost of upgraded items with a detail panel in inventories", Category.MISC);
        this.registerSetting(hideHud);
        this.registerSetting(hideHudInDungeons);
        this.registerSetting(hideFromTooltip);
        this.registerSetting(wardrobePrice);

        craftCostDetails = hudElement("Craft Cost Details", this::renderCraftCostDetails)
            .enabledWhen(() -> isEnabled() && !hideHud.getValue())
            .visibleWhen(() -> false)
            .guiDefaults(140.0f, 90.0f, 1.0f);
    }

    public static CraftCost resolveCraftCost(ItemStack stack) {
        CraftCost craftCost = estimate(stack);
        if (craftCost == null || craftCost.upgrades().entries().isEmpty()) return null;
        return craftCost.total() > 0.0 ? craftCost : null;
    }

    public static void appendTooltip(List<Component> tooltip, ItemStack stack, boolean startsPriceSection) {
        CraftCostModule module = enabledModule();
        if (module == null || module.hideFromTooltip.getValue() || LoadoutTitleModule.isInLoadoutsMenu()) return;

        CraftCost craftCost = resolveCraftCost(stack);
        if (craftCost == null) return;

        if (startsPriceSection) addSpacer(tooltip);
        tooltip.add(Component.literal("§b§lCraft Cost: §6" + ItemPriceManager.formatCoins(craftCost.total())));
    }

    public static void appendWardrobePrice(List<Component> tooltip, ItemStack stack) {
        CraftCostModule module = enabledModule();
        if (module == null || !module.wardrobePrice.getValue()) return;
        if (!(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen)) return;
        if (!WARDROBE_TITLE_PATTERN.matcher(screen.getTitle().getString()).matches()) return;

        Slot hovered = XenHandledScreenCompat.getFocusedSlot(screen);
        if (hovered == null || hovered.getItem() != stack) return;

        int column = hovered.index - WARDROBE_BUTTON_ROW_START;
        if (column < 0 || column >= WARDROBE_COLUMNS) return;

        AbstractContainerMenu menu = screen.getMenu();
        if (menu.slots.size() <= WARDROBE_BUTTON_ROW_START + column) return;

        List<Component> lines = new ArrayList<>();
        double total = 0.0;
        for (int row = 0; row < WARDROBE_ARMOR_ROWS; row++) {
            ItemStack piece = menu.getSlot(row * WARDROBE_COLUMNS + column).getItem();
            if (piece.isEmpty() || ItemPriceManager.extractSkyBlockId(piece) == null) continue;

            CraftCost value = estimate(piece);
            boolean known = value != null && value.total() > 0.0;
            if (known) total += value.total();

            String price = known ? "§6" + ItemPriceManager.formatCoins(value.total()) : "§cUnknown price";
            lines.add(Component.literal(" §7- ").append(piece.getHoverName()).append(Component.literal("§7: " + price)));
        }
        if (lines.isEmpty()) return;

        addSpacer(tooltip);
        tooltip.add(Component.literal("§b§lWardrobe Price:"));
        tooltip.addAll(lines);
        if (total > 0.0) tooltip.add(Component.literal("§b§lTotal: §6" + ItemPriceManager.formatCoins(total)));
    }

    public static void renderCraftCostDetails(GuiGraphicsExtractor context, AbstractContainerScreen<?> screen) {
        CraftCostModule module = enabledModule();
        if (module == null || !module.craftCostDetails.isEnabled()) return;
        if (module.hideHudInDungeons.getValue() && DungeonUtils.inDungeon()) return;
        if (LoadoutTitleModule.isInLoadoutsMenu() || "Party Finder".equals(screen.getTitle().getString())) return;

        Slot slot = XenHandledScreenCompat.getFocusedSlot(screen);
        if (slot == null || !slot.hasItem()) return;

        ItemStack stack = slot.getItem();
        CraftCost craftCost = resolveCraftCost(stack);
        if (craftCost == null) return;

        List<Component> lines = new ArrayList<>();
        lines.add(stack.getHoverName());
        String baseLabel = craftCost.crafted() ? "Base Craft Cost" : "Base Item Price";
        String basePrice = craftCost.base() == null ? "§cUnknown price" : "§6" + ItemPriceManager.formatCoins(craftCost.base());
        lines.add(Component.literal(" §7" + baseLabel + ": " + basePrice));
        for (ItemUpgradeValue.Entry entry : craftCost.upgrades().entries()) {
            String price = entry.price() == null ? "§cUnknown price" : "§6" + ItemPriceManager.formatCoins(entry.price());
            lines.add(Component.literal(" §7" + entry.label() + ": " + price));
        }
        lines.add(Component.literal("§b§lCraft Cost: §6" + ItemPriceManager.formatCoins(craftCost.total())));

        module.detailLines = lines;
        context.nextStratum();
        HudResolution.push(context);
        module.craftCostDetails.render(context, false);
        HudResolution.pop(context);
        module.detailLines = List.of();
    }

    private static CraftCostModule enabledModule() {
        CraftCostModule module = ModuleManager.getModule(CraftCostModule.class);
        return module != null && module.isEnabled() ? module : null;
    }

    private static CraftCost estimate(ItemStack stack) {
        String itemId = ItemPriceManager.extractSkyBlockId(stack);
        if (itemId == null || !itemId.equals(ItemPriceManager.resolvePricingId(stack))) return null;

        ItemPriceManager.requestRefreshIfNeeded();
        NeuRepoManager.requestLoadIfNeeded();
        ItemUpgradeValue.Result upgrades = ItemUpgradeValue.calculate(stack, itemId);
        if (upgrades == null) return null;

        String baseId = ItemUpgradeValue.baseItemId(itemId);
        Double craftCost = CraftCostManager.getRawCraftCost(baseId);
        if (craftCost != null) return new CraftCost(craftCost, true, upgrades);
        return new CraftCost(CraftCostManager.getMarketPrice(baseId), false, upgrades);
    }

    private static void addSpacer(List<Component> tooltip) {
        if (tooltip.isEmpty() || tooltip.get(tooltip.size() - 1).getString().isEmpty()) return;
        tooltip.add(Component.literal(""));
    }

    private HudElement.Size renderCraftCostDetails(GuiGraphicsExtractor context, boolean example) {
        List<Component> lines = example ? EXAMPLE_DETAILS : detailLines;
        if (lines.isEmpty()) return HudElement.Size.NONE;

        Font font = mc.font;
        int lineHeight = font.lineHeight + 3;
        int widest = 0;
        for (int i = 0; i < lines.size(); i++) {
            Component line = lines.get(i);
            widest = Math.max(widest, font.width(line));
            context.text(font, line, 0, i * lineHeight, 0xFFFFFFFF);
        }
        return new HudElement.Size(widest, lineHeight * lines.size() - 3);
    }

    public record CraftCost(Double base, boolean crafted, ItemUpgradeValue.Result upgrades) {
        public double total() {
            return (base == null ? 0.0 : base) + upgrades.total();
        }
    }
}
