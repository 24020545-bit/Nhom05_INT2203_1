package ui.screen;

import ui.GameFrame;
import utils.KeyBindings;
import utils.KeyBindings.Action;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;

public class KeyBindScreen extends JPanel {
    private static final int BASE_W = 1024;
    private static final int BASE_H = 576;

    private final KeyBindings bindings;
    private final JButton[][] keyButtons = new JButton[2][Action.values().length];

    private Image backgroundImage;
    private final JPanel keyGrid;
    private final GridLayout keyGridLayout;
    private final JPanel footerPanel;
    private final JButton resetBtn;
    private final JButton backBtn;

    public KeyBindScreen(GameFrame frame) {
        this.bindings = frame.getKeyBindings();
        setLayout(null);
        setBackground(Color.DARK_GRAY);

        loadBackgroundImage("/Screen/KeyBindScreen.png", "resources/Screen/KeyBindScreen.png");

        keyGridLayout = new GridLayout(Action.values().length, 2, 42, 11);
        keyGrid = new JPanel(keyGridLayout);
        keyGrid.setOpaque(false);

        for (Action action : Action.values()) {
            for (int player = 1; player <= 2; player++) {
                int selectedPlayer = player;
                JButton btn = createKeyButton();
                btn.addActionListener(e -> captureKey(selectedPlayer, action));
                keyButtons[player - 1][action.ordinal()] = btn;
            }
        }

        for (int row = 0; row < Action.values().length; row++) {
            keyGrid.add(keyButtons[0][row]);
            keyGrid.add(keyButtons[1][row]);
        }
        add(keyGrid);

        footerPanel = new JPanel(null);
        footerPanel.setOpaque(false);

        resetBtn = createTransparentButton();
        resetBtn.addActionListener(e -> {
            bindings.reset();
            updateButtons();
            saveBindings();
        });

        backBtn = createTransparentButton();
        backBtn.addActionListener(e -> frame.showScreen("HOME"));

        footerPanel.add(resetBtn);
        footerPanel.add(backBtn);
        add(footerPanel);

        updateButtons();
        layoutByImage();

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                layoutByImage();
                repaint();
            }
        });
    }

    private void layoutByImage() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        double sx = (double) w / BASE_W;
        double sy = (double) h / BASE_H;

        int gridX = (int) Math.round(381 * sx);
        int gridY = (int) Math.round(182 * sy);
        int gridW = (int) Math.round(483 * sx);
        int gridH = (int) Math.round(271 * sy);
        keyGrid.setBounds(gridX, gridY, gridW, gridH);

        keyGridLayout.setHgap((int) Math.round(26 * sx));
        keyGridLayout.setVgap((int) Math.round(4 * sy));

        float keyFontSize = Math.max(12f, (float) (20 * Math.min(sx, sy)));
        Font keyFont = new Font("SansSerif", Font.BOLD, Math.round(keyFontSize));
        for (int p = 0; p < 2; p++) {
            for (int a = 0; a < Action.values().length; a++) {
                keyButtons[p][a].setFont(keyFont);
            }
        }

        footerPanel.setBounds(0, 0, w, h);
        int btnW_r = (int) Math.round(252 * sx);
        int btnW_b = (int) Math.round(202 * sx);
        int btnH = (int) Math.round(60 * sy);
        int btnY = (int) Math.round(490 * sy);

        resetBtn.setBounds((int) Math.round(282 * sx), btnY, btnW_r, btnH);
        backBtn.setBounds((int) Math.round(552 * sx), btnY, btnW_b, btnH);

        revalidate();
    }

    private JButton createKeyButton() {
        JButton btn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                String text = getText();
                int tx = (getWidth() - fm.stringWidth(text)) / 2;
                int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();

                g2.setColor(Color.BLACK);
                g2.drawString(text, tx, ty);
                g2.dispose();
            }
        };
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private JButton createTransparentButton() {
        JButton btn = new JButton();
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private void captureKey(int player, Action action) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Đổi phím", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JLabel message = new JLabel("Nhấn phím mới cho P" + player
                + " – " + label(action) + " (Esc để hủy)");
        message.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        dialog.add(message);
        dialog.pack();
        dialog.setLocationRelativeTo(this);

        KeyboardFocusManager keyboard = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        KeyEventDispatcher capture = event -> {
            if (keyboard.getActiveWindow() != dialog) return false;
            if (event.getID() != KeyEvent.KEY_PRESSED) return true;//neu kp la su kien an phim

            int key = event.getKeyCode();//
            if (key == KeyEvent.VK_ESCAPE) {
                dialog.dispose();
            } else if (bindings.setKey(player, action, key)) {
                dialog.dispose();
                updateButtons();
                SwingUtilities.invokeLater(this::saveBindings);
            } else {
                message.setText("Phím đã được dùng hoặc không hợp lệ. Hãy thử phím khác.");
                dialog.pack();
            }
            return true;
        };

        keyboard.addKeyEventDispatcher(capture);
        try {
            dialog.setVisible(true);
        } finally {
            keyboard.removeKeyEventDispatcher(capture);
        }
    }

    private void updateButtons() {
        for (int player = 1; player <= keyButtons.length; player++) {
            for (Action action : Action.values()) {
                int key = bindings.getKey(player, action);
                keyButtons[player - 1][action.ordinal()].setText(formatKeyText(key));
            }
        }
    }

    private String formatKeyText(int keyCode) {
        return switch (keyCode) {
            case KeyEvent.VK_UP -> "Up";
            case KeyEvent.VK_DOWN -> "Down";
            case KeyEvent.VK_LEFT -> "Left";
            case KeyEvent.VK_RIGHT -> "Right";
            case KeyEvent.VK_SPACE -> "Space";
            case KeyEvent.VK_ENTER -> "Enter";
            default -> KeyEvent.getKeyText(keyCode);
        };
    }

    private void saveBindings() {
        try {
            bindings.save();
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this,
                    "Phím đã đổi cho phiên này nhưng không lưu được vào tệp.",
                    "Cấu hình phím", JOptionPane.WARNING_MESSAGE);
        }
    }

    private String label(Action action) {
        return switch (action) {
            case UP -> "Lên";
            case DOWN -> "Xuống";
            case LEFT -> "Trái";
            case RIGHT -> "Phải";
            case BOMB -> "Đặt bom";
        };
    }

    private void loadBackgroundImage(String resourcePath, String filePath) {
        try {
            InputStream is = getClass().getResourceAsStream(resourcePath);
            if (is != null) {
                backgroundImage = ImageIO.read(is);
                return;
            }
            File file = new File(filePath);
            if (file.exists()) {
                backgroundImage = ImageIO.read(file);
                return;
            }
            System.err.println("Không tìm thấy ảnh nền tại: " + resourcePath + " hoặc " + file.getAbsolutePath());
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (backgroundImage != null) {
            g.drawImage(backgroundImage, 0, 0, getWidth(), getHeight(), this);
        }
    }
}