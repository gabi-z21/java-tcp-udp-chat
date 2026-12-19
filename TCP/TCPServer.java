

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
 
/** Console version of the chat server. Usage: java TCPServer [port] */
public class TCPServer {
 
    private static final int DEFAULT_PORT = 5000;
 
    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.out.println("Invalid port, using " + DEFAULT_PORT);
            }
        }
 
        new ChatServer(port, new ConsoleListener()).start();
    }
 
    private static class ConsoleListener implements ServerListener {
        private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
 
        @Override
        public void onLog(String message) {
            System.out.println("[" + LocalTime.now().format(TIME) + "] " + message);
        }
 
        @Override
        public void onClientJoined(String username, String ip) {
            System.out.println("    + Connected client: " + username + " - " + ip);
        }
 
        @Override
        public void onClientLeft(String username, String ip) {
            System.out.println("    - Client removed: " + username + " - " + ip);
        }
    }
}
 