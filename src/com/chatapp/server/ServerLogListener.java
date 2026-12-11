package com.chatapp.server;

import java.util.List;

/**
 * Interface used by ChatServer to push real-time events to the Server GUI.
 */
public interface ServerLogListener {
    void onLog(String message);
    void onUserListChanged(List<String> onlineUsers);
    void onServerStatusChanged(boolean running, int port);
}
