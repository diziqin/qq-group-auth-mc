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
    private SetupBackend setupBackend;
    private PluginSettings settings;
    private String setupToken;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        createSecretsFile();
        this.setupToken = loadSetupToken();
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
        startSetupBackend();
        reconnectOneBot();
        getLogger().info("QQGroupAuth enabled. Database: " + database.getDatabaseFile().getAbsolutePath());
    }

    @Override
    public void onDisable() {
        if (oneBotClient != null) {
            oneBotClient.close();
        }
        if (setupBackend != null) {
            setupBackend.stop();
        }
        if (database != null) {
            database.close();
        }
    }

    public void reloadPlugin() {
        reloadConfig();
        this.settings = PluginSettings.load(this);
        startSetupBackend();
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

    public String setupToken() {
        return setupToken;
    }

    public String setupUrl() {
        String base = settings.backendPublicUrl == null || settings.backendPublicUrl.isBlank()
                ? "http://" + settings.backendBindHost + ":" + settings.backendPort
                : settings.backendPublicUrl;
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/setup?token=" + setupToken;
    }

    private void startSetupBackend() {
        if (setupBackend != null) {
            setupBackend.stop();
            setupBackend = null;
        }
        if (!settings.backendEnabled) {
            return;
        }
        setupBackend = new SetupBackend(this);
        setupBackend.start();
        getLogger().info("Setup backend: " + setupUrl());
        if (settings.backendPublicUrl == null || settings.backendPublicUrl.isBlank()
                || settings.backendPublicUrl.contains("127.0.0.1")
                || settings.backendPublicUrl.contains("localhost")) {
            getLogger().warning("backend.public-url is empty or local-only. Remote users cannot open setup links until you set it to your server IP/domain.");
        }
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
        byte[] setupBytes = new byte[18];
        new SecureRandom().nextBytes(setupBytes);
        secrets.set("setup-token", Base64.getUrlEncoder().withoutPadding().encodeToString(setupBytes));
        secrets.set("note", "This file is generated automatically. Do not upload it to a public repository.");
        try {
            secrets.save(secretsFile);
        } catch (IOException e) {
            getLogger().warning("Failed to save secrets.yml: " + e.getMessage());
        }
    }

    private String loadSetupToken() {
        File secretsFile = new File(getDataFolder(), "secrets.yml");
        YamlConfiguration secrets = YamlConfiguration.loadConfiguration(secretsFile);
        String token = secrets.getString("setup-token", "");
        if (token == null || token.isBlank()) {
            byte[] bytes = new byte[18];
            new SecureRandom().nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            secrets.set("setup-token", token);
            try {
                secrets.save(secretsFile);
            } catch (IOException e) {
                getLogger().warning("Failed to update setup-token: " + e.getMessage());
            }
        }
        return token;
    }
}
