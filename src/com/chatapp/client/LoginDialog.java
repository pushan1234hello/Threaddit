package com.chatapp.client;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.IOException;

/**
 * LoginDialog handles user authentication and registration in Swing.
 * 
 * Features:
 * - Tab 1: Existing user Login
 * - Tab 2: New user Registration
 * - Connects to the server socket and validates credentials against SQLite.
 */
public class LoginDialog extends JDialog {
    private ChatClient client;
    private boolean authenticated = false;

    // Login Form Fields
    private JTextField loginHostField;
    private JTextField loginPortField;
    private JTextField loginUsernameField;
    private JPasswordField loginPasswordField;

    // Register Form Fields
    private JTextField regHostField;
    private JTextField regPortField;
    private JTextField regUsernameField;
    private JTextField regDisplayNameField;
    private JPasswordField regPasswordField;
    private JPasswordField regConfirmPasswordField;

    public LoginDialog(Frame parent) {
        super(parent, "Chat Application - Login / Register", true);
        initUI();
    }

    private void initUI() {
        setSize(420, 360);
        setLocationRelativeTo(getParent());
        setResizable(false);
        setLayout(new BorderLayout());

        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.addTab("Sign In", createLoginPanel());
        tabbedPane.addTab("Register New User", createRegisterPanel());

        add(tabbedPane, BorderLayout.CENTER);
    }

    private JPanel createLoginPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(new EmptyBorder(15, 20, 15, 20));

        JPanel form = new JPanel(new GridLayout(4, 2, 8, 10));

        form.add(new JLabel("Server Host / URL:"));
        loginHostField = new JTextField(defaultServerHost());
        form.add(loginHostField);

        form.add(new JLabel("Server Port:"));
        loginPortField = new JTextField(defaultServerPort());
        form.add(loginPortField);

        form.add(new JLabel("Username:"));
        loginUsernameField = new JTextField();
        form.add(loginUsernameField);

        form.add(new JLabel("Password:"));
        loginPasswordField = new JPasswordField();
        form.add(loginPasswordField);

        panel.add(form, BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
        JButton cancelBtn = new JButton("Exit");
        cancelBtn.addActionListener(e -> System.exit(0));

        JButton loginBtn = new JButton("Login");
        loginBtn.setBackground(new Color(25, 118, 210));
        loginBtn.setForeground(Color.WHITE);
        loginBtn.setFocusPainted(false);
        loginBtn.addActionListener(e -> doLogin());

        // Press Enter to trigger login
        getRootPane().setDefaultButton(loginBtn);

        btnPanel.add(cancelBtn);
        btnPanel.add(loginBtn);
        panel.add(btnPanel, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel createRegisterPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(new EmptyBorder(15, 20, 15, 20));

        JPanel form = new JPanel(new GridLayout(6, 2, 8, 8));

        form.add(new JLabel("Server Host / URL:"));
        regHostField = new JTextField(defaultServerHost());
        form.add(regHostField);

        form.add(new JLabel("Server Port:"));
        regPortField = new JTextField(defaultServerPort());
        form.add(regPortField);

        form.add(new JLabel("Username:"));
        regUsernameField = new JTextField();
        form.add(regUsernameField);

        form.add(new JLabel("Full Name:"));
        regDisplayNameField = new JTextField();
        form.add(regDisplayNameField);

        form.add(new JLabel("Password:"));
        regPasswordField = new JPasswordField();
        form.add(regPasswordField);

        form.add(new JLabel("Confirm Password:"));
        regConfirmPasswordField = new JPasswordField();
        form.add(regConfirmPasswordField);

        panel.add(form, BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
        JButton regBtn = new JButton("Register & Sign In");
        regBtn.setBackground(new Color(46, 125, 50));
        regBtn.setForeground(Color.WHITE);
        regBtn.setFocusPainted(false);
        regBtn.addActionListener(e -> doRegister());

        btnPanel.add(regBtn);
        panel.add(btnPanel, BorderLayout.SOUTH);

        return panel;
    }

    private String defaultServerHost() {
        String value = System.getProperty("chat.server.url");
        if (value == null || value.isBlank()) value = System.getenv("CHAT_SERVER_URL");
        if (value == null || value.isBlank()) value = System.getenv("CHAT_SERVER_HOST");
        return value == null || value.isBlank() ? "localhost" : value.trim();
    }

    private String defaultServerPort() {
        String value = System.getenv("CHAT_SERVER_PORT");
        return value == null || value.isBlank() ? "5000" : value.trim();
    }

    private void doLogin() {
        String host = loginHostField.getText().trim();
        String portStr = loginPortField.getText().trim();
        String username = loginUsernameField.getText().trim();
        String password = new String(loginPasswordField.getPassword());

        if (host.isEmpty() || portStr.isEmpty() || username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please fill in all fields.", "Input Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            int port = Integer.parseInt(portStr);
            client = new ChatClient();
            client.connect(host, port);

            String error = client.login(username, password);
            if (error == null) {
                // Successful login
                authenticated = true;
                dispose();
            } else {
                client.disconnect();
                JOptionPane.showMessageDialog(this, error, "Login Failed", JOptionPane.ERROR_MESSAGE);
            }
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Port must be a valid number.", "Error", JOptionPane.ERROR_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Cannot connect to server at " + host + ":" + portStr + "\nMake sure the Server is running first!", "Connection Failed", JOptionPane.ERROR_MESSAGE);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Login error: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void doRegister() {
        String host = regHostField.getText().trim();
        String portStr = regPortField.getText().trim();
        String username = regUsernameField.getText().trim();
        String displayName = regDisplayNameField.getText().trim();
        String password = new String(regPasswordField.getPassword());
        String confirm = new String(regConfirmPasswordField.getPassword());

        if (host.isEmpty() || portStr.isEmpty() || username.isEmpty() || displayName.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please fill in all fields.", "Input Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!password.equals(confirm)) {
            JOptionPane.showMessageDialog(this, "Passwords do not match!", "Registration Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (username.length() < 3) {
            JOptionPane.showMessageDialog(this, "Username must be at least 3 characters long.", "Registration Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            int port = Integer.parseInt(portStr);
            client = new ChatClient();
            client.connect(host, port);

            String error = client.register(username, password, displayName);
            if (error == null) {
                JOptionPane.showMessageDialog(this, "Account successfully registered!\nWelcome, " + displayName + "!", "Registration Success", JOptionPane.INFORMATION_MESSAGE);
                authenticated = true;
                dispose();
            } else {
                client.disconnect();
                JOptionPane.showMessageDialog(this, error, "Registration Failed", JOptionPane.ERROR_MESSAGE);
            }
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Port must be a valid number.", "Error", JOptionPane.ERROR_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Cannot connect to server at " + host + ":" + portStr + "\nMake sure the Server is running first!", "Connection Failed", JOptionPane.ERROR_MESSAGE);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Registration error: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public ChatClient getClient() {
        return client;
    }
}
