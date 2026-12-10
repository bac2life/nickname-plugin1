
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
import org.bukkit.profile.PlayerTextures;
import com.destroystokyo.paper.profile.PlayerProfile;

import java.net.URL;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class RandomNicknames extends JavaPlugin implements Listener {

    private final Map<UUID, String> nicknames = new ConcurrentHashMap<>();
    private final Map<UUID, String> originalNames = new ConcurrentHashMap<>();

    private final Set<UUID> safePlayers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> customPlayers = ConcurrentHashMap.newKeySet();
    private final Set<String> usedNames = ConcurrentHashMap.newKeySet();

    private final Map<UUID, SkinData> originalSkins = new ConcurrentHashMap<>();
    private final Set<UUID> safeSkinPlayers = ConcurrentHashMap.newKeySet();

    private volatile boolean nickingActive;
    private volatile boolean randomSkinActive;

    private record SkinData(String url, String model) {}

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

    private static final String[] SKIN_ACCOUNTS = {
        "Notch", "jeb_", "Dream", "Technoblade",
        "CaptainSparklez", "DanTDM", "Skeppy",
        "GeorgeNotFound", "Sapnap", "BadBoyHalo",
        "TommyInnit", "Tubbo", "Ranboo",
        "WilburSoot", "Philza", "Purpled",
        "Fruitberries", "Illumina", "ClownPierce",
        "Grian", "MumboJumbo", "GoodTimesWithScar",
        "SmallishBeans", "LDShadowLady", "ImpulseSV",
        "EthosLab", "VintageBeef", "Keralis",
        "Stampylonghead", "PopularMMOs", "PrestonPlayz"
    };

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadState();

        Bukkit.getPluginManager().registerEvents(this, this);

        for (Player player : Bukkit.getOnlinePlayers()) {
            applyIfNeeded(player);

            if (randomSkinActive && !safeSkinPlayers.contains(player.getUniqueId())) {
                applyRandomSkin(player);
            }
        }

        getLogger().info("RandomNicknames enabled.");
    }

    private void loadState() {
        FileConfiguration c = getConfig();

        nickingActive = c.getBoolean("nicking-active", false);
        randomSkinActive = c.getBoolean("random-skin-active", false);

        loadUuidSet(c.getStringList("safe-players"), safePlayers);
        loadUuidSet(c.getStringList("custom-players"), customPlayers);
        loadUuidSet(c.getStringList("safe-skin-players"), safeSkinPlayers);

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
                } catch (IllegalArgumentException ignored) {}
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
                } catch (IllegalArgumentException ignored) {}
            }
        }

        if (c.isConfigurationSection("original-skins")) {
            for (String key : Objects.requireNonNull(
                    c.getConfigurationSection("original-skins")).getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    String url = c.getString("original-skins." + key + ".url", "");
                    String model = c.getString("original-skins." + key + ".model", "CLASSIC");

                    originalSkins.put(id, new SkinData(url, model));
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
        getConfig().set("random-skin-active", randomSkinActive);

        getConfig().set("safe-players",
            safePlayers.stream().map(UUID::toString).toList());
        getConfig().set("custom-players",
            customPlayers.stream().map(UUID::toString).toList());
        getConfig().set("safe-skin-players",
            safeSkinPlayers.stream().map(UUID::toString).toList());

        getConfig().set("nicknames", null);
        for (var entry : nicknames.entrySet()) {
            getConfig().set("nicknames." + entry.getKey(), entry.getValue());
        }

        getConfig().set("original-names", null);
        for (var entry : originalNames.entrySet()) {
            getConfig().set("original-names." + entry.getKey(), entry.getValue());
        }

        getConfig().set("original-skins", null);
        for (var entry : originalSkins.entrySet()) {
            String path = "original-skins." + entry.getKey();
            getConfig().set(path + ".url", entry.getValue().url());
            getConfig().set(path + ".model", entry.getValue().model());
        }

        saveConfig();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTask(this, () -> {
            Player player = event.getPlayer();

            applyIfNeeded(player);

            UUID id = player.getUniqueId();

            if (safeSkinPlayers.contains(id) || !randomSkinActive) {
                restoreSkin(player);
            } else {
                applyRandomSkin(player);
            }
        });
    }

    private void applyIfNeeded(Player player) {
        UUID id = player.getUniqueId();

        if (safePlayers.contains(id)) {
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
            id, ignored -> generateUniqueNick()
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
            player.getUniqueId(), player.getName()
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

    private void rememberOriginalSkin(Player player) {
        UUID id = player.getUniqueId();

        if (originalSkins.containsKey(id)) {
            return;
        }

        PlayerProfile profile = player.getPlayerProfile();
        URL skin = profile.getTextures().getSkin();

        originalSkins.put(id, new SkinData(
            skin == null ? "" : skin.toString(),
            profile.getTextures().getSkinModel().name()
        ));
    }

    private void restoreSkin(Player player) {
        UUID id = player.getUniqueId();
        SkinData saved = originalSkins.get(id);

        if (saved == null) {
            return;
        }

        try {
            PlayerProfile profile = player.getPlayerProfile();

            URL url = saved.url().isEmpty()
                ? null
                : new URL(saved.url());

            PlayerTextures.SkinModel model =
                PlayerTextures.SkinModel.valueOf(saved.model());

            profile.getTextures().setSkin(url, model);
            player.setPlayerProfile(profile);

            originalSkins.remove(id);
            saveState();

        } catch (Exception exception) {
            getLogger().warning("Could not restore skin for " + player.getName()
                + ": " + exception.getMessage());
        }
    }

    private void applyRandomSkin(Player player) {
        if (!randomSkinActive ||
            safeSkinPlayers.contains(player.getUniqueId())) {
            return;
        }

        rememberOriginalSkin(player);
        saveState();

        String account = SKIN_ACCOUNTS[
            new Random().nextInt(SKIN_ACCOUNTS.length)
        ];

        PlayerProfile sourceProfile = Bukkit.createProfile(account);

        sourceProfile.update().thenAccept(updatedProfile -> {
            Bukkit.getScheduler().runTask(this, () -> {
                if (!randomSkinActive ||
                    !player.isOnline() ||
                    safeSkinPlayers.contains(player.getUniqueId())) {
                    return;
                }

                URL skin = updatedProfile.getTextures().getSkin();

                if (skin == null) {
                    getLogger().warning("No skin found for " + account);
                    return;
                }

                PlayerProfile targetProfile = player.getPlayerProfile();

                targetProfile.getTextures().setSkin(
                    skin,
                    updatedProfile.getTextures().getSkinModel()
                );

                player.setPlayerProfile(targetProfile);

                // Hide the player from everyone else.
                for (Player viewer : Bukkit.getOnlinePlayers()) {
                    if (!viewer.equals(player)) {
                        viewer.hidePlayer(this, player);
                    }
                }

                // Show the player again after a short delay.
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    if (!player.isOnline()) {
                        return;
                    }

                    for (Player viewer : Bukkit.getOnlinePlayers()) {
                        if (!viewer.equals(player)) {
                            viewer.showPlayer(this, player);
                        }
                    }

                    player.sendMessage(Component.text(
                        "Your random skin has been applied!"
                    ));

                    getLogger().info(
                        "Applied random skin from " + account +
                        " to " + player.getName()
                    );
                }, 2L);
            });
        }).exceptionally(error -> {
            getLogger().warning("Could not fetch skin for " + account
                + ": " + error.getMessage());
            return null;
        });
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
            return noPermission(sender);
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

        if (cmd.equals("randomskin")) {
            randomSkinActive = true;
            int changed = 0;

            for (Player player : Bukkit.getOnlinePlayers()) {
                if (safeSkinPlayers.contains(player.getUniqueId())) {
                    continue;
                }

                applyRandomSkin(player);
                changed++;
            }

            saveState();
            sender.sendMessage(Component.text(
                "Random skins are being applied to " + changed + " player(s)."
            ));
            return true;
        }

        if (cmd.equals("unrandomskin")) {
            randomSkinActive = false;
            int restored = 0;

            for (Player player : Bukkit.getOnlinePlayers()) {
                if (originalSkins.containsKey(player.getUniqueId())) {
                    restoreSkin(player);
                    restored++;
                }
            }

            saveState();
            sender.sendMessage(Component.text(
                "Restoring original skins for " + restored + " player(s)."
            ));
            return true;
        }

        if (cmd.equals("saferandomskin") || cmd.equals("unsaferandomskin")) {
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

            if (cmd.equals("saferandomskin")) {
                safeSkinPlayers.add(id);

                if (online != null) {
                    restoreSkin(online);
                }

                sender.sendMessage(Component.text(
                    args[0] + " is now protected from random skins."
                ));
            } else {
                safeSkinPlayers.remove(id);

                sender.sendMessage(Component.text(
                    args[0] + " is no longer protected from random skins."
                ));

                if (online != null && randomSkinActive) {
                    applyRandomSkin(online);
                }
            }

            saveState();
            return true;
        }

        return false;
    }

    private boolean noPermission(CommandSender sender) {
        sender.sendMessage(Component.text(
            "You don't have permission to use this command."
        ));
        return true;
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
