package io.github.qqgroupauth;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class PluginSettings {
    public final boolean oneBotEnabled;
    public final String oneBotWsUrl;
    public final String oneBotAccessToken;
    public final Set<String> allowedGroupIds;
    public final String verifyCommand;
    public final boolean replyEnabled;
    public final int reconnectSeconds;
    public final int sendIntervalMs;
    public final boolean backendEnabled;
    public final String backendBindHost;
    public final int backendPort;
    public final String backendPublicUrl;
    public final int minPasswordLength;
    public final int verifyTtlSeconds;
    public final int codeLength;
    public final int maxAccountsPerQq;
    public final boolean freezeBeforeLogin;
    public final List<String> allowedCommandsBeforeLogin;

    private PluginSettings(QqGroupAuthPlugin plugin) {
        this.oneBotEnabled = plugin.getConfig().getBoolean("onebot.enabled", false);
        this.oneBotWsUrl = plugin.getConfig().getString("onebot.ws-url", "ws://your-onebot-host:3001");
        this.oneBotAccessToken = plugin.getConfig().getString("onebot.access-token", "");
        this.allowedGroupIds = new HashSet<>(plugin.getConfig().getStringList("onebot.allowed-group-ids").stream().map(String::valueOf).toList());
        this.verifyCommand = plugin.getConfig().getString("onebot.command", "注册验证");
        this.replyEnabled = plugin.getConfig().getBoolean("onebot.reply-enabled", true);
        this.reconnectSeconds = Math.max(1, plugin.getConfig().getInt("onebot.reconnect-seconds", 5));
        this.sendIntervalMs = Math.max(300, plugin.getConfig().getInt("onebot.send-interval-ms", 1200));
        this.backendEnabled = plugin.getConfig().getBoolean("backend.enabled", true);
        this.backendBindHost = plugin.getConfig().getString("backend.bind-host", "0.0.0.0");
        this.backendPort = Math.max(1, plugin.getConfig().getInt("backend.port", 8765));
        this.backendPublicUrl = plugin.getConfig().getString("backend.public-url", "");
        this.minPasswordLength = Math.max(6, plugin.getConfig().getInt("auth.min-password-length", 8));
        this.verifyTtlSeconds = Math.max(60, plugin.getConfig().getInt("auth.verify-ttl-seconds", 600));
        this.codeLength = Math.min(10, Math.max(4, plugin.getConfig().getInt("auth.code-length", 6)));
        this.maxAccountsPerQq = Math.max(1, plugin.getConfig().getInt("auth.max-accounts-per-qq", 2));
        this.freezeBeforeLogin = plugin.getConfig().getBoolean("auth.freeze-before-login", true);
        this.allowedCommandsBeforeLogin = plugin.getConfig().getStringList("auth.allow-commands-before-login").stream()
                .map(String::toLowerCase)
                .toList();
    }

    public static PluginSettings load(QqGroupAuthPlugin plugin) {
        return new PluginSettings(plugin);
    }
}
