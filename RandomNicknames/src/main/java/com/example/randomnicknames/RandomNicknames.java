
package com.example.randomnicknames;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import com.destroystokyo.paper.profile.PlayerProfile;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class RandomNicknames extends JavaPlugin implements Listener {

    private final Map<UUID, String> nicknames = new ConcurrentHashMap<>();
    private final Map<UUID, String> originalNames = new ConcurrentHashMap<>();

    private final Set<UUID> safePlayers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> customPlayers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> unnickedPlayers = ConcurrentHashMap.newKeySet();
    private final Set<String> usedNames = ConcurrentHashMap.newKeySet();

    private volatile boolean nickingActive;
    private volatile boolean nickClarificationEnabled;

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
        FileConfiguration c = getConfig();

        nickingActive = c.getBoolean("nicking-active", false);
        nickClarificationEnabled =
            c.getBoolean("nick-clarification-enabled", true);

        loadUuidList(c.getStringList("safe-players"), safePlayers);
        loadUuidList(c.getStringList("custom-players"), customPlayers);
        loadUuidList(c.getStringList("unnicked-players"), unnickedPlayers);

        if (c.isConfigurationSection("nicknames")) {
            for (String key : Objects.requireNonNull(
                    c.getConfigurationSection("nicknames")).getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    String nick = c.getString("nicknames." + key);

                    if (nick != null) {
                        nicknames.put(id, nick);
                        usedNames.add(nick.toLowerCase(Locale.ROOT));
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        if (c.isConfigurationSection("original-names")) {
            for (String key : Objects.requireNonNull(
                    c.getConfigurationSection("original-names")).getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    String original = c.getString("original-names." + key);

                    if (original != null) {
                        originalNames.put(id, original);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    private void loadUuidList(List<String> values, Set<UUID> target) {
        for (String value : values) {
            try {
                target.add(UUID.fromString(value));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private void saveState() {
        getConfig().set("nicking-active", nickingActive);
        getConfig().set("nick-clarification-enabled", nickClarificationEnabled);

        getConfig().set("safe-players",
            safePlayers.stream().map(UUID::toString).toList());

        getConfig().set("custom-players",
            customPlayers.stream().map(UUID::toString).toList());

        getConfig().set("unnicked-players",
            unnickedPlayers.stream().map(UUID::toString).toList());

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

    private void successMessage(CommandSender sender, String message) {
        if (nickClarificationEnabled) {
            sender.sendMessage(Component.text(message));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();

        if (safePlayers.contains(id) || unnickedPlayers.contains(id)) {
            return;
        }

        String nick = null;

        if (customPlayers.contains(id)) {
            nick = nicknames.get(id);
        } else if (nickingActive) {
            String oldNick = nicknames.remove(id);

            if (oldNick != null) {
                usedNames.remove(oldNick.toLowerCase(Locale.ROOT));
            }

            originalNames.putIfAbsent(id, player.getName());
            nick = generateUniqueNick();
            nicknames.put(id, nick);
        }

        if (nick != null) {
            applyNick(player, nick);

            // Fake nickname join messages ALWAYS remain enabled.
            event.joinMessage(
                Component.text(nick + " joined the game", NamedTextColor.YELLOW)
            );

            saveState();
        }
    }

    private void applyIfNeeded(Player player) {
        UUID id = player.getUniqueId();

        if (safePlayers.contains(id) || unnickedPlayers.contains(id)) {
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
            return;
        }

        originalNames.putIfAbsent(id, player.getName());

        String nick = nicknames.computeIfAbsent(
            id,
            ignored -> generateUniqueNick()
        );

        applyNick(player, nick);
        saveState();
    }

    private void applyNick(Player player, String nick) {
        PlayerProfile profile = player.getPlayerProfile();
        profile.setName(nick);
        player.setPlayerProfile(profile);

        Component name = Component.text(nick);

        player.playerListName(name);
        player.displayName(name);
    }

    private void restore(Player player) {
        String originalName = originalNames.getOrDefault(
            player.getUniqueId(),
            player.getName()
        );

        PlayerProfile profile = player.getPlayerProfile();
        profile.setName(originalName);
        player.setPlayerProfile(profile);

        player.playerListName(null);
        player.displayName(Component.text(originalName));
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

    private void removeOldNickname(UUID id) {
        String oldNick = nicknames.remove(id);

        if (oldNick != null) {
            usedNames.remove(oldNick.toLowerCase(Locale.ROOT));
        }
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

        if (cmd.equals("disablenickclarification")) {
            nickClarificationEnabled = false;
            saveState();
            sender.sendMessage(Component.text(
                "Nick clarification messages disabled."
            ));
            return true;
        }

        if (cmd.equals("enablenickclarification")) {
            nickClarificationEnabled = true;
            saveState();
            sender.sendMessage(Component.text(
                "Nick clarification messages enabled."
            ));
            return true;
        }

        // /nick <player>
        if (cmd.equals("nick")) {
            if (args.length != 1) {
                sender.sendMessage(Component.text("Usage: /nick <player>"));
                return true;
            }

            Player target = Bukkit.getPlayerExact(args[0]);

            if (target == null) {
                sender.sendMessage(Component.text("That player must be online."));
                return true;
            }

            UUID id = target.getUniqueId();

            if (safePlayers.contains(id)) {
                sender.sendMessage(Component.text(
                    "That player is protected by /safenick. Use /unsafenick first."
                ));
                return true;
            }

            removeOldNickname(id);
            originalNames.putIfAbsent(id, target.getName());

            String nick = generateUniqueNick();

            nicknames.put(id, nick);
            customPlayers.add(id);
            unnickedPlayers.remove(id);

            applyNick(target, nick);
            saveState();

            successMessage(sender,
                target.getName() + " received the random nickname " + nick + ".");

            return true;
        }

        // /nickall
        if (cmd.equals("nickall")) {
            nickingActive = true;

            int changed = 0;

            for (Player player : Bukkit.getOnlinePlayers()) {
                UUID id = player.getUniqueId();

                if (safePlayers.contains(id) ||
                    customPlayers.contains(id) ||
                    unnickedPlayers.contains(id)) {
                    continue;
                }

                originalNames.putIfAbsent(id, player.getName());

                String nick = nicknames.computeIfAbsent(
                    id,
                    ignored -> generateUniqueNick()
                );

                applyNick(player, nick);
                changed++;
            }

            saveState();

            successMessage(sender,
                "Random nicknames applied to " + changed + " player(s).");

            return true;
        }

        // /unnick or /unnick <player>
        if (cmd.equals("unnick")) {
            if (args.length == 0) {
                nickingActive = false;

                for (Player player : Bukkit.getOnlinePlayers()) {
                    restore(player);
                }

                nicknames.clear();
                originalNames.clear();
                customPlayers.clear();
                unnickedPlayers.clear();
                usedNames.clear();

                saveState();

                successMessage(sender, "Everyone has been unnicked.");
                return true;
            }

            if (args.length == 1) {
                Player target = Bukkit.getPlayerExact(args[0]);

                if (target == null) {
                    sender.sendMessage(Component.text(
                        "That player must be online."
                    ));
                    return true;
                }

                UUID id = target.getUniqueId();

                restore(target);
                removeOldNickname(id);

                originalNames.remove(id);
                customPlayers.remove(id);
                unnickedPlayers.add(id);

                saveState();

                successMessage(sender,
                    target.getName() + " has been unnicked.");

                return true;
            }

            sender.sendMessage(Component.text("Usage: /unnick [player]"));
            return true;
        }

        // /customnick <player> <nickname>
        if (cmd.equals("customnick")) {
            if (args.length != 2) {
                sender.sendMessage(Component.text(
                    "Usage: /customnick <player> <nickname>"
                ));
                return true;
            }

            Player target = Bukkit.getPlayerExact(args[0]);

            if (target == null) {
                sender.sendMessage(Component.text(
                    "That player must be online."
                ));
                return true;
            }

            String nick = args[1];

            if (!nick.matches("[A-Za-z0-9_]{1,16}")) {
                sender.sendMessage(Component.text(
                    "Nicknames must be 1-16 characters and contain only letters, numbers and underscores."
                ));
                return true;
            }

            UUID id = target.getUniqueId();

            if (nickAlreadyUsed(nick, id)) {
                sender.sendMessage(Component.text(
                    "That nickname is already being used."
                ));
                return true;
            }

            if (safePlayers.contains(id)) {
                sender.sendMessage(Component.text(
                    "That player is protected by /safenick. Use /unsafenick first."
                ));
                return true;
            }

            originalNames.putIfAbsent(id, target.getName());
            removeOldNickname(id);

            nicknames.put(id, nick);
            usedNames.add(nick.toLowerCase(Locale.ROOT));

            customPlayers.add(id);
            unnickedPlayers.remove(id);

            applyNick(target, nick);
            saveState();

            successMessage(sender,
                target.getName() + " now has the custom nickname " + nick + ".");

            return true;
        }

        // /safenick and /unsafenick
        if (cmd.equals("safenick") || cmd.equals("unsafenick")) {
            if (args.length != 1) {
                sender.sendMessage(Component.text(
                    "Usage: /" + cmd + " <player>"
                ));
                return true;
            }

            Player online = Bukkit.getPlayerExact(args[0]);

            OfflinePlayer target = online != null
                ? online
                : Bukkit.getOfflinePlayer(args[0]);

            UUID id = target.getUniqueId();

            if (cmd.equals("safenick")) {
                safePlayers.add(id);
                removeOldNickname(id);
                customPlayers.remove(id);
                unnickedPlayers.remove(id);

                if (online != null) {
                    restore(online);
                }

                originalNames.remove(id);

                successMessage(sender,
                    args[0] + " is now protected from nicknames.");

            } else {
                safePlayers.remove(id);

                successMessage(sender,
                    args[0] + " is no longer protected from nicknames.");

                if (online != null && nickingActive &&
                    !unnickedPlayers.contains(id)) {
                    applyIfNeeded(online);
                }
            }

            saveState();
            return true;
        }

        return false;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();

        String nick = nicknames.get(player.getUniqueId());

        if (nick != null &&
            !safePlayers.contains(player.getUniqueId())) {
            event.setFormat(
                event.getFormat().replace("%1$s", nick)
            );
        }
    }
}
