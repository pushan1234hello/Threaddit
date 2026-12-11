package com.chatapp.client;

import com.chatapp.model.Message;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;
import java.awt.*;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * ClientGUI provides a responsive desktop chat interface built with Java Swing.
 * 
 * Multithreading & Swing Concurrency Concepts for Students:
 * 1. Responsive Interface: Sockets block waiting for data. If socket reads were executed
 *    on the Swing Event Dispatch Thread (EDT), the window would freeze, stop repainting,
 *    and become unresponsive to mouse clicks.
 * 2. Background Listening: ChatClient runs a separate background thread continuously waiting
 *    for incoming messages from the server.
 * 3. Swing Thread-Safety: Any method modifying Swing UI components (such as updating JTextPane
 *    or JList) MUST run on the EDT. Therefore, all listener callbacks wrap UI manipulations in
 *    SwingUtilities.invokeLater(() -> { ... });
 */
public class ClientGUI extends JFrame implements ChatClientListener {
    private ChatClient client;
    private JLabel userBadgeLabel;
    private JLabel connectionBadgeLabel;
    private JButton disconnectBtn;

    // Chat display
    private JTextPane chatPane;
    private HTMLEditorKit htmlKit;
    private HTMLDocument htmlDoc;

    // Online users sidebar
    private DefaultListModel<String> userListModel;
    private JList<String> userList;
    private JLabel onlineCountLabel;

    // Input controls
    private JComboBox<String> recipientComboBox;
    private JTextField messageInputField;
    private JButton sendBtn;

    public ClientGUI(ChatClient client) {
        super("Chat Desktop - " + client.getDisplayName() + " (@" + client.getUsername() + ")");
        this.client = client;
        this.client.setListener(this);

        initUI();
        this.client.startListening();
    }

    private void initUI() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(850, 600);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        // 1. Top Header Bar
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBackground(new Color(245, 247, 250));
        headerPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(220, 224, 230)),
                new EmptyBorder(10, 15, 10, 15)
        ));

        JPanel userInfoPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        userInfoPanel.setOpaque(false);
        userBadgeLabel = new JLabel("Logged in: " + client.getDisplayName() + " (@" + client.getUsername() + ")");
        userBadgeLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        userInfoPanel.add(userBadgeLabel);

        connectionBadgeLabel = new JLabel(" [Online]");
        connectionBadgeLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        connectionBadgeLabel.setForeground(new Color(46, 125, 50));
        userInfoPanel.add(connectionBadgeLabel);
        headerPanel.add(userInfoPanel, BorderLayout.WEST);

        disconnectBtn = new JButton("Disconnect");
        disconnectBtn.setFocusPainted(false);
        disconnectBtn.setBackground(new Color(239, 83, 80));
        disconnectBtn.setForeground(Color.WHITE);
        disconnectBtn.addActionListener(e -> handleDisconnect());
        headerPanel.add(disconnectBtn, BorderLayout.EAST);

        add(headerPanel, BorderLayout.NORTH);

        // 2. Main Content: SplitPane with Online Users (Left) and Chat Conversation (Right)
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setDividerLocation(220);

        // Left Panel: Online Users
        JPanel usersPanel = new JPanel(new BorderLayout(5, 5));
        usersPanel.setBorder(new EmptyBorder(8, 8, 8, 4));

        onlineCountLabel = new JLabel("Online Users (1):");
        onlineCountLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        usersPanel.add(onlineCountLabel, BorderLayout.NORTH);

        userListModel = new DefaultListModel<>();
        userList = new JList<>(userListModel);
        userList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        userList.setFont(new Font("SansSerif", Font.PLAIN, 13));

        // Clicking a user in the list automatically selects them in the Recipient dropdown
        userList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                String selected = userList.getSelectedValue();
                if (selected != null) {
                    if (selected.startsWith("Everyone (Public)")) {
                        recipientComboBox.setSelectedItem("Everyone (Public)");
                    } else {
                        // Strip (You) marker if present
                        String target = selected.replace(" (You)", "").trim();
                        recipientComboBox.setSelectedItem(target);
                    }
                }
            }
        });

        usersPanel.add(new JScrollPane(userList), BorderLayout.CENTER);
        splitPane.setLeftComponent(usersPanel);

        // Right Panel: Chat Message Area
        JPanel chatPanel = new JPanel(new BorderLayout(5, 5));
        chatPanel.setBorder(new EmptyBorder(8, 4, 8, 8));

        chatPane = new JTextPane();
        chatPane.setEditable(false);
        chatPane.setContentType("text/html");
        htmlKit = new HTMLEditorKit();
        htmlDoc = new HTMLDocument();
        chatPane.setEditorKit(htmlKit);
        chatPane.setDocument(htmlDoc);

        // Set clean base HTML style
        try {
            htmlKit.insertHTML(htmlDoc, htmlDoc.getLength(),
                    "<html><body style='font-family:Segoe UI, Tahoma, sans-serif; font-size:12px; margin:5px;'></body></html>", 0, 0, null);
        } catch (Exception ignored) {}

        JScrollPane chatScroll = new JScrollPane(chatPane);
        chatPanel.add(chatScroll, BorderLayout.CENTER);
        splitPane.setRightComponent(chatPanel);

        add(splitPane, BorderLayout.CENTER);

        // 3. Bottom Input Bar
        JPanel bottomPanel = new JPanel(new BorderLayout(8, 8));
        bottomPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(220, 224, 230)),
                new EmptyBorder(10, 15, 10, 15)
        ));

        // Recipient dropdown selector
        JPanel targetPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        targetPanel.add(new JLabel("Send to:"));
        recipientComboBox = new JComboBox<>(new String[]{"Everyone (Public)"});
        recipientComboBox.setPreferredSize(new Dimension(160, 28));
        targetPanel.add(recipientComboBox);
        bottomPanel.add(targetPanel, BorderLayout.WEST);

        // Message text input field & Send button
        JPanel sendPanel = new JPanel(new BorderLayout(8, 0));
        messageInputField = new JTextField();
        messageInputField.setFont(new Font("SansSerif", Font.PLAIN, 13));
        messageInputField.addActionListener(e -> sendMessage());
        sendPanel.add(messageInputField, BorderLayout.CENTER);

        sendBtn = new JButton("Send Message");
        sendBtn.setBackground(new Color(25, 118, 210));
        sendBtn.setForeground(Color.WHITE);
        sendBtn.setFocusPainted(false);
        sendBtn.addActionListener(e -> sendMessage());
        sendPanel.add(sendBtn, BorderLayout.EAST);

        bottomPanel.add(sendPanel, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);

        // Request focus on message box
        SwingUtilities.invokeLater(() -> messageInputField.requestFocusInWindow());
    }

    private void sendMessage() {
        String content = messageInputField.getText().trim();
        if (content.isEmpty()) return;

        String target = (String) recipientComboBox.getSelectedItem();
        if (target == null || target.equals("Everyone (Public)")) {
            client.sendPublicMessage(content);
        } else {
            client.sendPrivateMessage(target, content);
        }

        messageInputField.setText("");
        messageInputField.requestFocusInWindow();
    }

    private void handleDisconnect() {
        client.disconnect();
        connectionBadgeLabel.setText(" [Disconnected]");
        connectionBadgeLabel.setForeground(new Color(198, 40, 40));
        messageInputField.setEnabled(false);
        sendBtn.setEnabled(false);
        disconnectBtn.setText("Closed");
        disconnectBtn.setEnabled(false);
    }

    /**
     * Appends formatted HTML content into the conversation display.
     */
    private void appendChatHtml(String htmlSnippet) {
        try {
            htmlKit.insertHTML(htmlDoc, htmlDoc.getLength(), htmlSnippet, 0, 0, null);
            chatPane.setCaretPosition(htmlDoc.getLength());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // =========================================================================
    // ChatClientListener Callbacks (Invoked from background socket thread)
    // =========================================================================

    @Override
    public void onMessageReceived(Message msg) {
        SwingUtilities.invokeLater(() -> {
            String time = msg.getTimestamp() != null ? msg.getTimestamp() : "";
            String sender = msg.getSender();
            String content = escapeHtml(msg.getContent());

            if (msg.getType() == Message.Type.CHAT_PUBLIC) {
                if (sender.equalsIgnoreCase(client.getUsername())) {
                    // Own message
                    appendChatHtml(String.format(
                            "<div style='margin-bottom:6px;'><span style='color:#757575; font-size:10px;'>[%s]</span> <b style='color:#2E7D32;'>You:</b> %s</div>",
                            time, content
                    ));
                } else {
                    // Another user's public message
                    appendChatHtml(String.format(
                            "<div style='margin-bottom:6px;'><span style='color:#757575; font-size:10px;'>[%s]</span> <b style='color:#1565C0;'>%s:</b> %s</div>",
                            time, sender, content
                    ));
                }
            } else if (msg.getType() == Message.Type.CHAT_PRIVATE) {
                if (sender.equalsIgnoreCase(client.getUsername())) {
                    // Private message sent by You
                    appendChatHtml(String.format(
                            "<div style='margin-bottom:6px; background-color:#EDE7F6; padding:4px 8px; border-radius:4px;'>"
                                    + "<span style='color:#757575; font-size:10px;'>[%s]</span> <b style='color:#6A1B9A;'>[Whisper to @%s]:</b> %s</div>",
                            time, msg.getRecipient(), content
                    ));
                } else if ("SYSTEM".equalsIgnoreCase(sender)) {
                    // System feedback for private message
                    appendChatHtml(String.format(
                            "<div style='margin-bottom:6px; color:#C2185B;'><span style='color:#757575; font-size:10px;'>[%s]</span> [System Alert]: %s</div>",
                            time, content
                    ));
                } else {
                    // Private message received from someone
                    appendChatHtml(String.format(
                            "<div style='margin-bottom:6px; background-color:#F3E5F5; padding:4px 8px; border-radius:4px;'>"
                                    + "<span style='color:#757575; font-size:10px;'>[%s]</span> <b style='color:#6A1B9A;'>[Private from @%s]:</b> %s</div>",
                            time, sender, content
                    ));
                }
            }
        });
    }

    @Override
    public void onUserListUpdated(List<String> users) {
        SwingUtilities.invokeLater(() -> {
            userListModel.clear();
            userListModel.addElement("Everyone (Public)");

            String currentSelected = (String) recipientComboBox.getSelectedItem();
            recipientComboBox.removeAllItems();
            recipientComboBox.addItem("Everyone (Public)");

            for (String u : users) {
                if (u.equalsIgnoreCase(client.getUsername())) {
                    userListModel.addElement(u + " (You)");
                } else {
                    userListModel.addElement(u);
                    recipientComboBox.addItem(u);
                }
            }

            onlineCountLabel.setText("Online Users (" + users.size() + "):");

            // Restore previously selected recipient if still online
            if (currentSelected != null) {
                recipientComboBox.setSelectedItem(currentSelected);
            }
        });
    }

    @Override
    public void onNotification(String text, boolean isError) {
        SwingUtilities.invokeLater(() -> {
            String color = isError ? "#C62828" : "#546E7A";
            appendChatHtml(String.format(
                    "<div style='margin:4px 0; color:%s; font-style:italic;'>&#9873; %s</div>",
                    color, escapeHtml(text)
            ));
        });
    }

    @Override
    public void onConnectionClosed(String reason) {
        SwingUtilities.invokeLater(() -> {
            connectionBadgeLabel.setText(" [Disconnected]");
            connectionBadgeLabel.setForeground(new Color(198, 40, 40));
            messageInputField.setEnabled(false);
            sendBtn.setEnabled(false);
            disconnectBtn.setEnabled(false);

            appendChatHtml(String.format(
                    "<div style='margin:8px 0; padding:6px; background-color:#FFEBEE; color:#C62828; font-weight:bold;'>"
                            + "&#9888; %s</div>",
                    escapeHtml(reason)
            ));
        });
    }

    /**
     * Sanitizes plain text for safe insertion into HTML document.
     */
    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("\n", "<br/>");
    }

    /**
     * Client Launcher: prompts LoginDialog first, then opens ClientGUI on success.
     */
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            LoginDialog dialog = new LoginDialog(null);
            dialog.setVisible(true);

            if (dialog.isAuthenticated()) {
                ClientGUI chatWindow = new ClientGUI(dialog.getClient());
                chatWindow.setVisible(true);
            } else {
                System.exit(0);
            }
        });
    }
}
