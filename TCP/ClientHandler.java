import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Handles one connected client on its own thread.
 *
 * Protocol (one line per message):
 *   client -> server : username (first line), then plain chat text, one message per line
 *   server -> client : "OK" or "ERROR:reason" (reply to the username), then
 *                        MSG:sender:text   a chat message
 *                        SYS:text          a join/leave notice
 *                        INFO:text         a notice for this client only
 *                        USERS:n           number of clients online
 */
public class ClientHandler implements Runnable {

    private static final CopyOnWriteArrayList<ClientHandler> clients = new CopyOnWriteArrayList<>();
    private static final Object JOIN_LOCK = new Object();
    private static final int MAX_USERNAME_LENGTH = 20;
    private static final int MAX_MESSAGE_LENGTH = 1000;

    private final Socket socket;
    private final ServerListener listener;
    private final String clientIP;

    private BufferedReader input;
    private PrintWriter output;
    private String username;

    public ClientHandler(Socket socket, ServerListener listener) {
        this.socket = socket;
        this.listener = listener;
        this.clientIP = socket.getInetAddress().getHostAddress();
    }

    @Override
    public void run() {
        boolean joined = false;

        try {
            input = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            output = new PrintWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            // 1. Receive and validate the username
            String name = input.readLine();
            if (name == null) {
                return;
            }
            name = name.trim();

            if (name.isEmpty()) {
                send("ERROR:Username cannot be empty.");
                return;
            }
            if (name.contains(":")) {
                send("ERROR:Username cannot contain ':'.");
                return;
            }
            if (name.length() > MAX_USERNAME_LENGTH) {
                send("ERROR:Username must be at most " + MAX_USERNAME_LENGTH + " characters.");
                return;
            }

            synchronized (JOIN_LOCK) {
                if (isUsernameTaken(name)) {
                    send("ERROR:Username '" + name + "' is already in use.");
                    return;
                }
                username = name;
                send("OK");
                clients.add(this);
                joined = true;
            }

            // 2. Announce the new client
            listener.onLog(username + " connected from " + clientIP);
            listener.onClientJoined(username, clientIP);
            broadcast("SYS:" + username + " joined the chat!");
            broadcastUserCount();

            // 3. Receive messages until the client disconnects
            String message;
            while ((message = input.readLine()) != null) {
                message = message.trim();
                if (message.isEmpty()) {
                    continue;
                }
                if (message.length() > MAX_MESSAGE_LENGTH) {
                    message = message.substring(0, MAX_MESSAGE_LENGTH);
                }

                // Requirement: a client can only send if other clients are connected
                if (clients.size() < 2) {
                    send("INFO:No other clients are connected. Your message was not sent.");
                    listener.onLog(username + " tried to send a message but is alone (not delivered).");
                    continue;
                }

                listener.onLog(username + ": " + message);
                broadcast("MSG:" + username + ":" + message);
            }

        } catch (IOException e) {
            // Connection dropped; cleanup happens in finally
        } finally {
            if (joined) {
                clients.remove(this);
                listener.onClientLeft(username, clientIP);
                listener.onLog(username + " disconnected.");
                broadcast("SYS:" + username + " left the chat!");
                broadcastUserCount();
            }
            closeQuietly();
        }
    }

    private static boolean isUsernameTaken(String name) {
        for (ClientHandler c : clients) {
            if (c.username != null && c.username.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    // Send to this client; if the write fails, drop the connection
    private synchronized void send(String message) {
        if (output == null) return;
        output.println(message);
        if (output.checkError()) {
            closeQuietly();
        }
    }

    private void closeQuietly() {
        try {
            socket.close();
        } catch (IOException ignored) { }
    }

    private static void broadcast(String message) {
        for (ClientHandler client : clients) {
            client.send(message);
        }
    }

    private static void broadcastUserCount() {
        broadcast("USERS:" + clients.size());
    }

    /** Used when the server shuts down. */
    public static void closeAll() {
        for (ClientHandler client : clients) {
            client.closeQuietly();
        }
    }
}