import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class TCPServerGUI extends JFrame implements ServerListener {

    private static final int PORT = 5000;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final JTextArea logArea = new JTextArea();
    private final DefaultListModel<String> clientListModel = new DefaultListModel<>();
    private final JLabel clientsLabel = new JLabel("Connected Clients (0)");
    private final JLabel statusLabel = new JLabel();
    private final ChatServer server;

    public TCPServerGUI() {

        setTitle("TCP Chat Server Dashboard");
        setSize(760, 480);
        setMinimumSize(new Dimension(560, 320));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        // Header with server status
        add(UITheme.header("TCP Chat Server", statusLabel), BorderLayout.NORTH);
        UITheme.setStatus(statusLabel, "\u25CF Starting...", UITheme.STATUS_WAIT);

        // Server activity log
        logArea.setEditable(false);
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);
        logArea.setFont(UITheme.MONO);
        logArea.setBackground(Color.WHITE);
        logArea.setForeground(UITheme.TEXT);
        logArea.setBorder(new EmptyBorder(6, 8, 6, 8));
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(null);

        JPanel logPanel = new JPanel(new BorderLayout());
        logPanel.setBackground(UITheme.BACKGROUND);
        logPanel.setBorder(new EmptyBorder(10, 12, 12, 6));
        logPanel.add(sectionLabel(new JLabel("Server Activity")), BorderLayout.NORTH);
        logPanel.add(logScroll, BorderLayout.CENTER);

        // Connected clients list (name - IP)
        JList<String> clientList = new JList<>(clientListModel);
        clientList.setFont(UITheme.BASE);
        clientList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean isSelected, boolean cellHasFocus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(
                        list, value, index, isSelected, cellHasFocus);
                label.setBorder(new EmptyBorder(5, 8, 5, 8));
                return label;
            }
        });
        JScrollPane clientScroll = new JScrollPane(clientList);
        clientScroll.setBorder(null);

        JPanel clientPanel = new JPanel(new BorderLayout());
        clientPanel.setBackground(UITheme.BACKGROUND);
        clientPanel.setBorder(new EmptyBorder(10, 6, 12, 12));
        clientPanel.setPreferredSize(new Dimension(250, 0));
        clientPanel.add(sectionLabel(clientsLabel), BorderLayout.NORTH);
        clientPanel.add(clientScroll, BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout());
        body.setBackground(UITheme.BACKGROUND);
        body.add(logPanel, BorderLayout.CENTER);
        body.add(clientPanel, BorderLayout.EAST);
        add(body, BorderLayout.CENTER);

        // Close the server socket and all client connections on exit
        server = new ChatServer(PORT, this);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                server.stop();
            }
        });

        setVisible(true);
        server.start();
        UITheme.setStatus(statusLabel, "\u25CF Running on port " + PORT, UITheme.STATUS_OK);
    }

    private static JLabel sectionLabel(JLabel label) {
        label.setFont(UITheme.BOLD);
        label.setForeground(UITheme.PRIMARY_DK);
        label.setBorder(new EmptyBorder(0, 0, 6, 0));
        return label;
    }

    // ---- ServerListener (called from background threads, so use invokeLater) ----

    @Override
    public void onLog(String message) {
        String line = "[" + LocalTime.now().format(TIME) + "] " + message + "\n";
        SwingUtilities.invokeLater(() -> {
            logArea.append(line);
            logArea.setCaretPosition(logArea.getDocument().getLength());
            if (message.startsWith("Server Error")) {
                UITheme.setStatus(statusLabel, "\u25CF Stopped", UITheme.STATUS_BAD);
            }
        });
    }

    @Override
    public void onClientJoined(String username, String ip) {
        SwingUtilities.invokeLater(() -> {
            clientListModel.addElement(username + " - " + ip);
            updateCount();
        });
    }

    @Override
    public void onClientLeft(String username, String ip) {
        SwingUtilities.invokeLater(() -> {
            clientListModel.removeElement(username + " - " + ip);
            updateCount();
        });
    }

    private void updateCount() {
        clientsLabel.setText("Connected Clients (" + clientListModel.size() + ")");
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            UITheme.install();
            new TCPServerGUI();
        });
    }
}
