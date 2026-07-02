package io.github.qqgroupauth;

import java.time.Instant;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class AuthCommands implements CommandExecutor {
    private final QqGroupAuthPlugin plugin;

    public AuthCommands(QqGroupAuthPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if ("register".equals(name)) {
            return register(sender, args);
        }
        if ("login".equals(name)) {
            return login(sender, args);
        }
        if ("logout".equals(name)) {
            return logout(sender);
        }
        if ("qga".equals(name)) {
            return admin(sender, args);
        }
        return false;
    }

    private boolean register(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            Text.sendRaw(plugin, sender, "&cOnly players can register.");
            return true;
        }
        if (args.length < 1) {
            Text.send(plugin, player, "register-usage");
            return true;
        }
        String password = args[0];
        if (password.length() < plugin.settings().minPasswordLength) {
            Text.sendRaw(plugin, player, plugin.getConfig().getString("messages.password-too-short", "")
                    .replace("%min%", String.valueOf(plugin.settings().minPasswordLength)));
            return true;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            if (plugin.database().userExists(player.getName())) {
                Bukkit.getScheduler().runTask(plugin, () -> Text.send(plugin, player, "already-registered"));
                return;
            }
            String code = CodeGenerator.numeric(plugin.settings().codeLength);
            long expiresAt = Instant.now().getEpochSecond() + plugin.settings().verifyTtlSeconds;
            plugin.database().createOrReplacePending(player.getName(), PasswordHasher.hash(password), code, expiresAt);
            Bukkit.getScheduler().runTask(plugin, () -> {
                Text.sendList(plugin, player, "register-started", line -> line
                        .replace("%code%", code)
                        .replace("%ttl%", String.valueOf(plugin.settings().verifyTtlSeconds)));
            });
        });
        return true;
    }

    private boolean login(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            Text.sendRaw(plugin, sender, "&cOnly players can login.");
            return true;
        }
        if (args.length < 1) {
            Text.send(plugin, player, "login-usage");
            return true;
        }
        String password = args[0];
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            AuthDatabase.UserRecord user = plugin.database().findUser(player.getName()).orElse(null);
            boolean ok = user != null && user.active() && PasswordHasher.verify(password, user.passwordHash());
            if (ok) {
                plugin.database().updateLastLogin(player.getName());
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                if (ok) {
                    plugin.sessions().login(player.getUniqueId());
                    Text.send(plugin, player, "login-success");
                } else {
                    Text.send(plugin, player, "login-failed");
                }
            });
        });
        return true;
    }

    private boolean logout(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        plugin.sessions().logout(player.getUniqueId());
        Text.send(plugin, player, "logout-success");
        return true;
    }

    private boolean admin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("qqgroupauth.admin")) {
            Text.sendRaw(plugin, sender, "&cNo permission.");
            return true;
        }
        if (args.length == 0 || "status".equalsIgnoreCase(args[0])) {
            Text.sendRaw(plugin, sender, "&aQQGroupAuth running.");
            Text.sendRaw(plugin, sender, "&fOneBot enabled: &b" + plugin.settings().oneBotEnabled);
            Text.sendRaw(plugin, sender, "&fOneBot connected: &b" + plugin.oneBotClient().isConnected());
            Text.sendRaw(plugin, sender, "&fDatabase: &b" + plugin.database().getDatabaseFile().getName());
            return true;
        }
        if ("reload".equalsIgnoreCase(args[0])) {
            plugin.reloadPlugin();
            Text.sendRaw(plugin, sender, "&aReloaded config and reconnected OneBot.");
            return true;
        }
        if ("setup".equalsIgnoreCase(args[0])) {
            Text.sendRaw(plugin, sender, "&aSetup URL:");
            Text.sendRaw(plugin, sender, "&b" + plugin.setupUrl());
            Text.sendRaw(plugin, sender, "&7If this contains 127.0.0.1 or 0.0.0.0, set backend.public-url in config.yml to your server IP/domain.");
            return true;
        }
        if ("confirm".equalsIgnoreCase(args[0])) {
            if (args.length < 4) {
                Text.sendRaw(plugin, sender, "&eUsage: /qga confirm <code> <qq> <group>");
                return true;
            }
            confirmManually(sender, args[1], args[2], args[3]);
            return true;
        }
        Text.sendRaw(plugin, sender, "&e/qga status | /qga setup | /qga reload | /qga confirm <code> <qq> <group>");
        return true;
    }

    private void confirmManually(CommandSender sender, String code, String qq, String group) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            AuthDatabase.ConfirmResult result = plugin.database().confirmCode(code, qq, group, "", plugin.settings().maxAccountsPerQq);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (result.success()) {
                    Text.sendRaw(plugin, sender, "&aConfirmed: " + result.username());
                    Player player = Bukkit.getPlayerExact(result.username());
                    if (player != null) {
                        Text.send(plugin, player, "register-completed");
                    }
                } else {
                    Text.sendRaw(plugin, sender, "&cConfirm failed: " + result.code());
                }
            });
        });
    }
}
