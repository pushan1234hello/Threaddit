package com.chatapp.server;

import com.chatapp.db.DatabaseHelper;
import com.chatapp.model.Message;
import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

import java.net.InetSocketAddress;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central WebSocket chat server. Keeps the existing ChatServer API used by
 * ServerGUI, while exposing WebSocket (HTTP upgrade) traffic for Render.
 */
public class ChatServer {
    private WebSocketServer webSocketServer;
    private final Map<String, ClientHandler> activeClients = new ConcurrentHashMap<>();
    private final Map<WebSocket, ClientHandler> connections = new ConcurrentHashMap<>();
    private volatile boolean running = false;
    private ServerLogListener logListener;
    private int port = 5000;

    public ChatServer() {
        DatabaseHelper.getInstance();
    }

    public void setLogListener(ServerLogListener listener) { this.logListener = listener; }

    public synchronized boolean startServer(int requestedPort) {
        if (running) {
            log("Server is already running on port " + port);
            return true;
        }
        String envPort = System.getenv("PORT");
        this.port = envPort != null && !envPort.isBlank()
                ? Integer.parseInt(envPort) : requestedPort;
        try {
            webSocketServer = new WebSocketServer(new InetSocketAddress("0.0.0.0", this.port)) {
                @Override public void onOpen(WebSocket conn, ClientHandshake handshake) {
                    log("WebSocket connection opened: " + conn.getRemoteSocketAddress());
                    ClientHandler handler = new ClientHandler(conn, ChatServer.this);
                    connections.put(conn, handler);
                }
                @Override public void onMessage(WebSocket conn, String message) {
                    ClientHandler handler = connections.get(conn);
                    if (handler != null) handler.onMessage(message);
                }
                @Override public void onClose(WebSocket conn, int code, String reason, boolean remote) {
                    ClientHandler handler = connections.remove(conn);
                    if (handler != null) handler.close();
                }
                @Override public void onError(WebSocket conn, Exception ex) {
                    log("WebSocket error: " + (ex == null ? "unknown" : ex.getMessage()));
                    if (conn != null) {
                        ClientHandler handler = connections.remove(conn);
                        if (handler != null) handler.close();
                    }
                }
                @Override public void onStart() {
                    running = true;
                    log("=== Chat WebSocket Server Started on 0.0.0.0:" + ChatServer.this.port + " ===");
                    if (logListener != null) logListener.onServerStatusChanged(true, ChatServer.this.port);
                }
            };
            webSocketServer.setReuseAddr(true);
            running = true;
            webSocketServer.start();
            // The library starts asynchronously; report startup after its onStart callback.
            return true;
        } catch (Exception e) {
            running = false;
            log("Failed to start WebSocket server on port " + this.port + ": " + e.getMessage());
            return false;
        }
    }

    public synchronized void stopServer() {
        if (!running && webSocketServer == null) return;
        running = false;
        log("Stopping chat server...");
        for (ClientHandler client : new ArrayList<>(activeClients.values())) client.close();
        activeClients.clear();
        connections.clear();
        try {
            if (webSocketServer != null) webSocketServer.stop(1000);
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        webSocketServer = null;
        log("Server stopped successfully.");
        if (logListener != null) {
            logListener.onServerStatusChanged(false, port);
            logListener.onUserListChanged(Collections.emptyList());
        }
    }

    public void registerConnection(WebSocket socket, ClientHandler handler) { connections.put(socket, handler); }
    public void registerClient(String username, ClientHandler handler) {
        activeClients.put(username.toLowerCase(Locale.ROOT), handler);
        if (logListener != null) logListener.onUserListChanged(new ArrayList<>(activeClients.keySet()));
    }
    public void unregisterClient(String username) {
        if (username == null) return;
        activeClients.remove(username.toLowerCase(Locale.ROOT));
        if (logListener != null) logListener.onUserListChanged(new ArrayList<>(activeClients.keySet()));
    }
    public boolean isUserOnline(String username) {
        return username != null && activeClients.containsKey(username.toLowerCase(Locale.ROOT));
    }
    public void broadcast(Message msg) {
        for (ClientHandler client : activeClients.values()) client.sendMessage(msg);
    }
    public boolean sendPrivateMessage(String recipientUsername, Message msg) {
        ClientHandler target = activeClients.get(recipientUsername.toLowerCase(Locale.ROOT));
        if (target == null) return false;
        target.sendMessage(msg);
        return true;
    }
    public void broadcastUserList() {
        List<String> users = new ArrayList<>(activeClients.keySet());
        Collections.sort(users);
        Message listMsg = new Message();
        listMsg.setType(Message.Type.USER_LIST);
        listMsg.setOnlineUsers(users);
        broadcast(listMsg);
    }
    public void log(String message) {
        String line = "[" + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()) + "] " + message;
        System.out.println(line);
        if (logListener != null) logListener.onLog(line);
    }
    public boolean isRunning() { return running; }
    public int getPort() { return port; }
    public List<String> getActiveUsernames() { return new ArrayList<>(activeClients.keySet()); }

    public static void main(String[] args) throws Exception {
        int defaultPort = 5000;
        if (args.length > 0) {
            try { defaultPort = Integer.parseInt(args[0]); }
            catch (NumberFormatException ignored) { }
        }
        ChatServer server = new ChatServer();
        if (!server.startServer(defaultPort)) throw new IllegalStateException("Could not start chat server");
        Runtime.getRuntime().addShutdownHook(new Thread(server::stopServer));
        // Keep the process alive; WebSocketServer owns its network threads.
        Thread.currentThread().join();
    }
}
