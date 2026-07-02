package io.github.qqgroupauth;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;

public final class SetupBackend {
    private final QqGroupAuthPlugin plugin;
    private HttpServer server;

    public SetupBackend(QqGroupAuthPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        try {
            server = HttpServer.create(new InetSocketAddress(plugin.settings().backendBindHost, plugin.settings().backendPort), 0);
            server.createContext("/", this::handle);
            server.setExecutor(Executors.newSingleThreadExecutor(r -> {
                Thread thread = new Thread(r, "QQGroupAuth-SetupBackend");
                thread.setDaemon(true);
                return thread;
            }));
            server.start();
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to start setup backend: " + e.getMessage());
        }
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            if (!authorized(exchange)) {
                send(exchange, 403, "text/plain; charset=utf-8", "Invalid setup token.");
                return;
            }
            String path = exchange.getRequestURI().getPath();
            if ("/setup".equals(path) && "GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                send(exchange, 200, "text/html; charset=utf-8", setupHtml(""));
                return;
            }
            if ("/setup".equals(path) && "POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                Map<String, String> form = parseForm(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                applyForm(form);
                Bukkit.getScheduler().runTask(plugin, plugin::reloadPlugin);
                send(exchange, 200, "text/html; charset=utf-8", setupHtml("保存成功，插件正在重载并重连机器人。"));
                return;
            }
            if ("/health".equals(path)) {
                send(exchange, 200, "application/json; charset=utf-8", "{\"ok\":true}");
                return;
            }
            send(exchange, 404, "text/plain; charset=utf-8", "Not found.");
        } catch (Exception e) {
            plugin.getLogger().warning("Setup backend request failed: " + e.getMessage());
            send(exchange, 500, "text/plain; charset=utf-8", "Internal error.");
        }
    }

    private boolean authorized(HttpExchange exchange) {
        String query = exchange.getRequestURI().getRawQuery();
        Map<String, String> params = parseForm(query == null ? "" : query);
        String token = params.getOrDefault("token", "");
        return token.equals(plugin.setupToken());
    }

    private void applyForm(Map<String, String> form) {
        plugin.getConfig().set("onebot.enabled", "on".equals(form.get("onebotEnabled")));
        plugin.getConfig().set("onebot.ws-url", form.getOrDefault("onebotWsUrl", "").trim());
        plugin.getConfig().set("onebot.access-token", form.getOrDefault("onebotAccessToken", "").trim());
        List<String> groups = Arrays.stream(form.getOrDefault("allowedGroupIds", "").split("[,\\s]+"))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .distinct()
                .collect(Collectors.toList());
        plugin.getConfig().set("onebot.allowed-group-ids", groups);
        plugin.getConfig().set("backend.public-url", form.getOrDefault("backendPublicUrl", "").trim());
        plugin.saveConfig();
    }

    private String setupHtml(String notice) {
        String groups = String.join("\n", plugin.settings().allowedGroupIds);
        String checked = plugin.settings().oneBotEnabled ? "checked" : "";
        return """
                <!doctype html>
                <html lang="zh-CN">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width,initial-scale=1">
                  <title>QQGroupAuth 设置</title>
                  <style>
                    body{font-family:system-ui,-apple-system,Segoe UI,sans-serif;margin:0;background:#f6f7f9;color:#1f2937}
                    main{max-width:720px;margin:32px auto;padding:24px;background:white;border:1px solid #e5e7eb;border-radius:8px}
                    label{display:block;font-weight:600;margin:18px 0 6px}
                    input,textarea{width:100%%;box-sizing:border-box;padding:10px;border:1px solid #cbd5e1;border-radius:6px;font:inherit}
                    textarea{min-height:88px}
                    button{margin-top:20px;padding:10px 16px;border:0;border-radius:6px;background:#2563eb;color:white;font-weight:700;cursor:pointer}
                    .hint{color:#64748b;font-size:14px;line-height:1.6}
                    .ok{background:#ecfdf5;border:1px solid #a7f3d0;color:#047857;padding:10px;border-radius:6px}
                    code{background:#f1f5f9;padding:2px 4px;border-radius:4px}
                  </style>
                </head>
                <body>
                  <main>
                    <h1>QQGroupAuth 设置</h1>
                    <p class="hint">这里保存后会自动重载插件并重连机器人。OneBot 可以是 NapCat、Lagrange、LLOneBot 等。</p>
                    %notice%
                    <form method="post" action="/setup?token=%token%">
                      <label><input style="width:auto" type="checkbox" name="onebotEnabled" %checked%> 启用 QQ 机器人验证</label>
                      <label>OneBot WebSocket 地址</label>
                      <input name="onebotWsUrl" value="%ws%" placeholder="ws://服务器IP:3001">
                      <p class="hint">如果机器人框架不在 Minecraft 服务端同一台机器，不能填 <code>127.0.0.1</code>，要填机器人所在机器的 IP 或域名。</p>
                      <label>Access Token</label>
                      <input name="onebotAccessToken" value="%access%" placeholder="没有就留空">
                      <label>允许验证的 QQ 群号</label>
                      <textarea name="allowedGroupIds" placeholder="一行一个群号">%groups%</textarea>
                      <label>后端公开地址 public-url</label>
                      <input name="backendPublicUrl" value="%publicUrl%" placeholder="http://你的服务器IP:8765">
                      <p class="hint">这个地址会用于生成给服主打开的配置链接。不要填 127.0.0.1，远程用户打不开。</p>
                      <button type="submit">保存并重连</button>
                    </form>
                  </main>
                </body>
                </html>
                """
                .replace("%notice%", notice == null || notice.isBlank() ? "" : "<p class=\"ok\">" + escape(notice) + "</p>")
                .replace("%token%", escape(plugin.setupToken()))
                .replace("%checked%", checked)
                .replace("%ws%", escape(plugin.settings().oneBotWsUrl))
                .replace("%access%", escape(plugin.settings().oneBotAccessToken))
                .replace("%groups%", escape(groups))
                .replace("%publicUrl%", escape(plugin.settings().backendPublicUrl));
    }

    private Map<String, String> parseForm(String raw) {
        return Arrays.stream(raw.split("&"))
                .filter(part -> !part.isBlank() && part.contains("="))
                .map(part -> part.split("=", 2))
                .collect(Collectors.toMap(
                        part -> decode(part[0]),
                        part -> decode(part[1]),
                        (left, right) -> right
                ));
    }

    private String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private String escape(String value) {
        return value == null ? "" : value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private void send(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
