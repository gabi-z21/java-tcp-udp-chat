/**
 * Lets the server core (ChatServer / ClientHandler) report events
 * without knowing whether the front end is a console or a Swing GUI.
 */
public interface ServerListener {
    void onLog(String message);
    void onClientJoined(String username, String ip);
    void onClientLeft(String username, String ip);
} 
