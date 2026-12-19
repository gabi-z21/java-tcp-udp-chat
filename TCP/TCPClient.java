import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** Console chat client. Usage: java TCPClient [host] [port] */
public class TCPClient {

    public static void main(String[] args) {

        String host = args.length > 0 ? args[0] : "localhost";
        int port = 5000;
        if (args.length > 1) {
            try {
                port = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                System.out.println("Invalid port, using 5000");
            }
        }

        try (Socket socket = new Socket()) {

            socket.connect(new InetSocketAddress(host, port), 5000);
            System.out.println("Connected to TCP Server!");

            BufferedReader input = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter output = new PrintWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            BufferedReader keyboard = new BufferedReader(
                    new InputStreamReader(System.in));

            // Send username and wait for the server's verdict
            System.out.print("Enter your username: ");
            String username = keyboard.readLine();
            if (username == null) return;
            output.println(username);

            String response = input.readLine();
            if (response == null) {
                System.out.println("Server closed the connection.");
                return;
            }
            if (response.startsWith("ERROR:")) {
                System.out.println(response.substring(6));
                return;
            }

            // Receive messages in a separate thread
            Thread receiver = new Thread(() -> {
                try {
                    String message;
                    while ((message = input.readLine()) != null) {
                        System.out.println(message);
                    }
                } catch (IOException e) {
                    // fall through
                }
                // Server is gone: stop instead of waiting for keyboard input
                System.out.println("Disconnected from server.");
                System.exit(0);
            });
            receiver.setDaemon(true);
            receiver.start();

            System.out.println("You can now send messages.");
            System.out.println("Type /exit to disconnect.");

            String message;
            while ((message = keyboard.readLine()) != null) {
                if (message.equalsIgnoreCase("/exit")) {
                    break;
                }
                output.println(message);
            }

            System.out.println("Disconnected from server.");

        } catch (IOException e) {
            System.out.println("Connection Error: " + e.getMessage());
        }
    }
}