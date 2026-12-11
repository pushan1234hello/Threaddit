package com.chatapp.server;

import com.chatapp.db.DatabaseHelper;
import com.chatapp.model.Message;
import com.google.gson.Gson;
import org.java_websocket.WebSocket;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Handles one authenticated or unauthenticated WebSocket client. */
public class ClientHandler {
    private static final Gson GSON = new Gson();
    private final WebSocket socket;
    private final ChatServer server;
    private final DatabaseHelper db = DatabaseHelper.getInstance();
    private volatile String username;
    private volatile String displayName;
    private volatile boolean closed;

    public ClientHandler(WebSocket socket, ChatServer server) {
        this.socket = socket;
        this.server = server;
    }

    public void onMessage(String json) {
        if (closed) return;
        try {
            Message msg = GSON.fromJson(json, Message.class);
            if (msg == null || msg.getType() == null) return;
            if (username == null) {
                handleAuthentication(msg);
            } else {
                processClientMessage(msg);
            }
        } catch (Exception e) {
            server.log("Invalid packet from client: " + e.getMessage());
            sendFailure("Invalid message format.");
        }
    }

    private void handleAuthentication(Message req) {
        if (req.getType() == Message.Type.REGISTER) {
            String user = safe(req.getSender()).toLowerCase(Locale.ROOT);
            String password = req.getContent();
            String name = req.getRecipient();
            if (db.registerUser(user, password, name)) {
                username = user;
                displayName = name;
                Message response = new Message();
                response.setType(Message.Type.AUTH_SUCCESS);
                response.setContent("Registration successful! Welcome, " + name);
                response.setSender("SYSTEM");
                sendMessage(response);
                afterAuthentication();
            } else sendFailure("Registration failed: Username already exists or input is invalid.");
        } else if (req.getType() == Message.Type.LOGIN) {
            String user = safe(req.getSender()).toLowerCase(Locale.ROOT);
            if (server.isUserOnline(user)) {
                sendFailure("User '" + user + "' is already logged in on another device!");
                return;
            }
            if (db.authenticateUser(user, req.getContent())) {
                username = user;
                displayName = db.getDisplayName(user);
                Message response = new Message();
                response.setType(Message.Type.AUTH_SUCCESS);
                response.setContent("Login successful!");
                response.setRecipient(displayName);
                sendMessage(response);
                afterAuthentication();
            } else sendFailure("Invalid username or password.");
        } else if (req.getType() == Message.Type.DISCONNECT) close();
        else sendFailure("Please log in or register first.");
    }

    private void afterAuthentication() {
        server.registerClient(username, this);
        server.log("User connected & authenticated: " + username + " (" + displayName + ")");
        Message history = new Message();
        history.setType(Message.Type.HISTORY);
        history.setHistory(db.getRecentMessages(50));
        sendMessage(history);
        server.broadcast(new Message(Message.Type.USER_JOIN, "SYSTEM", "ALL",
                displayName + " (@" + username + ") has joined the chat.", timestamp()));
        server.broadcastUserList();
    }

    private void processClientMessage(Message msg) {
        String now = timestamp();
        msg.setTimestamp(now);
        msg.setSender(username);
        if (msg.getType() == Message.Type.CHAT_PUBLIC) {
            msg.setRecipient("ALL");
            db.saveMessage(username, "ALL", msg.getContent(), now);
            server.broadcast(msg);
            server.log("[PUBLIC] " + username + ": " + msg.getContent());
        } else if (msg.getType() == Message.Type.CHAT_PRIVATE) {
            String target = safe(msg.getRecipient()).toLowerCase(Locale.ROOT);
            msg.setRecipient(target);
            db.saveMessage(username, target, msg.getContent(), now);
            boolean delivered = server.sendPrivateMessage(target, msg);
            sendMessage(msg);
            if (!delivered) {
                Message bounce = new Message(Message.Type.CHAT_PRIVATE, "SYSTEM", username,
                        "User @" + target + " is offline. Message saved in history.", now);
                sendMessage(bounce);
            }
            server.log("[PRIVATE] " + username + " -> " + target + ": " + msg.getContent());
        } else if (msg.getType() == Message.Type.DISCONNECT) close();
    }

    private void sendFailure(String reason) {
        Message response = new Message();
        response.setType(Message.Type.AUTH_FAILURE);
        response.setContent(reason);
        sendMessage(response);
    }

    public synchronized void sendMessage(Message msg) {
        if (closed || socket == null || !socket.isOpen()) return;
        try { socket.send(GSON.toJson(msg)); }
        catch (Exception e) { server.log("Failed to deliver message to " + username + ": " + e.getMessage()); }
    }

    public synchronized void close() {
        if (closed) return;
        closed = true;
        String oldUsername = username;
        username = null;
        if (oldUsername != null) {
            server.unregisterClient(oldUsername);
            server.broadcast(new Message(Message.Type.USER_LEAVE, "SYSTEM", "ALL",
                    displayName + " (@" + oldUsername + ") has left the chat.", timestamp()));
            server.broadcastUserList();
            server.log("User disconnected: " + oldUsername);
        }
        if (socket != null && socket.isOpen()) socket.close();
    }

    public String getUsername() { return username; }
    public String getDisplayName() { return displayName; }
    private String timestamp() { return new SimpleDateFormat("hh:mm a").format(new Date()); }
    private String safe(String value) { return value == null ? "" : value.trim(); }
}
