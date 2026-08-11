package org.cloudstudios.homes.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.cloudstudios.homes.BetterHomes;
import org.cloudstudios.homes.models.Home;
import org.cloudstudios.homes.services.HomesService;
import org.cloudstudios.mlib.config.Config;
import org.cloudstudios.mlib.gui.Menu;
import org.cloudstudios.mlib.gui.MenuBuilder;
import org.cloudstudios.mlib.item.ItemBuilder;
import org.cloudstudios.mlib.scheduler.TaskHandle;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * All clicks and drags are cancelled, so items can never be moved.
 */
public final class HomeMenu {

    private static final int CREATE_SLOT = 3;
    private static final int LIST_SLOT = 5;
    private static final int MAIN_SIZE = 9;
    private static final Duration NAME_INPUT_TIMEOUT = Duration.ofSeconds(30);

    private final BetterHomes plugin;
    private final Map<UUID, TaskHandle> pendingTeleports = new ConcurrentHashMap<>();
    private final Map<UUID, TaskHandle> pendingNameInputs = new ConcurrentHashMap<>();

    public HomeMenu(BetterHomes plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        plugin.framework().menus().open(buildMain(player), player);
    }

    public boolean hasPendingInput(UUID uuid) {
        return pendingNameInputs.containsKey(uuid);
    }

    /**
     * Handles the chat message of a player who is naming a new home.
     * Must run on the main thread (HomesService touches Bukkit and the DB).
     */
    public void onChatInput(Player player, String raw) {
        stopNameInput(player.getUniqueId());

        if (raw.equalsIgnoreCase("cancel")) {
            plugin.messages().send(player, "input-cancelled");
            open(player);
            return;
        }

        String name = HomesService.sanitize(raw);
        if (name == null) {
            plugin.messages().send(player, "invalid-name");
            startNameInput(player);
            return;
        }

        switch (plugin.homes().set(player, name)) {
            case MAX_REACHED -> {
                plugin.messages().send(player, "max-homes-reached", "max", plugin.homes().maxHomes());
                open(player);
            }
            case INVALID_NAME -> {
                plugin.messages().send(player, "invalid-name");
                startNameInput(player);
            }
            case UPDATED -> {
                plugin.messages().send(player, "home-updated", "name", name);
                playSound(player, Sound.ENTITY_PLAYER_LEVELUP);
                open(player);
            }
            default -> {
                plugin.messages().send(player, "home-set", "name", name);
                playSound(player, Sound.ENTITY_PLAYER_LEVELUP);
                open(player);
            }
        }
    }

    /** Clears any pending name input (e.g. when the player quits). */
    public void cancelNameInput(UUID uuid) {
        stopNameInput(uuid);
    }

    private Menu buildMain(Player player) {
        Config cfg = plugin.config();
        return Menu.builder()
                .title(cfg.getString("gui.title", "<shadow:black><bold><gradient:#87cefa:#38b6ff>Homes</gradient></bold>"))
                .size(MAIN_SIZE)
                .cancelAllClicks(true)
                .item(CREATE_SLOT, createItem(cfg),
                        (item, event) -> onCreate((Player) event.getWhoClicked()))
                .item(LIST_SLOT, listItem(cfg),
                        (item, event) -> onOpenList((Player) event.getWhoClicked()))
                .build();
    }

    private Menu buildList(Player player) {
        Config cfg = plugin.config();
        List<Home> homes = plugin.homes().homes(player.getUniqueId());
        int size = computeListSize(homes.size());

        MenuBuilder builder = Menu.builder()
                .title(cfg.getString("gui.list-title", "<shadow:black><bold><gradient:#87cefa:#38b6ff>Your homes</gradient></bold>"))
                .size(size)
                .cancelAllClicks(true)
                .item(size - 1, backItem(cfg),
                        (item, event) -> open((Player) event.getWhoClicked()));

        for (int slot = 0; slot < homes.size() && slot < size - 1; slot++) {
            Home h = homes.get(slot);
            builder.item(slot, homeIcon(cfg, h),
                    (item, event) -> onHomeClick((Player) event.getWhoClicked(), h, event));
        }
        return builder.build();
    }

    private ItemStack createItem(Config cfg) {
        Material material = material(cfg.getString("gui.create-item.material", "LIME_DYE"),
                Material.LIME_DYE);
        return ItemBuilder.of(material)
                .name(cfg.getString("gui.create-item.name", "<green>Create a new home"))
                .lore(messagesList("messages.gui-create-lore").toArray(new String[0]))
                .build();
    }

    private ItemStack listItem(Config cfg) {
        Material material = material(cfg.getString("gui.list-item.material", "CHEST"),
                Material.CHEST);
        return ItemBuilder.of(material)
                .name(cfg.getString("gui.list-item.name", "<yellow>Home list"))
                .lore(messagesList("messages.gui-list-lore").toArray(new String[0]))
                .build();
    }

    private ItemStack homeIcon(Config cfg, Home home) {
        Material material = material(cfg.getString("gui.home-item.material", "RED_BED"),
                Material.RED_BED);
        String name = cfg.getString("gui.home-item.name", "<yellow>{name}").replace("{name}", home.name());
        List<String> lore = plugin.messagesConfig().getStringList("messages.gui-home-lore").stream()
                .map(line -> line
                        .replace("{world}", home.world())
                        .replace("{x}", String.format("%.1f", home.x()))
                        .replace("{y}", String.format("%.1f", home.y()))
                        .replace("{z}", String.format("%.1f", home.z())))
                .toList();
        return ItemBuilder.of(material)
                .name(name)
                .lore(lore.toArray(new String[0]))
                .build();
    }

    private ItemStack backItem(Config cfg) {
        Material material = material(cfg.getString("gui.back-item.material", "ARROW"),
                Material.ARROW);
        return ItemBuilder.of(material)
                .name(cfg.getString("gui.back-item.name", "<gray>Back"))
                .lore(messagesList("messages.gui-back-lore").toArray(new String[0]))
                .build();
    }

    private void onCreate(Player player) {
        if (hasPendingInput(player.getUniqueId())) {
            plugin.messages().send(player, "name-input-pending");
            return;
        }
        player.closeInventory();
        startNameInput(player);
    }

    private void startNameInput(Player player) {
        UUID uuid = player.getUniqueId();
        plugin.messages().send(player, "name-input-prompt");
        TaskHandle handle = plugin.framework().scheduler()
                .runLater(NAME_INPUT_TIMEOUT, () -> {
                    if (pendingNameInputs.remove(uuid) != null && player.isOnline()) {
                        plugin.messages().send(player, "name-input-timeout");
                    }
                });
        pendingNameInputs.put(uuid, handle);
    }

    private void stopNameInput(UUID uuid) {
        TaskHandle handle = pendingNameInputs.remove(uuid);
        if (handle != null) {
            handle.cancel();
        }
    }

    private void onOpenList(Player player) {
        plugin.framework().menus().open(buildList(player), player);
    }

    private void onHomeClick(Player player, Home home, InventoryClickEvent event) {
        if (event.isLeftClick()) {
            if (plugin.homes().delete(player, home.name())) {
                plugin.messages().send(player, "home-deleted", "name", home.name());
            }
            onOpenList(player);
            return;
        }
        if (event.isRightClick()) {
            scheduleTeleport(player, home);
        }
    }

    private void scheduleTeleport(Player player, Home home) {
        if (pendingTeleports.containsKey(player.getUniqueId())) {
            plugin.messages().send(player, "teleport-pending");
            return;
        }

        World world = Bukkit.getWorld(home.world());
        if (world == null) {
            plugin.messages().send(player, "world-missing", "name", home.name());
            return;
        }
        Location target = new Location(world, home.x(), home.y(), home.z(), home.yaw(), home.pitch());
        player.closeInventory();

        int cooldown = plugin.homes().teleportCooldownSeconds();
        if (cooldown <= 0) {
            player.teleport(target);
            plugin.messages().send(player, "home-teleported", "name", home.name());
            playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT);
            return;
        }

        UUID uuid = player.getUniqueId();
        int[] remaining = {cooldown};
        showTeleportTitle(player, home, remaining[0]);
        playSound(player, Sound.UI_BUTTON_CLICK);

        final TaskHandle[] handle = new TaskHandle[1];
        handle[0] = plugin.framework().scheduler()
                .runRepeating(Duration.ofSeconds(1), () -> {
                    if (!player.isOnline()) {
                        pendingTeleports.remove(uuid);
                        handle[0].cancel();
                        return;
                    }
                    remaining[0]--;
                    if (remaining[0] <= 0) {
                        pendingTeleports.remove(uuid);
                        handle[0].cancel();
                        player.teleport(target);
                        plugin.messages().send(player, "home-teleported", "name", home.name());
                        playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT);
                        return;
                    }
                    showTeleportTitle(player, home, remaining[0]);
                    playSound(player, Sound.UI_BUTTON_CLICK);
                });
        pendingTeleports.put(uuid, handle[0]);
    }

    /** Shows the teleport countdown as a title + subtitle (no chat message). */
    private void showTeleportTitle(Player player, Home home, int seconds) {
        Component title = plugin.messages().message("teleport-title")
                .prefix("").with("seconds", seconds).render();
        Component subtitle = plugin.messages().message("teleport-subtitle")
                .prefix("").with("name", home.name()).render();
        player.showTitle(Title.title(title, subtitle,
                Title.Times.times(Duration.ofMillis(150), Duration.ofMillis(900), Duration.ofMillis(150))));
    }

    private static void playSound(Player player, Sound sound) {
        player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
    }

    /** List size: one row per 9 homes plus one extra row for the back button. */
    private static int computeListSize(int homeCount) {
        int needed = homeCount + 1;
        int rows = (int) Math.ceil(needed / 9.0) * 9;
        return Math.max(18, Math.min(rows, 54));
    }

    private static Material material(String name, Material fallback) {
        Material material = Material.matchMaterial(name);
        return material != null ? material : fallback;
    }

    private List<String> messagesList(String path) {
        return plugin.messagesConfig().getStringList(path);
    }
}
