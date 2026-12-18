package xenus.xenaddons.utils;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import xenus.xenaddons.XenAddons;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class FriendsManager {

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("xenaddons").resolve("friends.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final Pattern FORMATTING_CODE = Pattern.compile("§.");
    private static final Pattern PROFILE_COMMAND = Pattern.compile("^/viewprofile ([0-9a-fA-F-]{32,36})$");
    private static final Pattern PROFILE_HOVER = Pattern.compile("Click here to view (?:\\[[^\\]]+\\] )?(\\w{1,16})'s profile");
    private static final Pattern FRIEND_ADDED = Pattern.compile("(?m)^\\s*You are now friends with (?:\\[[^\\]]+\\] )?(\\w{1,16})");
    private static final Pattern FRIEND_REMOVED = Pattern.compile("(?m)^\\s*You removed (?:\\[[^\\]]+\\] )?(\\w{1,16}) from your friends list!");
    private static final String NAME_KEY_PREFIX = "name:";

    private static Root root = new Root();

    private static final class Root {
        Map<String, Map<String, String>> accounts = new HashMap<>();
    }

    private FriendsManager() {
    }

    public static void init() {
        load();

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) onChat(message);
        });
    }

    public static List<String> friendNames() {
        String account = currentAccount();
        if (account == null) return List.of();

        Map<String, String> friends = root.accounts.get(account);
        if (friends == null || friends.isEmpty()) return List.of();

        TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        names.addAll(friends.values());
        return new ArrayList<>(names);
    }

    private static void onChat(Component message) {
        String account = currentAccount();
        if (account == null) return;

        String clean = FORMATTING_CODE.matcher(message.getString()).replaceAll("");
        boolean changed = false;

        if (clean.contains("Friends")) changed = readFriendList(message, friends(account));

        Matcher added = FRIEND_ADDED.matcher(clean);
        if (added.find()) {
            String name = added.group(1);
            Map<String, String> friends = friends(account);
            if (!friends.containsValue(name)) friends.put(NAME_KEY_PREFIX + name.toLowerCase(Locale.ROOT), name);
            changed = true;
        }

        Matcher removed = FRIEND_REMOVED.matcher(clean);
        if (removed.find()) {
            String name = removed.group(1);
            changed |= friends(account).values().removeIf(friend -> friend.equalsIgnoreCase(name));
        }

        if (changed) save();
    }

    private static boolean readFriendList(Component component, Map<String, String> friends) {
        boolean changed = false;

        Style style = component.getStyle();
        if (style.getClickEvent() instanceof ClickEvent.RunCommand runCommand) {
            Matcher command = PROFILE_COMMAND.matcher(runCommand.command().trim());
            String name = hoverName(style);
            if (command.matches() && name != null) {
                friends.put(command.group(1).toLowerCase(Locale.ROOT), name);
                friends.remove(NAME_KEY_PREFIX + name.toLowerCase(Locale.ROOT));
                changed = true;
            }
        }

        for (Component sibling : component.getSiblings()) {
            changed |= readFriendList(sibling, friends);
        }
        return changed;
    }

    private static String hoverName(Style style) {
        if (!(style.getHoverEvent() instanceof HoverEvent.ShowText showText)) return null;
        String hover = FORMATTING_CODE.matcher(showText.value().getString()).replaceAll("");
        Matcher matcher = PROFILE_HOVER.matcher(hover);
        return matcher.find() ? matcher.group(1) : null;
    }

    private static Map<String, String> friends(String account) {
        return root.accounts.computeIfAbsent(account, key -> new LinkedHashMap<>());
    }

    private static String currentAccount() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return null;
        return client.player.getUUID().toString();
    }

    private static void load() {
        if (!Files.exists(FILE)) return;

        try {
            Root loaded = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), Root.class);
            if (loaded == null) return;
            if (loaded.accounts == null) loaded.accounts = new HashMap<>();
            root = loaded;
        } catch (Exception e) {
            XenAddons.LOGGER.warn("Failed to load the friends list", e);
        }
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            XenAddons.LOGGER.warn("Failed to save the friends list", e);
        }
    }
}
