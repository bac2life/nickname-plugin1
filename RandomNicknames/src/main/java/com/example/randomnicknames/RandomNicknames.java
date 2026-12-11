
package com.example.randomnicknames;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Scoreboard;
import org.bukkit.Team;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class RandomNicknames extends JavaPlugin implements Listener {

    private final Map<UUID, String> nicknames = new ConcurrentHashMap<>();
    private final Map<UUID, String> originalNames = new ConcurrentHashMap<>();
    private final Set<UUID> safePlayers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> customPlayers = ConcurrentHashMap.newKeySet();
    private final Set<String> usedNames = ConcurrentHashMap.newKeySet();

    private volatile boolean nickingActive;

    private static final String[] LEFT = {
        "bio", "flame", "pixel", "shadow", "void", "frost",
        "rapid", "toxic", "lunar", "solar", "silent", "crazy",
        "swift", "cloud", "neon", "ghost", "blaze", "storm",
        "nova", "echo", "hyper", "icy", "mango", "raven",
        "cosmic", "mini", "dark", "wild", "chill", "ruby",
        "alpha", "omega", "crystal", "drift", "venom", "aqua",
        "night", "sunny", "sniper"
    };

    private static final String[] RIGHT = {
        "fox", "wolf", "cat", "byte", "king", "cube",
        "ninja", "bear", "duck", "bird", "miner", "craft",
        "blade", "storm", "wave", "spark", "plays", "bot",
        "ghost", "rider", "toast", "berry", "dragon", "panda",
        "tiger", "fury", "vibe", "quest", "rocket", "slime",
        "myst", "demon", "angel", "fish", "star", "fire",
        "ice", "leaf", "stone", "ace"
    };

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadState();

        Bukkit.getPluginManager().registerEvents(this, this);

        for (Player player : Bukkit.getOnlinePlayers()) {
            applyIfNeeded(player);
        }

        getLogger().info("RandomNicknames enabled.");
    }

    private void loadState() {
        var config = getConfig();

        nickingActive = config.getBoolean("nicking-active", false);

        loadUuidSet(config.getStringList("safe-players"), safePlayers);
        loadUuidSet(config.getStringList("custom-players"), customPlayers);

        if (config.isConfigurationSection("nicknames")) {
            for (String key : Objects.requireNonNull(
                    config.getConfigurationSection("nicknames")).getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    String nick = config.getString("nicknames." + key);

                    if (nick != null) {
                        nicknames.put(id, nick);
                        usedNames.add(nick.toLowerCase(Locale.ROOT));
                    }
                } catch (IllegalArgumentException ignored) {}
            }
        }

        if (config.isConfigurationSection("original-names")) {
            for (String key : Objects.requireNonNull(
                    config.getConfigurationSection("original-names")).getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    String original = config.getString("original-names." + key);

                    if (original != null) {
                        originalNames.put(id, original);
                    }
                } catch (IllegalArgumentException ignored) {}
            }
        }
    }

    private void loadUuidSet(List<String> values, Set<UUID> destination) {
        for (String value : values) {
            try {
                destination.add(UUID.fromString(value));
            } catch (IllegalArgumentException ignored) {}
        }
    }

    private void saveState() {
        getConfig().set("nicking-active", nickingActive);

        getConfig().set("safe-players",
            safePlayers.stream().map(UUID::toString).toList());

        getConfig().set("custom-players",
            customPlayers.stream().map(UUID::toString).toList());

        getConfig().set("nicknames", null);
        for (var entry : nicknames.entrySet()) {
            getConfig().set("nicknames." + entry.getKey(), entry.getValue());
        }

        getConfig().set("original-names", null);
        for (var entry : originalNames.entrySet()) {
            getConfig().set("original-names." + entry.getKey(), entry.getValue());
        }

        saveConfig();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTask(this, () -> {
            if (event.getPlayer().isOnline()) {
                applyIfNeeded(event.getPlayer());
            }
        });
    }

    private void applyIfNeeded(Player player) {
        UUID id = player.getUniqueId();

        if (safePlayers.contains(id)) {
            restore(player);
            return;
        }

        if (customPlayers.contains(id)) {
            String customNick = nicknames.get(id);

            if (customNick != null) {
                originalNames.putIfAbsent(id, player.getName());
                applyNick(player, customNick);
            }
            return;
        }

        if (!nickingActive) {
            restore(player);
            return;
        }

        originalNames.putIfAbsent(id, player.getName());

        String nick = nicknames.computeIfAbsent(
            id, ignored -> generateUniqueNick()
        );

        applyNick(player, nick);
        saveState();
    }

    private void applyNick(Player player, String nick) {
        // Keep the real Minecraft profile name unchanged.
        // This allows normal player targeting and teleport commands.

        Component name = Component.text(nick);

        player.playerListName(name);
        player.displayName(name);

        // Use a scoreboard team to display the nickname above the player's head.
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();

        String teamName = getTeamName(player);
        Team oldTeam = scoreboard.getTeam(teamName);

        if (oldTeam != null) {
            oldTeam.unregister();
        }

        Team team = scoreboard.registerNewTeam(teamName);
        team.addEntry(player.getName());
        team.prefix(name);
        team.setOption(
            Team.Option.NAME_TAG_VISIBILITY,
            Team.OptionStatus.ALWAYS
        );
    }

    private void restore(Player player) {
        player.playerListName(null);
        player.displayName(Component.text(player.getName()));

        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam(getTeamName(player));

        if (team != null) {
            team.unregister();
        }
    }

    private String getTeamName(Player player) {
        return "rn" + player.getUniqueId().toString().replace("-", "").substring(0, 13);
    }

    private String generateUniqueNick() {
        Random random = new Random();

        for (int i = 0; i < 10000; i++) {
            String candidate;
            int style = random.nextInt(3);

            if (style == 0) {
                candidate = LEFT[random.nextInt(LEFT.length)]
                    + "_" + (1 + random.nextInt(999));
            } else if (style == 1) {
                candidate = RIGHT[random.nextInt(RIGHT.length)]
                    + (1 + random.nextInt(999));
            } else {
                candidate = LEFT[random.nextInt(LEFT.length)]
                    + RIGHT[random.nextInt(RIGHT.length)];
            }

            if (candidate.length() <= 16 &&
                usedNames.add(candidate.toLowerCase(Locale.ROOT))) {
                return candidate;
            }
        }

        String fallback;
        do {
            fallback = "player_" + (10000 + random.nextInt(90000));
        } while (!usedNames.add(fallback.toLowerCase(Locale.ROOT)));

        return fallback;
    }

    private boolean nickAlreadyUsed(String nick, UUID ignoredPlayer) {
        for (var entry : nicknames.entrySet()) {
            if (!entry.getKey().equals(ignoredPlayer) &&
                entry.getValue().equalsIgnoreCase(nick)) {
                return true;
            }
        }
        return false;
    }

    private Player findNick(String nick) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            String playerNick = nicknames.get(player.getUniqueId());

            if (playerNick != null && playerNick.equalsIgnoreCase(nick)) {
                return player;
            }

            if (player.getName().equalsIgnoreCase(nick)) {
                return player;
            }
        }

        return null;
    }

    @Override
    public boolean onCommand(
        CommandSender sender,
        Command command,
        String label,
        String[] args
    ) {
        String cmd = command.getName().toLowerCase(Locale.ROOT);

        if (!sender.hasPermission("randomnicknames.admin")) {
            sender.sendMessage(Component.text(
                "You don't have permission to use this command."
            ));
            return true;
        }

        if (cmd.equals("nickall")) {
            nickingActive = true;
            int changed = 0;

            for (Player player : Bukkit.getOnlinePlayers()) {
                UUID id = player.getUniqueId();

                if (safePlayers.contains(id) || customPlayers.contains(id)) {
                    continue;
                }

                originalNames.putIfAbsent(id, player.getName());

                String nick = nicknames.computeIfAbsent(
                    id, ignored -> generateUniqueNick()
                );

                applyNick(player, nick);
                changed++;
            }

            saveState();
            sender.sendMessage(Component.text(
                "Random nicknames applied to " + changed + " player(s)."
            ));
            return true;
        }

        if (cmd.equals("unnick")) {
            if (args.length == 0) {
                nickingActive = false;

                for (Player player : Bukkit.getOnlinePlayers()) {
                    restore(player);
                }

                nicknames.clear();
                originalNames.clear();
                customPlayers.clear();
                usedNames.clear();

                saveState();
                sender.sendMessage(Component.text("Everyone has been unnicked."));
                return true;
            }

            if (args.length == 1) {
                Player target = Bukkit.getPlayerExact(args[0]);

                if (target == null) {
                    sender.sendMessage(Component.text("That player must be online."));
                    return true;
                }

                UUID id = target.getUniqueId();
                restore(target);

                String oldNick = nicknames.remove(id);
                if (oldNick != null) {
                    usedNames.remove(oldNick.toLowerCase(Locale.ROOT));
                }

                originalNames.remove(id);
                customPlayers.remove(id);
                safePlayers.add(id);

                saveState();
                sender.sendMessage(Component.text(
                    target.getName() + " has been unnicked and protected."
                ));
                return true;
            }

            sender.sendMessage(Component.text("Usage: /unnick [player]"));
            return true;
        }

        if (cmd.equals("customnick")) {
            if (args.length != 2) {
                sender.sendMessage(Component.text(
                    "Usage: /customnick <player> <nickname>"
                ));
                return true;
            }

            Player target = Bukkit.getPlayerExact(args[0]);

            if (target == null) {
                sender.sendMessage(Component.text("That player must be online."));
                return true;
            }

            String nick = args[1];

            if (!nick.matches("[A-Za-z0-9_]{1,16}")) {
                sender.sendMessage(Component.text(
                    "Nicknames must be 1-16 characters and use letters, numbers or underscores."
                ));
                return true;
            }

            UUID id = target.getUniqueId();

            if (nickAlreadyUsed(nick, id)) {
                sender.sendMessage(Component.text("That nickname is already being used."));
                return true;
            }

            originalNames.putIfAbsent(id, target.getName());

            String oldNick = nicknames.put(id, nick);
            if (oldNick != null) {
                usedNames.remove(oldNick.toLowerCase(Locale.ROOT));
            }

            usedNames.add(nick.toLowerCase(Locale.ROOT));
            customPlayers.add(id);
            safePlayers.remove(id);

            applyNick(target, nick);
            saveState();

            sender.sendMessage(Component.text(
                target.getName() + " now has the custom nickname " + nick + "."
            ));
            return true;
        }

        if (cmd.equals("safenick") || cmd.equals("unsafenick")) {
            if (args.length != 1) {
                sender.sendMessage(Component.text("Usage: /" + cmd + " <player>"));
                return true;
            }

            Player online = Bukkit.getPlayerExact(args[0]);
            OfflinePlayer target = online != null
                ? online
                : Bukkit.getOfflinePlayer(args[0]);

            UUID id = target.getUniqueId();

            if (cmd.equals("safenick")) {
                safePlayers.add(id);

                String oldNick = nicknames.remove(id);
                if (oldNick != null) {
                    usedNames.remove(oldNick.toLowerCase(Locale.ROOT));
                }

                customPlayers.remove(id);

                if (online != null) {
                    restore(online);
                }

                originalNames.remove(id);

                sender.sendMessage(Component.text(
                    args[0] + " is now protected from nicknames."
                ));
            } else {
                safePlayers.remove(id);

                sender.sendMessage(Component.text(
                    args[0] + " is no longer protected from nicknames."
                ));

                if (online != null && nickingActive) {
                    applyIfNeeded(online);
                }
            }

            saveState();
            return true;
        }

        if (cmd.equals("tphere")) {
            if (args.length != 1) {
                sender.sendMessage(Component.text("Usage: /tphere <nickname>"));
                return true;
            }

            if (!(sender instanceof Player playerSender)) {
                sender.sendMessage(Component.text("Only a player can use this command."));
                return true;
            }

            Player target = findNick(args[0]);

            if (target == null) {
                sender.sendMessage(Component.text(
                    "No online player found with that nickname."
                ));
                return true;
            }

            if (target.equals(playerSender)) {
                sender.sendMessage(Component.text("You cannot teleport yourself to yourself."));
                return true;
            }

            target.teleport(playerSender.getLocation());

            sender.sendMessage(Component.text(
                "Teleported " + nicknames.getOrDefault(
                    target.getUniqueId(), target.getName()
                ) + " to you."
            ));

            target.sendMessage(Component.text(
                "You were teleported to " + nicknames.getOrDefault(
                    playerSender.getUniqueId(), playerSender.getName()
                ) + "."
            ));

            return true;
        }

        return false;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        String nick = nicknames.get(player.getUniqueId());

        if (nick != null && !safePlayers.contains(player.getUniqueId())) {
            event.setFormat(event.getFormat().replace("%1$s", nick));
        }
    }
}
