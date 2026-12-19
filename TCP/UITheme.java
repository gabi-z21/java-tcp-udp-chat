import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Shared colors, fonts and small helpers so the client and server windows look consistent. */
public final class UITheme {

    private UITheme() { }

    // Colors
    public static final Color PRIMARY    = new Color(37, 99, 235);
    public static final Color PRIMARY_DK = new Color(30, 64, 175);
    public static final Color BACKGROUND = new Color(245, 247, 250);
    public static final Color TEXT       = new Color(31, 41, 55);
    public static final Color MUTED      = new Color(107, 114, 128);
    public static final Color WARNING    = new Color(194, 65, 12);

    // Status colors (light, so they read well on the blue header)
    public static final Color STATUS_OK   = new Color(187, 247, 208);
    public static final Color STATUS_WAIT = new Color(254, 240, 138);
    public static final Color STATUS_BAD  = new Color(254, 202, 202);

    // Fonts
    public static final Font BASE  = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
    public static final Font BOLD  = BASE.deriveFont(Font.BOLD);
    public static final Font TITLE = BASE.deriveFont(Font.BOLD, 18f);
    public static final Font MONO  = new Font(Font.MONOSPACED, Font.PLAIN, 13);

    /** Use the operating system's look and feel (same as the UDP client). */
    public static void install() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) { }
    }

    /** Blue title bar with the app name on the left and a status label on the right. */
    public static JPanel header(String title, JLabel statusLabel) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(PRIMARY);
        panel.setBorder(new EmptyBorder(10, 14, 10, 14));

        JLabel titleLabel = new JLabel(title);
        titleLabel.setForeground(Color.WHITE);
        titleLabel.setFont(TITLE);

        statusLabel.setFont(BASE);
        statusLabel.setForeground(STATUS_WAIT);

        panel.add(titleLabel, BorderLayout.WEST);
        panel.add(statusLabel, BorderLayout.EAST);
        return panel;
    }

    public static void setStatus(JLabel label, String text, Color color) {
        label.setText(text);
        label.setForeground(color);
    }

    public static void styleButton(JButton button) {
        button.setBackground(PRIMARY);
        button.setForeground(Color.WHITE);
        button.setFont(BOLD);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(8, 20, 8, 20));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }
}