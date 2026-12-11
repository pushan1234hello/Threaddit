package com.chatapp.db;

import com.chatapp.model.Message;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * DatabaseHelper handles all persistence operations using SQLite and JDBC.
 * It manages user registration, password verification, and chat message history.
 * 
 * Note for College Students:
 * - SQLite is a serverless, file-based SQL database (stored in chat_app.db).
 * - Methods that write or read are synchronized to prevent database locking issues
 *   when multiple client threads interact with the database concurrently.
 */
public class DatabaseHelper {
    private static final String DB_PATH = resolveDatabasePath();
    private static final String DB_URL = "jdbc:sqlite:" + DB_PATH;

    private static String resolveDatabasePath() {
        String configured = System.getenv("CHAT_DB_PATH");
        if (configured == null || configured.trim().isEmpty()) configured = "chat_app.db";
        java.io.File file = new java.io.File(configured).getAbsoluteFile();
        java.io.File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IllegalStateException("Cannot create database directory: " + parent);
        }
        return file.getPath().replace(java.io.File.separatorChar, '/');
    }

    public static String getDatabasePath() { return DB_PATH; }
    private static DatabaseHelper instance;

    /**
     * Singleton pattern ensures only one database connection manager exists.
     */
    public static synchronized DatabaseHelper getInstance() {
        if (instance == null) {
            instance = new DatabaseHelper();
        }
        return instance;
    }

    private DatabaseHelper() {
        try {
            // Load the SQLite JDBC Driver class
            Class.forName("org.sqlite.JDBC");
            initDatabase();
        } catch (ClassNotFoundException e) {
            System.err.println("[DatabaseHelper] SQLite JDBC driver not found! Ensure sqlite-jdbc.jar is in classpath.");
            e.printStackTrace();
        }
    }

    /**
     * Returns a new connection to the SQLite database file.
     */
    private Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(DB_URL);
        try (Statement statement = conn.createStatement()) {
            statement.execute("PRAGMA busy_timeout=10000;");
        }
        return conn;
    }

    /**
     * Creates required database tables if they do not already exist.
     */
    private void initDatabase() {
        String createUsersTable = "CREATE TABLE IF NOT EXISTS users ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "username TEXT UNIQUE NOT NULL, "
                + "password_hash TEXT NOT NULL, "
                + "display_name TEXT NOT NULL, "
                + "created_at TEXT NOT NULL"
                + ");";

        String createMessagesTable = "CREATE TABLE IF NOT EXISTS messages ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "sender TEXT NOT NULL, "
                + "recipient TEXT NOT NULL, "
                + "content TEXT NOT NULL, "
                + "timestamp TEXT NOT NULL"
                + ");";

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createUsersTable);
            stmt.execute(createMessagesTable);
            stmt.execute("PRAGMA journal_mode=WAL;");
            System.out.println("[DatabaseHelper] SQLite database initialized successfully (" + DB_PATH + ").");
        } catch (SQLException e) {
            System.err.println("[DatabaseHelper] Error initializing database tables: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Registers a new user with a hashed password.
     * 
     * @param username    The unique username
     * @param rawPassword The raw password (will be hashed with SHA-256)
     * @param displayName The user's full/display name
     * @return true if registration succeeded, false if username already exists or error occurred
     */
    public synchronized boolean registerUser(String username, String rawPassword, String displayName) {
        if (username == null || rawPassword == null || username.trim().isEmpty() || rawPassword.trim().isEmpty()) {
            return false;
        }

        String sql = "INSERT INTO users (username, password_hash, display_name, created_at) VALUES (?, ?, ?, ?);";
        String hash = hashPassword(rawPassword);
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username.trim().toLowerCase());
            pstmt.setString(2, hash);
            pstmt.setString(3, displayName.trim());
            pstmt.setString(4, now);
            pstmt.executeUpdate();
            System.out.println("[DatabaseHelper] User registered: " + username);
            return true;
        } catch (SQLException e) {
            // Error code for SQLite unique constraint violation is 19
            System.err.println("[DatabaseHelper] Registration failed for " + username + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * Verifies if the provided username and password match database records.
     * 
     * @param username    The username
     * @param rawPassword The raw password
     * @return true if credentials are valid, false otherwise
     */
    public synchronized boolean authenticateUser(String username, String rawPassword) {
        if (username == null || rawPassword == null) {
            return false;
        }

        String sql = "SELECT password_hash FROM users WHERE username = ?;";
        String expectedHash = hashPassword(rawPassword);

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username.trim().toLowerCase());
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    String storedHash = rs.getString("password_hash");
                    return storedHash.equals(expectedHash);
                }
            }
        } catch (SQLException e) {
            System.err.println("[DatabaseHelper] Authentication error: " + e.getMessage());
        }
        return false;
    }

    /**
     * Retrieves the display name of a user.
     */
    public synchronized String getDisplayName(String username) {
        String sql = "SELECT display_name FROM users WHERE username = ?;";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username.trim().toLowerCase());
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("display_name");
                }
            }
        } catch (SQLException e) {
            System.err.println("[DatabaseHelper] Error fetching display name: " + e.getMessage());
        }
        return username; // fallback to username
    }

    /**
     * Saves a sent message into the SQLite messages table.
     */
    public synchronized void saveMessage(String sender, String recipient, String content, String timestamp) {
        String sql = "INSERT INTO messages (sender, recipient, content, timestamp) VALUES (?, ?, ?, ?);";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, sender);
            pstmt.setString(2, recipient);
            pstmt.setString(3, content);
            pstmt.setString(4, timestamp);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[DatabaseHelper] Error saving message: " + e.getMessage());
        }
    }

    /**
     * Retrieves recent public chat messages to provide context when a new client connects.
     * 
     * @param limit Max number of recent messages to return
     * @return List of Message objects in chronological order
     */
    public synchronized List<Message> getRecentMessages(int limit) {
        List<Message> list = new ArrayList<>();
        String sql = "SELECT sender, recipient, content, timestamp FROM messages "
                + "WHERE recipient = 'ALL' "
                + "ORDER BY id DESC LIMIT ?;";

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, limit);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    Message msg = new Message(
                            Message.Type.CHAT_PUBLIC,
                            rs.getString("sender"),
                            rs.getString("recipient"),
                            rs.getString("content"),
                            rs.getString("timestamp")
                    );
                    list.add(msg);
                }
            }
        } catch (SQLException e) {
            System.err.println("[DatabaseHelper] Error fetching recent messages: " + e.getMessage());
        }

        // Reverse so the oldest of the recent messages appears first
        Collections.reverse(list);
        return list;
    }

    /**
     * Retrieves all messages stored in the database (for admin inspection).
     */
    public synchronized List<Message> getAllMessages() {
        List<Message> list = new ArrayList<>();
        String sql = "SELECT sender, recipient, content, timestamp FROM messages ORDER BY id ASC;";

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                Message.Type type = "ALL".equalsIgnoreCase(rs.getString("recipient"))
                        ? Message.Type.CHAT_PUBLIC
                        : Message.Type.CHAT_PRIVATE;
                Message msg = new Message(
                        type,
                        rs.getString("sender"),
                        rs.getString("recipient"),
                        rs.getString("content"),
                        rs.getString("timestamp")
                );
                list.add(msg);
            }
        } catch (SQLException e) {
            System.err.println("[DatabaseHelper] Error fetching all messages: " + e.getMessage());
        }
        return list;
    }

    /**
     * Hashes raw passwords using standard SHA-256 algorithm.
     */
    private String hashPassword(String rawPassword) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedhash = digest.digest(rawPassword.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : encodedhash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }
}
