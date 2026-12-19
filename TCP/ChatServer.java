
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
 
/** Accepts TCP connections and hands each one to a ClientHandler. Shared by console and GUI servers. */
public class ChatServer {
 
    private final int port;
    private final ServerListener listener;
    private final ExecutorService pool = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r);
        t.setDaemon(true);
        return t;
    });
 
    private volatile ServerSocket serverSocket;
    private volatile boolean running;
 
    public ChatServer(int port, ServerListener listener) {
        this.port = port;
        this.listener = listener;
    }
 
    public void start() {
        running = true;
        new Thread(this::acceptLoop, "accept-thread").start();
    }
 
    private void acceptLoop() {
        try (ServerSocket ss = new ServerSocket(port)) {
            serverSocket = ss;
            listener.onLog("TCP Server Started!");
            listener.onLog("Waiting for clients...");
            listener.onLog("Port: " + port);
 
            while (running) {
                Socket clientSocket = ss.accept();
                listener.onLog("New connection from: "
                        + clientSocket.getInetAddress().getHostAddress());
                pool.execute(new ClientHandler(clientSocket, listener));
            }
        } catch (IOException e) {
            if (running) {
                listener.onLog("Server Error: " + e.getMessage());
            }
        }
    }
 
    public void stop() {
        running = false;
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (IOException ignored) { }
        ClientHandler.closeAll();
        pool.shutdownNow();
    }
}
 