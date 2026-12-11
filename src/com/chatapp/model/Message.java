package com.chatapp.model;

import java.io.Serializable;
import java.util.List;

/**
 * Represents a data packet transferred between the Chat Client and Server.
 * Gson serializes this model as JSON for WebSocket communication. Serializable
 * is retained for compatibility with older local test data / Java tooling.
 */
public class Message implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * Enumeration defining all possible message / command types in the protocol.
     */
    public enum Type {
        // Authentication types
        LOGIN,           // Client requests login (sender=username, content=password)
        REGISTER,        // Client requests registration (sender=username, recipient=displayName, content=password)
        AUTH_SUCCESS,    // Server confirms successful login/registration
        AUTH_FAILURE,    // Server rejects authentication with reason in content

        // Communication types
        CHAT_PUBLIC,     // Broadcast to all active users
        CHAT_PRIVATE,    // Whisper/direct message to a specific user
        
        // State synchronization types
        USER_JOIN,       // Server announces a new user joined
        USER_LEAVE,      // Server announces a user disconnected
        USER_LIST,       // Server provides the full list of online usernames
        HISTORY,         // Server delivers recent chat history from SQLite database
        
        // Connection management
        DISCONNECT       // Client gracefully disconnecting
    }

    private Type type;
    private String sender;
    private String recipient;
    private String content;
    private String timestamp;
    private List<String> onlineUsers;
    private List<Message> history;

    // Default constructor
    public Message() {}

    // Constructor for simple messages (e.g., public/private chat, notifications)
    public Message(Type type, String sender, String recipient, String content, String timestamp) {
        this.type = type;
        this.sender = sender;
        this.recipient = recipient;
        this.content = content;
        this.timestamp = timestamp;
    }

    // Getters and Setters
    public Type getType() {
        return type;
    }

    public void setType(Type type) {
        this.type = type;
    }

    public String getSender() {
        return sender;
    }

    public void setSender(String sender) {
        this.sender = sender;
    }

    public String getRecipient() {
        return recipient;
    }

    public void setRecipient(String recipient) {
        this.recipient = recipient;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public List<String> getOnlineUsers() {
        return onlineUsers;
    }

    public void setOnlineUsers(List<String> onlineUsers) {
        this.onlineUsers = onlineUsers;
    }

    public List<Message> getHistory() {
        return history;
    }

    public void setHistory(List<Message> history) {
        this.history = history;
    }

    @Override
    public String toString() {
        return "Message{" +
                "type=" + type +
                ", sender='" + sender + '\'' +
                ", recipient='" + recipient + '\'' +
                ", content='" + content + '\'' +
                ", timestamp='" + timestamp + '\'' +
                '}';
    }
}
