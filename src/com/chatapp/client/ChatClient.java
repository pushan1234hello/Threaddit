package com.chatapp.client;

import com.chatapp.model.Message;
import com.google.gson.Gson;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CompletionStage;

/** WebSocket transport used by the existing Swing chat UI. */
public class ChatClient {
    private static final Gson GSON = new Gson();
    private WebSocket webSocket;
    private String username;
    private String displayName;
    private volatile boolean connected;
    private volatile boolean listening;
    private ChatClientListener listener;
    private final BlockingQueue<Message> authResponses = new LinkedBlockingQueue<>();
    private final BlockingQueue<Message> pendingMessages = new LinkedBlockingQueue<>();

    public void setListener(ChatClientListener listener) { this.listener = listener; }

    /** Accepts either a host + port (local) or a full ws:// / wss:// URL. */
    public void connect(String host, int port) throws java.io.IOException {
        try {
            String endpoint = toWebSocketUrl(host, port);
            HttpClient httpClient = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(15)).build();
            webSocket = httpClient.newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(15))
                    .buildAsync(URI.create(endpoint), new WebSocket.Listener() {
                        private final StringBuilder fragments = new StringBuilder();
                        @Override public void onOpen(WebSocket ws) {
                            connected = true;
                            ws.request(1);
                        }
                        @Override public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                            fragments.append(data);
                            if (last) {
                                try {
                                    Message msg = GSON.fromJson(fragments.toString(), Message.class);
                                    if (msg != null) receive(msg);
                                } catch (Exception ex) {
                                    notifyError("Received an invalid server message.");
                                }
                                fragments.setLength(0);
                            }
                            ws.request(1);
                            return CompletableFuture.completedFuture(null);
                        }
                        @Override public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
                            connected = false;
                            notifyClosed("Connection closed by server.");
                            return CompletableFuture.completedFuture(null);
                        }
                        @Override public void onError(WebSocket ws, Throwable error) {
                            connected = false;
                            notifyClosed("Lost connection to chat server: " + error.getMessage());
                        }
                    }).get(20, TimeUnit.SECONDS);
        } catch (Exception e) {
            connected = false;
            Throwable cause = e.getCause() == null ? e : e.getCause();
            throw new java.io.IOException("WebSocket connection failed: " + cause.getMessage(), cause);
        }
    }

    private String toWebSocketUrl(String host, int port) {
        String value = host == null ? "" : host.trim();
        if (value.startsWith("ws://") || value.startsWith("wss://")) {
            return value.contains("/ws") ? value : value.replaceAll("/$", "") + "/ws";
        }
        return "ws://" + value + ":" + port + "/ws";
    }

    public String register(String username, String password, String displayName)
            throws java.io.IOException, ClassNotFoundException {
        Message req = new Message();
        req.setType(Message.Type.REGISTER);
        req.setSender(username);
        req.setContent(password);
        req.setRecipient(displayName);
        sendMessageObject(req);
        Message response = awaitAuthentication();
        if (response.getType() == Message.Type.AUTH_SUCCESS) {
            this.username = username.toLowerCase();
            this.displayName = displayName;
            return null;
        }
        return response.getContent();
    }

    public String login(String username, String password)
            throws java.io.IOException, ClassNotFoundException {
        Message req = new Message();
        req.setType(Message.Type.LOGIN);
        req.setSender(username);
        req.setContent(password);
        sendMessageObject(req);
        Message response = awaitAuthentication();
        if (response.getType() == Message.Type.AUTH_SUCCESS) {
            this.username = username.toLowerCase();
            this.displayName = response.getRecipient() != null ? response.getRecipient() : username;
            return null;
        }
        return response.getContent();
    }

    private Message awaitAuthentication() throws java.io.IOException {
        try {
            Message response = authResponses.poll(20, TimeUnit.SECONDS);
            if (response == null) throw new java.io.IOException("The server did not respond. Please try again.");
            return response;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new java.io.IOException("Authentication interrupted.", e);
        }
    }

    /** WebSocket delivers messages on its own background thread; retained for UI compatibility. */
    public void startListening() {
        listening = true;
        Message queued;
        while ((queued = pendingMessages.poll()) != null) handleIncomingMessage(queued);
    }

    private void receive(Message msg) {
        if (msg.getType() == Message.Type.AUTH_SUCCESS || msg.getType() == Message.Type.AUTH_FAILURE) {
            authResponses.offer(msg);
            return;
        }
        if (listening) handleIncomingMessage(msg);
        else pendingMessages.offer(msg);
    }

    private void handleIncomingMessage(Message msg) {
        if (listener == null) { pendingMessages.offer(msg); return; }
        switch (msg.getType()) {
            case CHAT_PUBLIC:
            case CHAT_PRIVATE: listener.onMessageReceived(msg); break;
            case USER_JOIN:
            case USER_LEAVE: listener.onNotification(msg.getContent(), false); break;
            case USER_LIST:
                List<String> users = msg.getOnlineUsers();
                if (users != null) listener.onUserListUpdated(users);
                break;
            case HISTORY:
                if (msg.getHistory() != null)
                    for (Message historical : msg.getHistory()) listener.onMessageReceived(historical);
                break;
            default: break;
        }
    }

    public void sendPublicMessage(String content) {
        if (!connected || content == null || content.trim().isEmpty()) return;
        Message msg = new Message();
        msg.setType(Message.Type.CHAT_PUBLIC);
        msg.setContent(content.trim());
        sendMessageObject(msg);
    }

    public void sendPrivateMessage(String recipient, String content) {
        if (!connected || content == null || content.trim().isEmpty()) return;
        Message msg = new Message();
        msg.setType(Message.Type.CHAT_PRIVATE);
        msg.setRecipient(recipient.trim().toLowerCase());
        msg.setContent(content.trim());
        sendMessageObject(msg);
    }

    private void sendMessageObject(Message msg) {
        try {
            if (connected && webSocket != null) webSocket.sendText(GSON.toJson(msg), true)
                    .exceptionally(error -> { notifyError("Error sending message: " + error.getMessage()); return null; });
            else throw new IllegalStateException("Not connected to chat server.");
        } catch (Exception e) { notifyError("Error sending message: " + e.getMessage()); }
    }

    public synchronized void disconnect() {
        if (webSocket == null) return;
        if (connected) {
            Message msg = new Message();
            msg.setType(Message.Type.DISCONNECT);
            try { webSocket.sendText(GSON.toJson(msg), true).get(2, TimeUnit.SECONDS); }
            catch (Exception ignored) { }
            try { webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "Client disconnected").get(2, TimeUnit.SECONDS); }
            catch (Exception ignored) { }
        }
        connected = false;
        notifyClosed("Disconnected from server.");
    }

    private void notifyError(String text) { if (listener != null) listener.onNotification(text, true); }
    private void notifyClosed(String text) {
        if (listener != null) listener.onConnectionClosed(text);
    }
    public boolean isConnected() { return connected; }
    public String getUsername() { return username; }
    public String getDisplayName() { return displayName; }
}
