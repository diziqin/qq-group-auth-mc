package io.github.qqgroupauth;

import java.util.List;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

public final class Text {
    private Text() {
    }

    public static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text == null ? "" : text);
    }

    public static void send(QqGroupAuthPlugin plugin, CommandSender sender, String path) {
        sender.sendMessage(prefix(plugin) + color(plugin.getConfig().getString("messages." + path, path)));
    }

    public static void sendRaw(QqGroupAuthPlugin plugin, CommandSender sender, String message) {
        sender.sendMessage(prefix(plugin) + color(message));
    }

    public static void sendList(QqGroupAuthPlugin plugin, CommandSender sender, String path, Replacer replacer) {
        List<String> lines = plugin.getConfig().getStringList("messages." + path);
        if (lines.isEmpty()) {
            String single = plugin.getConfig().getString("messages." + path, "");
            if (!single.isBlank()) {
                lines = List.of(single);
            }
        }
        for (String line : lines) {
            sender.sendMessage(prefix(plugin) + color(replacer.apply(line)));
        }
    }

    public static String message(QqGroupAuthPlugin plugin, String path) {
        return color(plugin.getConfig().getString("messages." + path, path));
    }

    public static String prefix(QqGroupAuthPlugin plugin) {
        return color(plugin.getConfig().getString("messages.prefix", ""));
    }

    public interface Replacer {
        String apply(String input);
    }
}
