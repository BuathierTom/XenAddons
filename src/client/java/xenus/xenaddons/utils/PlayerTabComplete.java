package xenus.xenaddons.utils;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Pattern;

public final class PlayerTabComplete {

    private static final List<String> FRIEND_SUBCOMMANDS = List.of(
            "accept", "add", "best", "deny", "help", "list", "nickname", "notifications", "remove", "removeall", "requests"
    );
    private static final List<String> PARTY_SUBCOMMANDS = List.of(
            "accept", "chat", "demote", "disband", "invite", "kick", "kickoffline", "leave", "list", "mute", "poll",
            "private", "promote", "settings", "transfer", "warp"
    );
    private static final Set<String> FRIEND_TARGET_SUBCOMMANDS = Set.of("remove", "best", "nickname");
    private static final Set<String> NEW_FRIEND_SUBCOMMANDS = Set.of("add", "accept", "deny");
    private static final Set<String> PLAYER_COMMANDS = Set.of("w", "msg", "tell", "boop", "boo", "visit", "invite", "ah", "pv", "trade");
    private static final Pattern USERNAME = Pattern.compile("^\\w{3,16}$");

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
                if (position == 2 && NEW_FRIEND_SUBCOMMANDS.contains(argument)) yield lobbyPlayers(true);
                if (position == 2 && argument.equals("list")) yield List.of("best");
                yield List.of();
            }
            case "p", "party" -> {
                if (position == 1) {
                    List<String> options = new ArrayList<>(PARTY_SUBCOMMANDS);
                    options.addAll(players());
                    yield options;
                }
                if (position == 2 && argument.equals("invite")) yield players();
                yield List.of();
            }
            case "g", "guild" -> position == 2 && argument.equals("invite") ? players() : List.of();
            default -> position == 1 && PLAYER_COMMANDS.contains(command) ? players() : List.of();
        };
    }

    private static List<String> players() {
        List<String> names = new ArrayList<>(FriendsManager.friendNames());
        names.addAll(lobbyPlayers(false));
        return names;
    }

    private static List<String> lobbyPlayers(boolean excludeFriends) {
        Minecraft client = Minecraft.getInstance();
        UUID self = client.player == null ? null : client.player.getUUID();
        TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        ClientPacketListener connection = client.getConnection();
        if (connection != null) {
            for (PlayerInfo info : connection.getOnlinePlayers()) {
                GameProfile profile = info.getProfile();
                addPlayer(names, profile.id(), profile.name(), self);
            }
        }

        if (client.level != null) {
            for (AbstractClientPlayer player : client.level.players()) {
                addPlayer(names, player.getUUID(), player.getGameProfile().name(), self);
            }
        }

        if (excludeFriends) names.removeAll(FriendsManager.friendNames());
        return new ArrayList<>(names);
    }

    private static void addPlayer(Set<String> names, UUID id, String name, UUID self) {
        if (id == null || name == null || id.version() != 4 || id.equals(self)) return;
        if (USERNAME.matcher(name).matches()) names.add(name);
    }

    private static boolean isOnHypixel() {
        ServerData server = Minecraft.getInstance().getCurrentServer();
        return server != null && server.ip != null && server.ip.toLowerCase(Locale.ROOT).contains("hypixel");
    }
}
