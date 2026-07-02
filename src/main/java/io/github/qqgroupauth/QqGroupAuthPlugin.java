package io.github.qqgroupauth;

import java.io.File;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class QqGroupAuthPlugin extends JavaPlugin {
    private AuthDatabase database;
    private SessionManager sessions;
    private OneBotClient oneBotClient;
    private PluginSettings settings;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        createSecretsFile();
        this.settings = PluginSettings.load(this);
        this.database = new AuthDatabase(this);
        this.database.open();
        this.sessions = new SessionManager();

        AuthCommands commands = new AuthCommands(this);
        getCommand("register").setExecutor(commands);
        getCommand("login").setExecutor(commands);
        getCommand("logout").setExecutor(commands);
        getCommand("qga").setExecutor(commands);

        getServer().getPluginManager().registerEvents(new AuthListener(this), this);
        reconnectOneBot();
        getLogger().info("QQGroupAuth enabled. Database: " + database.getDatabaseFile().getAbsolutePath());
    }

    @Override
    public void onDisable() {
        if (oneBotClient != null) {
            oneBotClient.close();
        }
        if (database != null) {
            database.close();
        }
    }

    public void reloadPlugin() {
        reloadConfig();
        this.settings = PluginSettings.load(this);
        reconnectOneBot();
    }

    public void reconnectOneBot() {
        if (oneBotClient != null) {
            oneBotClient.close();
        }
        oneBotClient = new OneBotClient(this);
        oneBotClient.connectIfEnabled();
    }

    public AuthDatabase database() {
        return database;
    }

    public SessionManager sessions() {
        return sessions;
    }

    public PluginSettings settings() {
        return settings;
    }

    public OneBotClient oneBotClient() {
        return oneBotClient;
    }

    private void createSecretsFile() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }
        File secretsFile = new File(getDataFolder(), "secrets.yml");
        if (secretsFile.exists()) {
            return;
        }
        YamlConfiguration secrets = new YamlConfiguration();
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        secrets.set("server-secret", Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
        secrets.set("note", "This file is generated automatically. Do not upload it to a public repository.");
        try {
            secrets.save(secretsFile);
        } catch (IOException e) {
            getLogger().warning("Failed to save secrets.yml: " + e.getMessage());
        }
    }
}
