package io.github.qqgroupauth;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class OneBotClient implements WebSocket.Listener {
    private final QqGroupAuthPlugin plugin;
    private final Gson gson = new Gson();
    private final AtomicInteger echoSeq = new AtomicInteger();
    private final Map<String, PendingCall> pending = new ConcurrentHashMap<>();
    private final StringBuilder buffer = new StringBuilder();
    private WebSocket webSocket;
    private int reconnectTask = -1;
    private long lastSendAt = 0L;
    private boolean closed;

    public OneBotClient(QqGroupAuthPlugin plugin) {
        this.plugin = plugin;
    }

    public void connectIfEnabled() {
        closed = false;
        if (!plugin.settings().oneBotEnabled) {
            plugin.getLogger().info("OneBot disabled. Set onebot.enabled=true after configuring your bot.");
            return;
        }
        connect();
    }

    public boolean isConnected() {
        return webSocket != null && !webSocket.isInputClosed() && !webSocket.isOutputClosed();
    }

    public void close() {
        closed = true;
        if (reconnectTask != -1) {
            Bukkit.getScheduler().cancelTask(reconnectTask);
            reconnectTask = -1;
        }
        if (webSocket != null) {
            webSocket.abort();
        }
    }

    private void connect() {
        try {
            HttpClient.Builder builder = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8));
            java.net.http.WebSocket.Builder wsBuilder = builder.build().newWebSocketBuilder();
            if (!plugin.settings().oneBotAccessToken.isBlank()) {
                wsBuilder.header("Authorization", "Bearer " + plugin.settings().oneBotAccessToken);
            }
            wsBuilder.buildAsync(URI.create(plugin.settings().oneBotWsUrl), this)
                    .thenAccept(ws -> this.webSocket = ws)
                    .exceptionally(error -> {
                        plugin.getLogger().warning("OneBot connect failed: " + rootMessage(error));
                        scheduleReconnect();
                        return null;
                    });
        } catch (Exception e) {
            plugin.getLogger().warning("OneBot connect failed: " + e.getMessage());
            scheduleReconnect();
        }
    }

    @Override
    public void onOpen(WebSocket webSocket) {
        this.webSocket = webSocket;
        plugin.getLogger().info("Connected to OneBot websocket.");
        WebSocket.Listener.super.onOpen(webSocket);
        call("get_login_info", new JsonObject());
    }

    @Override
    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        buffer.append(data);
        if (last) {
            String packet = buffer.toString();
            buffer.setLength(0);
            handlePacket(packet);
        }
        webSocket.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
        plugin.getLogger().warning("OneBot websocket closed: " + statusCode + " " + reason);
        scheduleReconnect();
        return WebSocket.Listener.super.onClose(webSocket, statusCode, reason);
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        plugin.getLogger().warning("OneBot websocket error: " + rootMessage(error));
        scheduleReconnect();
    }

    private void handlePacket(String raw) {
        try {
            JsonObject packet = JsonParser.parseString(raw).getAsJsonObject();
            if (packet.has("echo")) {
                String echo = packet.get("echo").getAsString();
                PendingCall call = pending.remove(echo);
                if (call != null && packet.has("data")) {
                    JsonObject data = packet.get("data").isJsonObject() ? packet.getAsJsonObject("data") : new JsonObject();
                    if (data.has("nickname") || data.has("user_id")) {
                        plugin.getLogger().info("OneBot login: " + string(data, "nickname") + " (" + string(data, "user_id") + ")");
                    }
                }
                return;
            }
            if (!"message".equals(string(packet, "post_type")) || !"group".equals(string(packet, "message_type"))) {
                return;
            }
            handleGroupMessage(packet);
        } catch (Exception e) {
            plugin.getLogger().warning("Bad OneBot packet: " + e.getMessage());
        }
    }

    private void handleGroupMessage(JsonObject packet) {
        String groupId = string(packet, "group_id");
        if (!plugin.settings().allowedGroupIds.isEmpty() && !plugin.settings().allowedGroupIds.contains(groupId)) {
            return;
        }
        String text = plainText(packet.get("message")).trim();
        String code = parseCode(text);
        if (code.isBlank()) {
            return;
        }
        String qqUserId = string(packet, "user_id");
        String nickname = "";
        if (packet.has("sender") && packet.get("sender").isJsonObject()) {
            JsonObject sender = packet.getAsJsonObject("sender");
            nickname = !string(sender, "card").isBlank() ? string(sender, "card") : string(sender, "nickname");
        }
        String finalNickname = nickname;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            AuthDatabase.ConfirmResult result = plugin.database().confirmCode(code, qqUserId, groupId, finalNickname, plugin.settings().maxAccountsPerQq);
            Bukkit.getScheduler().runTask(plugin, () -> handleConfirmResult(groupId, result));
        });
    }

    private void handleConfirmResult(String groupId, AuthDatabase.ConfirmResult result) {
        if (result.success()) {
            String message = plugin.getConfig().getString("messages.qq-verified-group", "%username% registered.")
                    .replace("%username%", result.username());
            sendGroupMessage(groupId, message);
            Player player = Bukkit.getPlayerExact(result.username());
            if (player != null) {
                Text.send(plugin, player, "register-completed");
            }
            return;
        }
        if ("BIND_LIMIT".equals(result.code())) {
            sendGroupMessage(groupId, plugin.getConfig().getString("messages.qq-bind-limit", "QQ bind limit reached."));
        } else {
            sendGroupMessage(groupId, plugin.getConfig().getString("messages.qq-invalid-code", "Invalid code."));
        }
    }

    private String parseCode(String text) {
        String command = Pattern.quote(plugin.settings().verifyCommand);
        Matcher matcher = Pattern.compile("^/?" + command + "\\s+([0-9]{" + plugin.settings().codeLength + "})$").matcher(text);
        return matcher.find() ? matcher.group(1) : "";
    }

    private String plainText(JsonElement message) {
        if (message == null || message.isJsonNull()) {
            return "";
        }
        if (message.isJsonPrimitive()) {
            return message.getAsString();
        }
        if (!message.isJsonArray()) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        JsonArray array = message.getAsJsonArray();
        for (JsonElement item : array) {
            if (!item.isJsonObject()) {
                continue;
            }
            JsonObject segment = item.getAsJsonObject();
            if (!"text".equals(string(segment, "type")) || !segment.has("data") || !segment.get("data").isJsonObject()) {
                continue;
            }
            text.append(string(segment.getAsJsonObject("data"), "text"));
        }
        return text.toString();
    }

    public void sendGroupMessage(String groupId, String message) {
        if (!plugin.settings().replyEnabled || !isConnected()) {
            return;
        }
        long delay = Math.max(0L, plugin.settings().sendIntervalMs - (System.currentTimeMillis() - lastSendAt));
        Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> {
            JsonObject params = new JsonObject();
            params.addProperty("group_id", Long.parseLong(groupId));
            params.addProperty("message", Text.color(message).replace('§', '&'));
            call("send_group_msg", params);
            lastSendAt = System.currentTimeMillis();
        }, Math.max(1L, delay / 50L));
    }

    private void call(String action, JsonObject params) {
        if (!isConnected()) {
            return;
        }
        String echo = "qga-" + System.currentTimeMillis() + "-" + echoSeq.incrementAndGet();
        JsonObject packet = new JsonObject();
        packet.addProperty("action", action);
        packet.add("params", params);
        packet.addProperty("echo", echo);
        pending.put(echo, new PendingCall(action));
        webSocket.sendText(gson.toJson(packet), true);
    }

    private void scheduleReconnect() {
        if (closed || !plugin.settings().oneBotEnabled || reconnectTask != -1) {
            return;
        }
        reconnectTask = Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> {
            reconnectTask = -1;
            if (!closed) {
                connect();
            }
        }, plugin.settings().reconnectSeconds * 20L).getTaskId();
    }

    private String string(JsonObject object, String key) {
        if (object == null || !object.has(key) || object.get(key).isJsonNull()) {
            return "";
        }
        return object.get(key).getAsString();
    }

    private String rootMessage(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return Objects.toString(current.getMessage(), current.getClass().getSimpleName());
    }

    private record PendingCall(String action) {
    }
}
