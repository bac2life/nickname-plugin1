package com.example.randomnicknames;

import net.kyori.adventure.text.Component;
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
    private final Set<String> usedNames = new HashSet<>();
    private volatile boolean nickingActive;

    private static final String[] LEFT = {"bio", "flame", "pixel", "shadow", "void", "frost", "rapid", "toxic", "lunar", "solar", "silent", "crazy", "swift", "cloud", "neon", "ghost", "blaze", "storm", "nova", "echo", "hyper", "icy", "mango", "raven", "cosmic", "mini", "dark", "wild", "chill", "ruby", "alpha", "omega", "crystal", "drift", "venom", "aqua", "night", "sunny", "sniper", "pixel"};
    private static final String[] RIGHT = {"fox", "wolf", "cat", "byte", "king", "cube", "ninja", "bear", "duck", "bird", "miner", "craft", "blade", "storm", "wave", "spark", "plays", "bot", "ghost", "rider", "toast", "berry", "dragon", "panda", "tiger", "fury", "vibe", "quest", "rocket", "slime", "myst", "demon", "angel", "fish", "star", "fire", "ice", "leaf", "stone", "ace"};

    @Override public void onEnable() {
        saveDefaultConfig();
        loadState();
        Bukkit.getPluginManager().registerEvents(this, this);
        for (Player player : Bukkit.getOnlinePlayers()) applyIfNeeded(player);
        getLogger().info("RandomNicknames enabled.");
    }

    private void loadState() {
        FileConfiguration c = getConfig();
        nickingActive = c.getBoolean("nicking-active", false);
        for (String s : c.getStringList("safe-players")) try { safePlayers.add(UUID.fromString(s)); } catch (IllegalArgumentException ignored) {}
        if (c.isConfigurationSection("nicknames")) for (String key : Objects.requireNonNull(c.getConfigurationSection("nicknames")).getKeys(false)) {
            try { UUID id = UUID.fromString(key); String nick = c.getString("nicknames." + key); if (nick != null) { nicknames.put(id, nick); usedNames.add(nick.toLowerCase(Locale.ROOT)); } } catch (IllegalArgumentException ignored) {}
        }
        if (c.isConfigurationSection("original-names")) for (String key : Objects.requireNonNull(c.getConfigurationSection("original-names")).getKeys(false)) {
            try { UUID id = UUID.fromString(key); String original = c.getString("original-names." + key); if (original != null) originalNames.put(id, original); } catch (IllegalArgumentException ignored) {}
        }
    }

    private void saveState() {
        getConfig().set("nicking-active", nickingActive);
        getConfig().set("safe-players", safePlayers.stream().map(UUID::toString).toList());
        getConfig().set("nicknames", null);
        for (var entry : nicknames.entrySet()) getConfig().set("nicknames." + entry.getKey(), entry.getValue());
        getConfig().set("original-names", null);
        for (var entry : originalNames.entrySet()) getConfig().set("original-names." + entry.getKey(), entry.getValue());
        saveConfig();
    }

    @EventHandler public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTask(this, () -> applyIfNeeded(event.getPlayer()));
    }

    private void applyIfNeeded(Player player) {
        if (!nickingActive || safePlayers.contains(player.getUniqueId())) return;
        originalNames.putIfAbsent(player.getUniqueId(), player.getName());
        String nick = nicknames.computeIfAbsent(player.getUniqueId(), id -> generateUniqueNick());
        applyNick(player, nick);
        saveState();
    }

    private void applyNick(Player player, String nick) {
        // Paper's profile update changes the name clients render above the player's head.
        // getPlayerProfile() returns a copy, so the real account profile is not mutated globally.
        PlayerProfile profile = player.getPlayerProfile();
        profile.setName(nick);
        player.setPlayerProfile(profile);

        Component name = Component.text(nick);
        player.playerListName(name);
        player.displayName(name);
    }

    private void restore(Player player) {
        // Keep the player's current skin/profile properties, but restore the real account name.
        String originalName = originalNames.getOrDefault(player.getUniqueId(), player.getName());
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
            if (style == 0) candidate = LEFT[random.nextInt(LEFT.length)] + "_" + (1 + random.nextInt(999));
            else if (style == 1) candidate = RIGHT[random.nextInt(RIGHT.length)] + (1 + random.nextInt(999));
            else candidate = LEFT[random.nextInt(LEFT.length)] + RIGHT[random.nextInt(RIGHT.length)];
            if (candidate.length() <= 16 && usedNames.add(candidate.toLowerCase(Locale.ROOT))) return candidate;
        }
        String fallback;
        do { fallback = "player_" + (10000 + random.nextInt(90000)); } while (!usedNames.add(fallback.toLowerCase(Locale.ROOT)));
        return fallback;
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase(Locale.ROOT);
        if (cmd.equals("nickall")) {
            if (!sender.hasPermission("randomnicknames.admin")) return noPermission(sender);
            nickingActive = true;
            int changed = 0;
for (Player player : Bukkit.getOnlinePlayers()) {
    if (safePlayers.contains(player.getUniqueId())) continue;
    originalNames.putIfAbsent(player.getUniqueId(), player.getName());
    String nick = nicknames.computeIfAbsent(player.getUniqueId(), id -> generateUniqueNick());
    applyNick(player, nick); changed++;
}
            saveState();
            sender.sendMessage(Component.text("Random nicknames applied to " + changed + " player(s)."));
            return true;
        }
if (cmd.equals("unnick")) {
    if (!sender.hasPermission("randomnicknames.admin")) return noPermission(sender);

    if (args.length == 0) {
        nickingActive = false;
        for (Player player : Bukkit.getOnlinePlayers()) {
            restore(player);
        }
        nicknames.clear();
        originalNames.clear();
        usedNames.clear();
        customPlayers.clear();
        saveState();
        sender.sendMessage(Component.text("Everyone has been unnicked."));
        return true;
    }

    if (args.length == 1) {
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage(Component.text("Player must be online."));
            return true;
        }

        UUID id = target.getUniqueId();
        restore(target);
        nicknames.remove(id);
        customPlayers.remove(id);
        safePlayers.add(id);
        saveState();

        sender.sendMessage(Component.text(target.getName() + " has been unnicked."));
        return true;
    }

    sender.sendMessage(Component.text("Usage: /unnick [player]"));
    return true;
}
        if (cmd.equals("safenick") || cmd.equals("unsafenick")) {
            if (!sender.hasPermission("randomnicknames.admin")) return noPermission(sender);
            if (args.length != 1) { sender.sendMessage(Component.text("Usage: /" + cmd + " <player>")); return true; }
            Player online = Bukkit.getPlayerExact(args[0]);
            OfflinePlayer target = online != null ? online : Bukkit.getOfflinePlayer(args[0]);
            UUID id = target.getUniqueId();
            if (cmd.equals("safenick")) {
                safePlayers.add(id);
                nicknames.remove(id);
                if (online != null) restore(online);
                sender.sendMessage(Component.text(args[0] + " is now protected from /nickall."));
            } else {
                safePlayers.remove(id);
                sender.sendMessage(Component.text(args[0] + " is no longer protected from /nickall."));
                if (online != null && nickingActive) applyIfNeeded(online);
            }
            saveState();
            return true;
        }
        return false;
    }

    private boolean noPermission(CommandSender sender) { sender.sendMessage(Component.text("You don't have permission to use this command.")); return true; }

    @EventHandler public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        String nick = nicknames.get(player.getUniqueId());
        if (nickingActive && nick != null && !safePlayers.contains(player.getUniqueId())) event.setFormat(event.getFormat().replace("%1$s", nick));
    }
}
