import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * UDP Chat Server with Swing GUI.
 * Protocol (plain text datagrams):
 *   client -> server : JOIN:name | MSG:name:text | LEAVE:name
 *   server -> client : MSG:name:text | SYS:text | USERS:count | INFO:text
 */
public class UDPChatServer extends JFrame {
    private static final int PORT = 9876;
    private static final int BUF_SIZE = 1024;

    // Colors
    private static final Color PRIMARY = new Color(37, 99, 235);
    private static final Color BG = new Color(243, 244, 246);
    private static final Color GREEN = new Color(22, 163, 74);
    private static final Color RED = new Color(220, 38, 38);

    private static class ClientInfo {
        final String name; final InetAddress address; final int port;
        ClientInfo(String n, InetAddress a, int p) { name = n; address = a; port = p; }
        String key() { return address.getHostAddress() + ":" + port; }
    }

    private final Map<String, ClientInfo> clients = new ConcurrentHashMap<>();
    private final DefaultListModel<String> clientModel = new DefaultListModel<>();
    private final JTextArea logArea = new JTextArea();
    private final JButton startBtn = new JButton("Start Server");
    private final JButton stopBtn = new JButton("Stop Server");
    private final JLabel statusLabel = new JLabel("● Stopped");
    private final JLabel countLabel = new JLabel("Clients (0)");
    private DatagramSocket socket;
    private volatile boolean running = false;

    public UDPChatServer() {
        super("UDP Chat Server");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(720, 460);
        setLayout(new BorderLayout());
        getContentPane().setBackground(BG);

        // ---- Header ----
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(PRIMARY);
        header.setBorder(new EmptyBorder(12, 16, 12, 16));
        JLabel title = new JLabel("UDP Chat Server");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 18));
        statusLabel.setForeground(Color.WHITE);
        statusLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        styleButton(startBtn, GREEN);
        styleButton(stopBtn, RED);
        stopBtn.setEnabled(false);
        buttons.add(statusLabel); buttons.add(startBtn); buttons.add(stopBtn);
        header.add(title, BorderLayout.WEST);
        header.add(buttons, BorderLayout.EAST);

        // ---- Client list ----
        JList<String> clientList = new JList<>(clientModel);
        clientList.setFont(new Font("SansSerif", Font.PLAIN, 13));
        clientList.setFixedCellHeight(28);
        JPanel listPanel = new JPanel(new BorderLayout());
        listPanel.setBackground(Color.WHITE);
        countLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        countLabel.setBorder(new EmptyBorder(10, 12, 10, 12));
        listPanel.add(countLabel, BorderLayout.NORTH);
        listPanel.add(new JScrollPane(clientList), BorderLayout.CENTER);
        listPanel.setPreferredSize(new Dimension(260, 0));
        listPanel.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, new Color(209, 213, 219)));

        // ---- Log ----
        logArea.setEditable(false);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        logArea.setMargin(new Insets(8, 8, 8, 8));
        JPanel logPanel = new JPanel(new BorderLayout());
        JLabel logTitle = new JLabel("Server log");
        logTitle.setFont(new Font("SansSerif", Font.BOLD, 13));
        logTitle.setBorder(new EmptyBorder(10, 12, 10, 12));
        logPanel.setBackground(Color.WHITE);
        logPanel.add(logTitle, BorderLayout.NORTH);
        logPanel.add(new JScrollPane(logArea), BorderLayout.CENTER);

        add(header, BorderLayout.NORTH);
        add(listPanel, BorderLayout.WEST);
        add(logPanel, BorderLayout.CENTER);

        startBtn.addActionListener(e -> startServer());
        stopBtn.addActionListener(e -> stopServer());
        setLocationRelativeTo(null);
    }

    private void styleButton(JButton b, Color c) {
        b.setBackground(c);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setOpaque(true);
        b.setBorderPainted(false);
        b.setFont(new Font("SansSerif", Font.BOLD, 12));
        b.setBorder(new EmptyBorder(7, 14, 7, 14));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private void startServer() {
        try {
            socket = new DatagramSocket(PORT);
        } catch (SocketException ex) {
            log("Cannot start server: " + ex.getMessage());
            return;
        }
        running = true;
        startBtn.setEnabled(false); stopBtn.setEnabled(true);
        statusLabel.setText("● Running on port " + PORT);
        log("Server listening on UDP port " + PORT);
        Thread t = new Thread(this::receiveLoop, "receiver");
        t.setDaemon(true);
        t.start();
    }

    private void stopServer() {
        running = false;
        if (socket != null) socket.close();
        clients.clear();
        refreshClientList();
        startBtn.setEnabled(true); stopBtn.setEnabled(false);
        statusLabel.setText("● Stopped");
        log("Server stopped.");
    }

    private void receiveLoop() {
        byte[] buf = new byte[BUF_SIZE];
        while (running) {
            try {
                DatagramPacket packet = new DatagramPacket(buf, buf.length);
                socket.receive(packet);
                String msg = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8);
                handle(msg, packet.getAddress(), packet.getPort());
            } catch (java.io.IOException e) {
                if (running) log("Receive error: " + e.getMessage());
            }
        }
    }

    private void handle(String msg, InetAddress addr, int port) {
        String[] parts = msg.split(":", 3);
        String type = parts[0];
        String key = addr.getHostAddress() + ":" + port;

        switch (type) {
            case "JOIN": {
                String name = parts.length > 1 ? parts[1] : "Unknown";
                clients.put(key, new ClientInfo(name, addr, port));
                log(name + " joined from " + key);
                refreshClientList();
                broadcast("SYS:" + name + " joined the chat");
                broadcast("USERS:" + clients.size());
                break;
            }
            case "MSG": {
                if (parts.length < 3) return;
                if (clients.size() < 2) {
                    send("INFO:No other clients connected. Message not sent.", addr, port);
                    return;
                }
                log(parts[1] + ": " + parts[2]);
                broadcast("MSG:" + parts[1] + ":" + parts[2]);
                break;
            }
            case "LEAVE": {
                ClientInfo c = clients.remove(key);
                if (c != null) {
                    log(c.name + " left (" + key + ")");
                    refreshClientList();
                    broadcast("SYS:" + c.name + " left the chat");
                    broadcast("USERS:" + clients.size());
                }
                break;
            }
            default:
                log("Unknown datagram from " + key + ": " + msg);
        }
    }

    private void broadcast(String text) {
        for (ClientInfo c : clients.values()) send(text, c.address, c.port);
    }

    private void send(String text, InetAddress addr, int port) {
        try {
            byte[] data = text.getBytes(StandardCharsets.UTF_8);
            socket.send(new DatagramPacket(data, data.length, addr, port));
        } catch (java.io.IOException e) {
            log("Send error: " + e.getMessage());
        }
    }

    private void refreshClientList() {
        SwingUtilities.invokeLater(() -> {
            clientModel.clear();
            for (ClientInfo c : clients.values())
                clientModel.addElement("  " + c.name + "  -  " + c.key());
            countLabel.setText("Clients (" + clients.size() + ")");
        });
    }

    private void log(String s) {
        String time = new SimpleDateFormat("HH:mm:ss").format(new Date());
        SwingUtilities.invokeLater(() -> logArea.append("[" + time + "] " + s + "\n"));
    }

    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
        SwingUtilities.invokeLater(() -> new UDPChatServer().setVisible(true));
    }
}