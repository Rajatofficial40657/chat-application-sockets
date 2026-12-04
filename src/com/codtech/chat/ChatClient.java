package com.codtech.chat;

import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * ChatClient
 * ----------
 * The chat window (Java Swing). It connects to a ChatServer, shows incoming
 * messages in the big text area and the online users in the list on the right.
 * A background thread reads from the socket so the window never freezes.
 */
public class ChatClient extends JFrame {

    private final JTextArea chatArea = new JTextArea();
    private final JTextField inputField = new JTextField();
    private final JButton sendButton = new JButton("Send");
    private final DefaultListModel<String> usersModel = new DefaultListModel<>();
    private final JList<String> usersList = new JList<>(usersModel);

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private String username = "";

    public ChatClient() {
        super("Chat Application - Codtech Internship");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        buildUI();
        // On window close, tell the server we are leaving
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                disconnect();
                dispose();
                System.exit(0);
            }
        });
    }

    // ---------------------------------------------------------------------
    // User interface
    // ---------------------------------------------------------------------
    private void buildUI() {
        setLayout(new BorderLayout(8, 8));
        getRootPane().setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        chatArea.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        add(new JScrollPane(chatArea), BorderLayout.CENTER);

        // Online users panel
        JPanel right = new JPanel(new BorderLayout());
        right.setPreferredSize(new Dimension(150, 0));
        right.add(new JLabel("  Online users", SwingConstants.LEFT), BorderLayout.NORTH);
        right.add(new JScrollPane(usersList), BorderLayout.CENTER);
        // Double-click a user to start a private message
        usersList.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && usersList.getSelectedValue() != null) {
                    inputField.setText("/pm " + usersList.getSelectedValue() + " ");
                    inputField.requestFocusInWindow();
                }
            }
        });
        add(right, BorderLayout.EAST);

        // Input row
        JPanel bottom = new JPanel(new BorderLayout(6, 6));
        inputField.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        bottom.add(inputField, BorderLayout.CENTER);
        bottom.add(sendButton, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);

        sendButton.addActionListener(e -> sendMessage());
        inputField.addActionListener(e -> sendMessage());   // Enter key

        setSize(680, 480);
        setMinimumSize(new Dimension(500, 350));
        setLocationRelativeTo(null);
    }

    // ---------------------------------------------------------------------
    // Connecting
    // ---------------------------------------------------------------------

    /** Asks for server details, connects and logs in. Returns false if the user cancels. */
    public boolean connect() {
        JTextField hostField = new JTextField("localhost");
        JTextField portField = new JTextField(String.valueOf(ChatServer.DEFAULT_PORT));
        JTextField nameField = new JTextField();
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Server address:")); form.add(hostField);
        form.add(new JLabel("Port:"));           form.add(portField);
        form.add(new JLabel("Username:"));       form.add(nameField);

        while (true) {
            int choice = JOptionPane.showConfirmDialog(null, form, "Connect to chat server",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (choice != JOptionPane.OK_OPTION) return false;

            try {
                socket = new Socket(hostField.getText().trim(), Integer.parseInt(portField.getText().trim()));
                in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

                if (login(nameField.getText().trim())) { username = nameField.getText().trim(); return true; }
                closeQuietly();          // name rejected: reconnect so the user can try again
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(null, "Port must be a number.");
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null,
                        "Could not connect to the server.\nIs it running?\n\n" + e.getMessage());
            }
        }
    }

    /** Sends the username and waits for the server's answer. */
    private boolean login(String name) throws IOException {
        in.readLine();               // server asks "NAME?"
        out.println(name);
        String answer = in.readLine();
        if ("OK".equals(answer)) return true;

        if ("TAKEN".equals(answer)) {
            JOptionPane.showMessageDialog(null, "That username is already in use. Choose another.");
        } else {
            JOptionPane.showMessageDialog(null,
                    "Invalid username.\nUse 2-15 letters, digits or underscore.");
        }
        return false;
    }

    /** Starts the background thread that listens to the server. */
    public void startListening(String title) {
        setTitle("Chat Application - logged in as " + title);
        new Thread(this::readLoop, "reader").start();
    }

    private void readLoop() {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                final String l = line;
                // Swing components must be updated on the Event Dispatch Thread
                SwingUtilities.invokeLater(() -> handleServerLine(l));
            }
        } catch (IOException ignored) { }
        SwingUtilities.invokeLater(() -> {
            appendChat("--- Disconnected from server ---");
            inputField.setEnabled(false);
            sendButton.setEnabled(false);
        });
    }

    private void handleServerLine(String line) {
        if (line.startsWith("MSG|")) {
            appendChat(line.substring(4));
        } else if (line.startsWith("USERS|")) {
            usersModel.clear();
            String list = line.substring(6);
            if (!list.isEmpty()) {
                for (String u : list.split(",")) usersModel.addElement(u);
            }
        }
    }

    // ---------------------------------------------------------------------
    // Sending and disconnecting
    // ---------------------------------------------------------------------
    private void sendMessage() {
        String text = inputField.getText().trim();
        if (text.isEmpty() || out == null) return;
        out.println(text);
        inputField.setText("");
    }

    private void appendChat(String text) {
        chatArea.append(text + "\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());   // auto-scroll
    }

    private void disconnect() {
        if (out != null) out.println("/quit");
        closeQuietly();
    }

    private void closeQuietly() {
        try { if (socket != null) socket.close(); } catch (IOException ignored) { }
    }

    // ---------------------------------------------------------------------
    // Run:  java -cp out com.codtech.chat.ChatClient
    // ---------------------------------------------------------------------
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) { }

        SwingUtilities.invokeLater(() -> {
            ChatClient client = new ChatClient();
            if (client.connect()) {
                client.setVisible(true);
                client.startListening(client.username);
            } else {
                System.exit(0);
            }
        });
    }
}
