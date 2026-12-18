package xenus.xenaddons.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class PlayerTabComplete {

    private static final List<String> FRIEND_SUBCOMMANDS = List.of(
            "accept", "add", "best", "deny", "help", "list", "nickname", "notifications", "remove", "removeall", "requests"
    );
    private static final List<String> PARTY_SUBCOMMANDS = List.of(
            "accept", "chat", "demote", "disband", "invite", "kick", "kickoffline", "leave", "list", "mute", "poll",
            "private", "promote", "settings", "transfer", "warp"
    );
    private static final Set<String> FRIEND_TARGET_SUBCOMMANDS = Set.of("remove", "best", "nickname");
    private static final Set<String> PLAYER_COMMANDS = Set.of("w", "msg", "tell", "boop", "boo", "visit", "invite", "ah", "pv");

    private PlayerTabComplete() {
    }

    public static List<String> suggest(String beforeCursor) {
        if (beforeCursor == null || !beforeCursor.startsWith("/") || !isOnHypixel()) return null;

        String[] tokens = beforeCursor.substring(1).split(" ", -1);
        if (tokens.length < 2) return null;

        String command = tokens[0].toLowerCase(Locale.ROOT);
        int position = tokens.length - 1;
        String current = tokens[position].toLowerCase(Locale.ROOT);

        Set<String> matches = new LinkedHashSet<>();
        for (String option : options(command, tokens, position)) {
            if (option.toLowerCase(Locale.ROOT).startsWith(current)) matches.add(option);
        }
        return matches.isEmpty() ? null : new ArrayList<>(matches);
    }

    private static List<String> options(String command, String[] tokens, int position) {
        String argument = position >= 2 ? tokens[1].toLowerCase(Locale.ROOT) : "";

        return switch (command) {
            case "f", "friend" -> {
                if (position == 1) yield FRIEND_SUBCOMMANDS;
                if (position == 2 && FRIEND_TARGET_SUBCOMMANDS.contains(argument)) yield FriendsManager.friendNames();
                if (position == 2 && argument.equals("list")) yield List.of("best");
                yield List.of();
            }
            case "p", "party" -> {
                if (position == 1) {
                    List<String> options = new ArrayList<>(PARTY_SUBCOMMANDS);
                    options.addAll(FriendsManager.friendNames());
                    yield options;
                }
                if (position == 2 && argument.equals("invite")) yield FriendsManager.friendNames();
                yield List.of();
            }
            case "g", "guild" -> position == 2 && argument.equals("invite") ? FriendsManager.friendNames() : List.of();
            default -> position == 1 && PLAYER_COMMANDS.contains(command) ? FriendsManager.friendNames() : List.of();
        };
    }

    private static boolean isOnHypixel() {
        ServerData server = Minecraft.getInstance().getCurrentServer();
        return server != null && server.ip != null && server.ip.toLowerCase(Locale.ROOT).contains("hypixel");
    }
}
