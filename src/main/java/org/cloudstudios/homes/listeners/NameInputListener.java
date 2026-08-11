package org.cloudstudios.homes.listeners;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.cloudstudios.homes.BetterHomes;

import java.util.UUID;

/**
 * Consumes the next chat message of a player who is naming a new home.
 */
public final class NameInputListener implements Listener {

    private final BetterHomes plugin;

    public NameInputListener(BetterHomes plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        if (!plugin.homeMenu().hasPendingInput(uuid)) {
            return;
        }
        event.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(event.message());
        plugin.framework().scheduler().run(() -> {
            Player online = Bukkit.getPlayer(uuid);
            if (online != null) {
                plugin.homeMenu().onChatInput(online, text);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.homeMenu().cancelNameInput(event.getPlayer().getUniqueId());
    }
}
