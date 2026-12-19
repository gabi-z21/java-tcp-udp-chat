import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;
import java.awt.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;

/** TCP Chat Client with Swing GUI (chat-bubble style messages). */
public class TCPClientGUI extends JFrame {

    private static final Color PRIMARY = new Color(37, 99, 235);
    private static final Color BG = new Color(243, 244, 246);
    private static final Color GREEN = new Color(22, 163, 74);
    private static final Color RED = new Color(220, 38, 38);

    private final JTextField nameField = new JTextField("User", 8);
    private final JTextField hostField = new JTextField("localhost", 10);
    private final JTextField portField = new JTextField("5000", 5);
    private final JButton connectBtn = new JButton("Connect");
    private final JButton disconnectBtn = new JButton("Disconnect");
    private final JLabel statusLabel = new JLabel("● Disconnected");
    private final JTextPane chatPane = new JTextPane();
    private final JTextField inputField = new JTextField();
    private final JButton sendBtn = new JButton("Send");

    private Socket socket;
    private BufferedReader input;
    private PrintWriter output;
    private volatile String name;
    private volatile boolean connected = false;

    public TCPClientGUI() {
        super("TCP Chat Client");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(560, 540);
        setLayout(new BorderLayout());
        getContentPane().setBackground(BG);

        // ---- Header: connection settings ----
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(PRIMARY);
        header.setBorder(new EmptyBorder(10, 12, 10, 12));

        JPanel fields = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        fields.setOpaque(false);
        fields.add(whiteLabel("Name")); fields.add(nameField);
        fields.add(whiteLabel("Server")); fields.add(hostField);
        fields.add(whiteLabel("Port")); fields.add(portField);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        actions.setOpaque(false);
        styleButton(connectBtn, GREEN);
        styleButton(disconnectBtn, RED);
        statusLabel.setForeground(Color.WHITE);
        statusLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        actions.add(connectBtn); actions.add(disconnectBtn); actions.add(statusLabel);

        JPanel headerInner = new JPanel(new GridLayout(2, 1));
        headerInner.setOpaque(false);
        headerInner.add(fields); headerInner.add(actions);
        header.add(headerInner, BorderLayout.CENTER);

        // ---- Chat area ----
        chatPane.setEditable(false);
        chatPane.setMargin(new Insets(10, 12, 10, 12));
        chatPane.setFont(new Font("SansSerif", Font.PLAIN, 14));
        JScrollPane scroll = new JScrollPane(chatPane);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        // ---- Input bar ----
        JPanel bottom = new JPanel(new BorderLayout(8, 0));
        bottom.setBackground(BG);
        bottom.setBorder(new EmptyBorder(10, 12, 10, 12));
        inputField.setFont(new Font("SansSerif", Font.PLAIN, 14));
        inputField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(209, 213, 219)),
                new EmptyBorder(6, 8, 6, 8)));
        styleButton(sendBtn, PRIMARY);
        bottom.add(inputField, BorderLayout.CENTER);
        bottom.add(sendBtn, BorderLayout.EAST);

        add(header, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        setConnectedState(false);
        connectBtn.addActionListener(e -> connect());
        disconnectBtn.addActionListener(e -> disconnect());
        sendBtn.addActionListener(e -> sendMessage());
        inputField.addActionListener(e -> sendMessage());
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent e) {
                disconnect();
                dispose();
                System.exit(0);
            }
        });
        setLocationRelativeTo(null);
    }

    private JLabel whiteLabel(String t) {
        JLabel l = new JLabel(t);
        l.setForeground(Color.WHITE);
        l.setFont(new Font("SansSerif", Font.BOLD, 12));
        return l;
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

    // ---------- Networking ----------
    private void connect() {
        String user = nameField.getText().trim();
        if (user.isEmpty() || user.contains(":")) {
            addSystem("Please enter a name without ':'");
            return;
        }
        String host = hostField.getText().trim();
        if (host.isEmpty()) {
            addSystem("Please enter the server address.");
            return;
        }
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException ex) {
            addSystem("Port must be a number.");
            return;
        }

        // Connect in the background so the window never freezes
        connectBtn.setEnabled(false);
        statusLabel.setText("● Connecting...");
        new Thread(() -> doConnect(user, host, port), "connect-thread").start();
    }

    private void doConnect(String user, String host, int port) {
        try {
            Socket s = new Socket();
            s.connect(new InetSocketAddress(host, port), 5000);

            BufferedReader in = new BufferedReader(
                    new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(
                    new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);

            // Send the username and wait for the server's verdict
            out.println(user);
            String response = in.readLine();
            if (response == null) {
                s.close();
                failConnect("Server closed the connection.");
                return;
            }
            if (response.startsWith("ERROR:")) {
                s.close();
                failConnect(response.substring(6));
                return;
            }

            socket = s;
            input = in;
            output = out;
            name = user;
            connected = true;
            setConnectedState(true);
            addSystem("Connected to " + host + ":" + port);

            receiveLoop();

        } catch (IOException ex) {
            failConnect("Connection failed: " + ex.getMessage());
        }
    }

    private void failConnect(String message) {
        addSystem(message);
        setConnectedState(false);
    }

    private void disconnect() {
        if (!connected) return;
        connected = false;
        closeSocket();
        setConnectedState(false);
        addSystem("Disconnected.");
    }

    private void closeSocket() {
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) { }
    }

    private void sendMessage() {
        String text = inputField.getText().trim();
        if (!connected || text.isEmpty()) return;
        output.println(text);
        if (output.checkError()) {
            addSystem("Send error: connection lost.");
            return;
        }
        inputField.setText("");
    }

    private void receiveLoop() {
        try {
            String line;
            while (connected && (line = input.readLine()) != null) {
                handleServerLine(line);
            }
        } catch (IOException e) {
            // connection lost
        }

        // Ended without the user pressing Disconnect: the server went away
        if (connected) {
            connected = false;
            closeSocket();
            addSystem("Disconnected from server.");
            setConnectedState(false);
        }
    }

    private void handleServerLine(String line) {
        String[] parts = line.split(":", 3);
        switch (parts[0]) {
            case "MSG":
                if (parts.length == 3) {
                    addChat(parts[1], parts[2], parts[1].equals(name));
                }
                break;
            case "SYS":
                addSystem(line.substring(4));
                break;
            case "INFO":
                addSystem("⚠ " + line.substring(5));
                break;
            case "USERS":
                int n = Integer.parseInt(parts[1]);
                SwingUtilities.invokeLater(() -> {
                    boolean canSend = n >= 2;
                    sendBtn.setEnabled(canSend);
                    inputField.setEnabled(canSend);
                    inputField.setToolTipText(canSend ? null : "Waiting for another client...");
                    setTitle("TCP Chat - " + name + " (" + n + " online)");
                    statusLabel.setText("● Connected (" + n + " online)");
                });
                break;
        }
    }

    private void setConnectedState(boolean on) {
        SwingUtilities.invokeLater(() -> {
            connectBtn.setEnabled(!on);
            disconnectBtn.setEnabled(on);
            nameField.setEnabled(!on); hostField.setEnabled(!on); portField.setEnabled(!on);
            sendBtn.setEnabled(false);
            inputField.setEnabled(false);
            statusLabel.setText(on ? "● Connected" : "● Disconnected");
            if (!on) setTitle("TCP Chat Client");
        });
    }

    // ---------- Chat display ----------
    private void addChat(String sender, String text, boolean mine) {
        SwingUtilities.invokeLater(() -> {
            String time = new SimpleDateFormat("HH:mm").format(new Date());
            StyledDocument doc = chatPane.getStyledDocument();
            try {
                SimpleAttributeSet align = new SimpleAttributeSet();
                StyleConstants.setAlignment(align, mine ? StyleConstants.ALIGN_RIGHT : StyleConstants.ALIGN_LEFT);
                int start = doc.getLength();

                SimpleAttributeSet who = new SimpleAttributeSet();
                StyleConstants.setBold(who, true);
                StyleConstants.setFontSize(who, 12);
                StyleConstants.setForeground(who, mine ? PRIMARY : new Color(75, 85, 99));
                doc.insertString(doc.getLength(), (mine ? "You" : sender) + "  " + time + "\n", who);

                SimpleAttributeSet body = new SimpleAttributeSet();
                StyleConstants.setFontSize(body, 14);
                StyleConstants.setForeground(body, new Color(17, 24, 39));
                if (mine) StyleConstants.setBackground(body, new Color(219, 234, 254));
                else StyleConstants.setBackground(body, new Color(229, 231, 235));
                doc.insertString(doc.getLength(), " " + text + " \n\n", body);

                doc.setParagraphAttributes(start, doc.getLength() - start, align, false);
                chatPane.setCaretPosition(doc.getLength());
            } catch (BadLocationException ignored) {}
        });
    }

    private void addSystem(String text) {
        SwingUtilities.invokeLater(() -> {
            StyledDocument doc = chatPane.getStyledDocument();
            try {
                SimpleAttributeSet center = new SimpleAttributeSet();
                StyleConstants.setAlignment(center, StyleConstants.ALIGN_CENTER);
                SimpleAttributeSet st = new SimpleAttributeSet();
                StyleConstants.setItalic(st, true);
                StyleConstants.setFontSize(st, 12);
                StyleConstants.setForeground(st, new Color(107, 114, 128));
                int start = doc.getLength();
                doc.insertString(doc.getLength(), text + "\n\n", st);
                doc.setParagraphAttributes(start, doc.getLength() - start, center, false);
                chatPane.setCaretPosition(doc.getLength());
            } catch (BadLocationException ignored) {}
        });
    }

    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
        SwingUtilities.invokeLater(() -> new TCPClientGUI().setVisible(true));
    }
}