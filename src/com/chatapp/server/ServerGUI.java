package com.chatapp.server;

import com.chatapp.db.DatabaseHelper;
import com.chatapp.model.Message;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/**
 * ServerGUI provides a graphical dashboard for monitoring and managing the Chat Server.
 * 
 * Features:
 * - Start / Stop Server button
 * - Live Connected Clients counter and JList
 * - Real-time activity log console
 * - SQLite Database Message viewer dialog (verifies backend persistence)
 */
public class ServerGUI extends JFrame implements ServerLogListener {
    private final ChatServer server;
    private JTextField portField;
    private JButton startBtn;
    private JButton stopBtn;
    private JLabel statusLabel;
    private DefaultListModel<String> clientListModel;
    private JList<String> clientList;
    private JTextArea logArea;
    private JLabel clientCountLabel;

    public ServerGUI() {
        super("Chat Server Control Panel (SQLite & WebSocket)");
        this.server = new ChatServer();
        this.server.setLogListener(this);

        initUI();
    }

    private void initUI() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(800, 550);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // Top Control Panel
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 10));
        topPanel.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Color.LIGHT_GRAY));

        topPanel.add(new JLabel("Port:"));
        portField = new JTextField("5000", 6);
        topPanel.add(portField);

        startBtn = new JButton("Start Server");
        startBtn.setBackground(new Color(46, 125, 50));
        startBtn.setForeground(Color.WHITE);
        startBtn.setFocusPainted(false);
        startBtn.addActionListener(e -> startServerAction());
        topPanel.add(startBtn);

        stopBtn = new JButton("Stop Server");
        stopBtn.setBackground(new Color(198, 40, 40));
        stopBtn.setForeground(Color.WHITE);
        stopBtn.setEnabled(false);
        stopBtn.setFocusPainted(false);
        stopBtn.addActionListener(e -> stopServerAction());
        topPanel.add(stopBtn);

        statusLabel = new JLabel("Status: Stopped");
        statusLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        statusLabel.setForeground(new Color(198, 40, 40));
        topPanel.add(Box.createHorizontalStrut(15));
        topPanel.add(statusLabel);

        add(topPanel, BorderLayout.NORTH);

        // Center Split: Left = Active Clients, Right = Server Logs
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setDividerLocation(220);

        // Left Panel: Connected Clients
        JPanel clientsPanel = new JPanel(new BorderLayout(5, 5));
        clientsPanel.setBorder(new EmptyBorder(8, 8, 8, 4));
        clientCountLabel = new JLabel("Online Clients (0):");
        clientCountLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        clientsPanel.add(clientCountLabel, BorderLayout.NORTH);

        clientListModel = new DefaultListModel<>();
        clientList = new JList<>(clientListModel);
        clientList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        clientsPanel.add(new JScrollPane(clientList), BorderLayout.CENTER);
        splitPane.setLeftComponent(clientsPanel);

        // Right Panel: Activity Log
        JPanel logPanel = new JPanel(new BorderLayout(5, 5));
        logPanel.setBorder(new EmptyBorder(8, 4, 8, 8));
        JLabel logLabel = new JLabel("Server Activity Log:");
        logLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        logPanel.add(logLabel, BorderLayout.NORTH);

        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        logArea.setBackground(new Color(245, 245, 245));
        JScrollPane logScroll = new JScrollPane(logArea);
        logPanel.add(logScroll, BorderLayout.CENTER);
        splitPane.setRightComponent(logPanel);

        add(splitPane, BorderLayout.CENTER);

        // Bottom Panel: Database View & Clear Controls
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        bottomPanel.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Color.LIGHT_GRAY));

        JButton viewDbBtn = new JButton("View SQLite Chat History");
        viewDbBtn.addActionListener(e -> showDatabaseViewerDialog());
        bottomPanel.add(viewDbBtn);

        JButton clearLogBtn = new JButton("Clear Console");
        clearLogBtn.addActionListener(e -> logArea.setText(""));
        bottomPanel.add(clearLogBtn);

        add(bottomPanel, BorderLayout.SOUTH);
    }

    private void startServerAction() {
        try {
            int port = Integer.parseInt(portField.getText().trim());
            boolean ok = server.startServer(port);
            if (!ok) {
                JOptionPane.showMessageDialog(this, "Could not start server on port " + port, "Server Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Please enter a valid numeric port number.", "Input Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void stopServerAction() {
        server.stopServer();
    }

    private void showDatabaseViewerDialog() {
        JDialog dbDialog = new JDialog(this, "SQLite Database: Stored Chat Messages", true);
        dbDialog.setSize(700, 400);
        dbDialog.setLocationRelativeTo(this);
        dbDialog.setLayout(new BorderLayout());

        String[] columns = {"Timestamp", "Sender", "Recipient", "Message Content"};
        DefaultTableModel model = new DefaultTableModel(columns, 0);

        List<Message> allMessages = DatabaseHelper.getInstance().getAllMessages();
        for (Message m : allMessages) {
            model.addRow(new Object[]{
                    m.getTimestamp(),
                    m.getSender(),
                    m.getRecipient(),
                    m.getContent()
            });
        }

        JTable table = new JTable(model);
        table.setFillsViewportHeight(true);
        table.getColumnModel().getColumn(0).setPreferredWidth(140);
        table.getColumnModel().getColumn(1).setPreferredWidth(90);
        table.getColumnModel().getColumn(2).setPreferredWidth(90);
        table.getColumnModel().getColumn(3).setPreferredWidth(340);

        dbDialog.add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JLabel info = new JLabel("Total stored messages in chat_app.db: " + allMessages.size() + "  ");
        btnPanel.add(info);
        JButton close = new JButton("Close");
        close.addActionListener(e -> dbDialog.dispose());
        btnPanel.add(close);
        dbDialog.add(btnPanel, BorderLayout.SOUTH);

        dbDialog.setVisible(true);
    }

    // Callbacks from ServerLogListener (invoked from background threads)
    @Override
    public void onLog(String message) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    @Override
    public void onUserListChanged(List<String> onlineUsers) {
        SwingUtilities.invokeLater(() -> {
            clientListModel.clear();
            for (String u : onlineUsers) {
                clientListModel.addElement(u);
            }
            clientCountLabel.setText("Online Clients (" + onlineUsers.size() + "):");
        });
    }

    @Override
    public void onServerStatusChanged(boolean running, int port) {
        SwingUtilities.invokeLater(() -> {
            if (running) {
                statusLabel.setText("Status: Running on Port " + port);
                statusLabel.setForeground(new Color(46, 125, 50));
                startBtn.setEnabled(false);
                portField.setEnabled(false);
                stopBtn.setEnabled(true);
            } else {
                statusLabel.setText("Status: Stopped");
                statusLabel.setForeground(new Color(198, 40, 40));
                startBtn.setEnabled(true);
                portField.setEnabled(true);
                stopBtn.setEnabled(false);
            }
        });
    }

    public static void main(String[] args) {
        // Set native system look and feel for a clean modern UI appearance
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            ServerGUI gui = new ServerGUI();
            gui.setVisible(true);
        });
    }
}
