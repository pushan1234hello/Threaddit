package com.chatapp.client;

import com.chatapp.model.Message;

import java.util.List;

/**
 * Listener interface implemented by the Client UI to receive asynchronous
 * updates from the network worker thread without blocking the Swing Event Dispatch Thread (EDT).
 */
public interface ChatClientListener {
    void onMessageReceived(Message message);
    void onUserListUpdated(List<String> users);
    void onNotification(String text, boolean isError);
    void onConnectionClosed(String reason);
}
