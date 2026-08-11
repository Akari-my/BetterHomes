package org.cloudstudios.homes;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.cloudstudios.homes.commands.HomeCommand;
import org.cloudstudios.homes.gui.HomeMenu;
import org.cloudstudios.homes.listeners.NameInputListener;
import org.cloudstudios.homes.repositories.HomeRepository;
import org.cloudstudios.homes.services.HomesService;
import org.cloudstudios.mlib.command.CommandRegistry;
import org.cloudstudios.mlib.command.cooldown.CooldownManager;
import org.cloudstudios.mlib.config.Config;
import org.cloudstudios.mlib.core.Framework;
import org.cloudstudios.mlib.database.Database;
import org.cloudstudios.mlib.database.DatabaseModule;
import org.cloudstudios.mlib.messages.MessageService;

import java.io.File;

/**
 * BetterHomes main class.
 */
public final class BetterHomes extends JavaPlugin {

    private Framework framework;
    private Database database;
    private MessageService messages;
    private HomesService homes;
    private HomeMenu homeMenu;

    @Override
    public void onEnable() {
        framework = Framework.create(this);

        // Config & messages
        framework.config().load("config.yml");
        framework.config().load("messages.yml");
        messages = new MessageService(this, framework.config(), "messages.yml");
        framework.install(messages);

        // Database (SQLite or MySQL from config) + migrations
        database = buildDatabase();
        DatabaseModule dbModule = new DatabaseModule(this);
        dbModule.open(database);
        framework.install(dbModule);
        database.migrations().load("migrations").migrate();

        // Services
        homes = new HomesService(new HomeRepository(database), config(), messages);
        homeMenu = new HomeMenu(this);
        Bukkit.getPluginManager().registerEvents(new NameInputListener(this), this);

        // Commands
        // The registry must be enabled (via framework.install) BEFORE any
        // command is registered — enable() resolves Bukkit's CommandMap,
        // which register() needs. Registering first causes a NullPointerException.
        CommandRegistry registry = new CommandRegistry(this, new CooldownManager());
        framework.install(registry);
        registry.register(new HomeCommand(this));

        getLogger().info("BetterHomes enabled. Command: /home");
    }

    @Override
    public void onDisable() {
        if (framework != null) {
            framework.shutdown();
        }
    }

    private Database buildDatabase() {
        Config cfg = config();
        String type = cfg.getString("database.type", "sqlite");
        if ("mysql".equalsIgnoreCase(type)) {
            return framework.database()
                    .mysql(cfg.getString("database.host", "localhost"),
                            cfg.getInt("database.port", 3306),
                            cfg.getString("database.name", "minecraft"),
                            cfg.getString("database.username", "root"),
                            cfg.getString("database.password", ""))
                    .poolSize(10)
                    .build();
        }
        return framework.database()
                .sqlite(new File(getDataFolder(), "data.db").getAbsolutePath())
                .poolSize(2)
                .build();
    }

    public Framework framework() { return framework; }

    public Config config() { return framework.config("config.yml"); }

    public Config messagesConfig() { return framework.config("messages.yml"); }

    public MessageService messages() { return messages; }

    public HomesService homes() { return homes; }

    public HomeMenu homeMenu() { return homeMenu; }
}
