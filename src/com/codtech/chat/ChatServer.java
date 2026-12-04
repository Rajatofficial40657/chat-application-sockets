package com.codtech.chat;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ChatServer
 * ----------
 * Accepts many clients at once. Every client is served by its own thread
 * (ClientHandler), and messages are broadcast to everybody who is connected.
 *
 * PROTOCOL (plain text, one message per line, UTF-8)
 *   Server -> client:  NAME?                 ask for a username
 *                      OK / TAKEN / INVALID  answer to the username
 *                      MSG|<text>            a chat line to display
 *                      USERS|a,b,c           the current list of online users
 *   Client -> server:  <username>            first line after "NAME?"
 *                      <text>                a normal message (sent to everyone)
 *                      /pm <user> <text>     private message
 *                      /quit                 leave the chat
 */
public class ChatServer {

    public static final int DEFAULT_PORT = 5000;

    private final int port;
    private final Map<String, ClientHandler> clients = new ConcurrentHashMap<>(); // username -> handler
    private ServerSocket serverSocket;
    private volatile boolean running;

    public ChatServer(int port) {
        this.port = port;
    }

    /** Opens the port and starts accepting clients. Blocks until stop() is called. */
    public void start() throws IOException {
        serverSocket = new ServerSocket(port);
        running = true;
        log("Server started on port " + port + ". Waiting for clients...");

        while (running) {
            try {
                Socket socket = serverSocket.accept();           // waits for a new client
                new Thread(new ClientHandler(socket)).start();   // one thread per client
            } catch (IOException e) {
                if (running) log("Accept error: " + e.getMessage());
            }
        }
    }

    /** Stops the server and disconnects everyone. */
    public void stop() {
        running = false;
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (IOException ignored) { }
        for (ClientHandler h : clients.values()) h.close();
    }

    /** True once the server socket is open and accepting clients. */
    public boolean isRunning() {
        return running && serverSocket != null && !serverSocket.isClosed();
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    private static String time() {
        return new SimpleDateFormat("HH:mm").format(new Date());
    }

    private static void log(String s) {
        System.out.println("[" + new SimpleDateFormat("HH:mm:ss").format(new Date()) + "] " + s);
    }

    /** Sends a chat line to every connected user. */
    private void broadcast(String text) {
        for (ClientHandler h : clients.values()) h.send("MSG|" + text);
    }

    /** Sends the updated user list to everyone. */
    private void broadcastUsers() {
        String list = String.join(",", clients.keySet());
        for (ClientHandler h : clients.values()) h.send("USERS|" + list);
    }

    // ---------------------------------------------------------------------
    // One ClientHandler (and one thread) per connected client
    // ---------------------------------------------------------------------
    private class ClientHandler implements Runnable {
        private final Socket socket;
        private BufferedReader in;
        private PrintWriter out;
        private String username;

        ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try {
                in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

                if (!login()) return;   // client left before choosing a valid name

                log(username + " joined (" + clients.size() + " online)");
                broadcast("[" + time() + "] * " + username + " joined the chat");
                broadcastUsers();

                // Main loop: read messages until the client quits or disconnects
                String line;
                while ((line = in.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) continue;
                    if (line.equalsIgnoreCase("/quit")) break;
                    if (line.startsWith("/pm ")) privateMessage(line);
                    else broadcast("[" + time() + "] " + username + ": " + line);
                }
            } catch (IOException e) {
                // client disconnected abruptly - cleaned up in finally
            } finally {
                disconnect();
            }
        }

        /** Asks for a username until a valid, unused one is given. */
        private boolean login() throws IOException {
            out.println("NAME?");
            String name;
            while ((name = in.readLine()) != null) {
                name = name.trim();
                if (!name.matches("[A-Za-z0-9_]{2,15}")) {
                    out.println("INVALID");
                } else if (clients.putIfAbsent(name, this) != null) {
                    out.println("TAKEN");                // someone already uses this name
                } else {
                    username = name;
                    out.println("OK");
                    return true;
                }
            }
            return false;
        }

        /** Handles "/pm <user> <text>". */
        private void privateMessage(String line) {
            String[] parts = line.split("\\s+", 3);
            if (parts.length < 3) {
                send("MSG|Usage: /pm <user> <message>");
                return;
            }
            ClientHandler target = clients.get(parts[1]);
            if (target == null) {
                send("MSG|User '" + parts[1] + "' is not online");
                return;
            }
            String t = time();
            target.send("MSG|[" + t + "] (private) " + username + ": " + parts[2]);
            if (target != this) send("MSG|[" + t + "] (private to " + parts[1] + "): " + parts[2]);
        }

        void send(String message) {
            if (out != null) out.println(message);
        }

        void close() {
            try { socket.close(); } catch (IOException ignored) { }
        }

        /** Cleans up after a client leaves. */
        private void disconnect() {
            if (username != null && clients.remove(username, this)) {
                log(username + " left (" + clients.size() + " online)");
                broadcast("[" + time() + "] * " + username + " left the chat");
                broadcastUsers();
            }
            close();
        }
    }

    // ---------------------------------------------------------------------
    // Run:  java -cp out com.codtech.chat.ChatServer [port]
    // ---------------------------------------------------------------------
    public static void main(String[] args) throws IOException {
        int port = DEFAULT_PORT;
        if (args.length > 0) port = Integer.parseInt(args[0]);
        new ChatServer(port).start();
    }
}
