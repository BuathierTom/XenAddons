package xenus.xenaddons.utils.slayer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import xenus.xenaddons.features.impl.slayer.SlayerTrackerModule;
import xenus.xenaddons.utils.HypixelItemManager;
import xenus.xenaddons.utils.ItemPriceManager;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SlayerItemGains {

    public interface Listener {
        void onItemGained(String id, String name, long amount);
    }

    private static final Pattern SACK_LINE = Pattern.compile("^\\s*\\+([\\d,]+) (.+?) \\((.+)\\)\\s*$");
    private static final Pattern MOVED_FROM_SACKS = Pattern.compile("^Moved [\\d,]+ .+ from your Sacks to your inventory\\.$");
    private static final Pattern DICE_ROLL = Pattern.compile("^Your (?:High Class )?Archfiend Dice rolled a ");
    private static final String NO_ID = "";

    private static final long WORLD_GRACE_MS = 3_000L;
    private static final long SCREEN_GRACE_MS = 2_000L;
    private static final long SACK_SCREEN_GRACE_MS = 10_000L;
    private static final long IGNORE_MS = 2_000L;
    private static final int MAX_DISTINCT_GAINS = 6;

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();
    private static final Map<ItemStack, String> ID_CACHE = new WeakHashMap<>();
    private static final Map<String, String> NAMES = new HashMap<>();

    private static Map<String, Integer> baseline = null;
    private static WeakReference<Level> lastLevel = new WeakReference<>(null);
    private static long graceUntil = 0L;
    private static long lastScreenAt = 0L;
    private static long lastSackScreenAt = 0L;
    private static long ignoreUntil = 0L;

    private SlayerItemGains() {
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(SlayerItemGains::tick);

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay || !SlayerTrackerModule.isActive()) return;
            onChat(message);
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            baseline = null;
            graceUntil = System.currentTimeMillis() + WORLD_GRACE_MS;
        });
    }

    public static void register(Listener listener) {
        LISTENERS.add(listener);
    }

    private static void tick(Minecraft client) {
        if (!SlayerTrackerModule.isActive() || client.player == null || client.level == null) {
            baseline = null;
            return;
        }

        long now = System.currentTimeMillis();
        if (lastLevel.get() != client.level) {
            lastLevel = new WeakReference<>(client.level);
            graceUntil = now + WORLD_GRACE_MS;
        }

        Screen screen = client.gui.screen();
        if (screen != null) {
            lastScreenAt = now;
            if (screen.getTitle().getString().contains("Sack")) lastSackScreenAt = now;
        }

        Map<String, Integer> previous = baseline;
        Map<String, Integer> current = snapshot(client.player);
        baseline = current;

        if (previous == null || now < graceUntil || now < ignoreUntil || now - lastScreenAt < SCREEN_GRACE_MS) return;

        List<Map.Entry<String, Integer>> gains = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : current.entrySet()) {
            int gained = entry.getValue() - previous.getOrDefault(entry.getKey(), 0);
            if (gained > 0) gains.add(Map.entry(entry.getKey(), gained));
        }
        if (gains.isEmpty() || gains.size() > MAX_DISTINCT_GAINS) return;

        for (Map.Entry<String, Integer> gain : gains) {
            fire(gain.getKey(), NAMES.get(gain.getKey()), gain.getValue());
        }
    }

    private static Map<String, Integer> snapshot(Player player) {
        Inventory inventory = player.getInventory();
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;

            String id = idOf(stack);
            if (id.isEmpty()) continue;

            counts.merge(id, stack.getCount(), Integer::sum);
            if (!NAMES.containsKey(id)) NAMES.put(id, displayName(stack, id));
        }
        return counts;
    }

    private static String idOf(ItemStack stack) {
        String cached = ID_CACHE.get(stack);
        if (cached != null) return cached;

        String id = ItemPriceManager.resolvePricingId(stack);
        if (id == null || id.isBlank()) id = NO_ID;
        ID_CACHE.put(stack, id);
        return id;
    }

    private static String displayName(ItemStack stack, String id) {
        String known = HypixelItemManager.displayName(id);
        if (known != null) return known;

        Component hoverName = stack.getHoverName();
        String plain = SlayerTypes.stripFormatting(hoverName.getString()).trim();
        String book = ItemPriceManager.resolveQuickSearchName(stack);
        return colorCode(hoverName) + (book != null ? book : plain);
    }

    private static String colorCode(Component component) {
        Optional<TextColor> color = component.visit((style, text) ->
                text.isEmpty() || style.getColor() == null ? Optional.empty() : Optional.of(style.getColor()), Style.EMPTY);
        if (color.isEmpty()) return "§f";

        try {
            return ChatFormatting.valueOf(color.get().serialize().toUpperCase(Locale.ROOT)).toString();
        } catch (IllegalArgumentException e) {
            return "§f";
        }
    }

    private static void onChat(Component message) {
        String clean = SlayerTypes.stripFormatting(message.getString()).trim();
        long now = System.currentTimeMillis();

        if (MOVED_FROM_SACKS.matcher(clean).matches()
                || DICE_ROLL.matcher(clean).find()
                || clean.toLowerCase(Locale.ROOT).contains("stash")) {
            ignoreUntil = now + IGNORE_MS;
            return;
        }

        if (!clean.startsWith("[Sacks]")) return;
        if (now - lastSackScreenAt < SACK_SCREEN_GRACE_MS) return;

        String added = findHoverText(message, "Added");
        if (added == null) return;

        for (String line : added.split("\n")) {
            Matcher matcher = SACK_LINE.matcher(line);
            if (!matcher.matches()) continue;

            long amount = parseAmount(matcher.group(1));
            if (amount <= 0L) continue;

            String name = matcher.group(2).trim();
            String id = HypixelItemManager.idByName(name);
            if (id == null) {
                fire(name.toUpperCase(Locale.ROOT).replace(' ', '_'), "§f" + name, amount);
            } else {
                String display = HypixelItemManager.displayName(id);
                fire(id, display != null ? display : "§f" + name, amount);
            }
        }
    }

    private static String findHoverText(Component component, String prefix) {
        HoverEvent hover = component.getStyle().getHoverEvent();
        if (hover instanceof HoverEvent.ShowText showText) {
            String text = SlayerTypes.stripFormatting(showText.value().getString());
            if (text.trim().startsWith(prefix)) return text;
        }

        for (Component sibling : component.getSiblings()) {
            String found = findHoverText(sibling, prefix);
            if (found != null) return found;
        }
        return null;
    }

    private static long parseAmount(String text) {
        try {
            return Long.parseLong(text.replace(",", ""));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static void fire(String id, String name, long amount) {
        for (Listener listener : LISTENERS) listener.onItemGained(id, name, amount);
    }
}
