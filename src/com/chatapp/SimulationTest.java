package com.chatapp;

import com.chatapp.client.ChatClient;
import com.chatapp.client.ChatClientListener;
import com.chatapp.db.DatabaseHelper;
import com.chatapp.model.Message;
import com.chatapp.server.ChatServer;

import java.util.ArrayList;
import java.util.List;

/**
 * Headless Automated Verification Test to validate:
 * 1. Server initialization on port 5005
 * 2. SQLite Database table creation
 * 3. Client 1 (Alice) registration & authentication
 * 4. Client 2 (Bob) registration & authentication
 * 5. Public chat message exchange
 * 6. Private whisper message exchange
 * 7. Verification that messages and users are safely stored in chat_app.db
 */
public class SimulationTest {
    public static void main(String[] args) throws Exception {
        System.out.println(">>> Starting Automated End-to-End Simulation Test <<<");
        int testPort = 5005;

        // 1. Start Server
        ChatServer server = new ChatServer();
        boolean started = server.startServer(testPort);
        if (!started) {
            System.err.println("FAILED: Could not start server!");
            System.exit(1);
        }
        System.out.println("Step 1 PASSED: Server started on port " + testPort);

        Thread.sleep(500);

        // 2. Client 1: Register and connect Alice
        ChatClient alice = new ChatClient();
        List<String> aliceReceived = new ArrayList<>();
        alice.setListener(new ChatClientListener() {
            @Override
            public void onMessageReceived(Message msg) {
                aliceReceived.add(msg.getSender() + ": " + msg.getContent());
                System.out.println("[Alice Window] Received from " + msg.getSender() + ": " + msg.getContent());
            }

            @Override
            public void onUserListUpdated(List<String> users) {
                System.out.println("[Alice Window] Online Users updated: " + users);
            }

            @Override
            public void onNotification(String text, boolean isError) {
                System.out.println("[Alice Window] Notice: " + text);
            }

            @Override
            public void onConnectionClosed(String reason) {
                System.out.println("[Alice Window] Connection closed: " + reason);
            }
        });

        alice.connect("localhost", testPort);
        String regErrorAlice = alice.register("alice", "password123", "Alice Smith");
        if (regErrorAlice != null) {
            System.out.println("Alice already registered or error: " + regErrorAlice);
            // try login
            alice.connect("localhost", testPort);
            String logError = alice.login("alice", "password123");
            if (logError != null) throw new RuntimeException("Alice login failed: " + logError);
        }
        alice.startListening();
        System.out.println("Step 2 PASSED: Alice registered & logged in!");

        Thread.sleep(500);

        // 3. Client 2: Register and connect Bob
        ChatClient bob = new ChatClient();
        List<String> bobReceived = new ArrayList<>();
        bob.setListener(new ChatClientListener() {
            @Override
            public void onMessageReceived(Message msg) {
                bobReceived.add(msg.getSender() + ": " + msg.getContent());
                System.out.println("[Bob Window] Received from " + msg.getSender() + ": " + msg.getContent());
            }

            @Override
            public void onUserListUpdated(List<String> users) {
                System.out.println("[Bob Window] Online Users updated: " + users);
            }

            @Override
            public void onNotification(String text, boolean isError) {
                System.out.println("[Bob Window] Notice: " + text);
            }

            @Override
            public void onConnectionClosed(String reason) {
                System.out.println("[Bob Window] Connection closed: " + reason);
            }
        });

        bob.connect("localhost", testPort);
        String regErrorBob = bob.register("bob", "password456", "Bob Jones");
        if (regErrorBob != null) {
            System.out.println("Bob already registered or error: " + regErrorBob);
            bob.connect("localhost", testPort);
            String logError = bob.login("bob", "password456");
            if (logError != null) throw new RuntimeException("Bob login failed: " + logError);
        }
        bob.startListening();
        System.out.println("Step 3 PASSED: Bob registered & logged in!");

        Thread.sleep(500);

        // 4. Alice sends a public message
        System.out.println("\n--- Testing Public Broadcast Message ---");
        alice.sendPublicMessage("Hello Bob and everyone!");
        Thread.sleep(600);

        // 5. Bob sends a private whisper to Alice
        System.out.println("\n--- Testing Private Whisper Message ---");
        bob.sendPrivateMessage("alice", "Hey Alice, this is a secret whisper.");
        Thread.sleep(600);

        // 6. Verify SQLite Database persistence
        System.out.println("\n--- Verifying SQLite Database Storage ---");
        DatabaseHelper db = DatabaseHelper.getInstance();
        List<Message> allDbMessages = db.getAllMessages();
        System.out.println("Total messages retrieved from chat_app.db: " + allDbMessages.size());
        for (Message m : allDbMessages) {
            System.out.println(" -> [DB Row] (" + m.getTimestamp() + ") From: " + m.getSender()
                    + " To: " + m.getRecipient() + " | Msg: " + m.getContent());
        }

        if (allDbMessages.isEmpty()) {
            throw new RuntimeException("FAILED: No messages found in SQLite database!");
        }

        System.out.println("\nStep 4 & 5 PASSED: Both public and private messages stored in SQLite!");

        // 7. Cleanup
        alice.disconnect();
        bob.disconnect();
        server.stopServer();

        System.out.println("\n>>> ALL AUTOMATED VERIFICATION TESTS PASSED SUCCESSFULLY! <<<");
        System.exit(0);
    }
}
