package org.cloudstudios.homes.services;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.cloudstudios.homes.models.Home;
import org.cloudstudios.homes.repositories.HomeRepository;
import org.cloudstudios.mlib.config.Config;
import org.cloudstudios.mlib.messages.MessageService;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Business logic for homes: set, delete, list, limits and name rules.
 */
public final class HomesService {

    public enum SetResult { CREATED, UPDATED, MAX_REACHED, INVALID_NAME }

    private final HomeRepository repo;
    private final Config config;
    private final MessageService messages;

    public HomesService(HomeRepository repo, Config config, MessageService messages) {
        this.repo = repo;
        this.config = config;
        this.messages = messages;
    }

    public List<Home> homes(UUID uuid) {
        return repo.findByPlayer(uuid);
    }

    public Optional<Home> find(UUID uuid, String name) {
        return repo.findByPlayerAndName(uuid, name);
    }

    public boolean delete(Player player, String name) {
        return repo.deleteByPlayerAndName(player.getUniqueId(), name);
    }

    /**
     * Creates or moves a home for the player.
     * The name is sanitized before being stored.
     */
    public SetResult set(Player player, String name) {
        String normalized = sanitize(name);
        if (normalized == null) {
            return SetResult.INVALID_NAME;
        }

        Optional<Home> existing = repo.findByPlayerAndName(player.getUniqueId(), normalized);
        if (existing.isEmpty()) {
            long count = repo.countByPlayer(player.getUniqueId());
            int max = maxHomes();
            if (max > 0 && count >= max) {
                return SetResult.MAX_REACHED;
            }
        }

        Location loc = player.getLocation();
        Home home = new Home(
                player.getUniqueId(),
                normalized,
                loc.getWorld() == null ? "" : loc.getWorld().getName(),
                loc.getX(), loc.getY(), loc.getZ(),
                loc.getYaw(), loc.getPitch());
        return repo.save(home) ? SetResult.UPDATED : SetResult.CREATED;
    }

    /**
     * First name that doesn't collide yet, based on {@code base}
     * (e.g. "home", "home1", "home2", ...).
     */
    public String suggestName(UUID uuid, String base) {
        String safe = sanitize(base);
        if (safe == null) {
            safe = "home";
        }
        Set<String> existing = repo.findByPlayer(uuid).stream()
                .map(Home::name)
                .collect(Collectors.toSet());
        if (!existing.contains(safe)) {
            return safe;
        }
        int i = 1;
        while (existing.contains(safe + i)) {
            i++;
        }
        return safe + i;
    }

    public String defaultName() {
        return config.getString("settings.default-home-name", "home");
    }

    public int maxHomes() {
        return config.getInt("settings.max-homes-per-player", 10);
    }

    public int teleportCooldownSeconds() {
        return config.getInt("settings.teleport-cooldown-seconds", 0);
    }

    public MessageService messages() {
        return messages;
    }

    /**
     * Normalizes a home name: trimmed, max 24 chars, only letters/numbers/
     * spaces/dash/underscore. Returns {@code null} if invalid.
     */
    public static String sanitize(String name) {
        if (name == null) {
            return null;
        }
        String s = name.trim().replaceAll("\\s+", " ");
        if (s.isEmpty()) {
            return null;
        }
        if (s.length() > 24) {
            return null;
        }
        if (!s.matches("[a-zA-Z0-9 _-]+")) {
            return null;
        }
        return s;
    }
}
