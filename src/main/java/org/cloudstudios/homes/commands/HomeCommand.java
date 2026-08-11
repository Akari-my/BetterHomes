package org.cloudstudios.homes.commands;

import org.bukkit.entity.Player;
import org.cloudstudios.homes.BetterHomes;
import org.cloudstudios.mlib.command.CommandContext;
import org.cloudstudios.mlib.command.annotation.Command;
import org.cloudstudios.mlib.command.annotation.Sub;

/**
 * /home — opens the homes GUI. and /home reload reloads the configuration.
 */
@Command(name = "home", aliases = {"homes"}, description = "Open your homes menu")
public final class HomeCommand {

    private final BetterHomes plugin;

    public HomeCommand(BetterHomes plugin) {
        this.plugin = plugin;
    }

    @Sub(value = "", playerOnly = true)
    public void open(CommandContext ctx) {
        plugin.homeMenu().open((Player) ctx.sender());
    }

    @Sub(value = "reload", permission = "betterhomes.reload")
    public void reload(CommandContext ctx) {
        plugin.framework().config().reloadAll();
        plugin.messages().reload();
        plugin.messages().send(ctx.sender(), "config-reloaded");
    }
}
