package ui.screen;

import ui.GameFrame;
import utils.KeyBindings;
import utils.KeyBindings.Action;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.io.IOException;

public class KeyBindScreen extends JPanel {
    private final KeyBindings bindings;
    private final JButton[][] keyButtons = new JButton[2][Action.values().length];

    public KeyBindScreen(GameFrame frame) {
        bindings = frame.getKeyBindings();

        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        JLabel title = new JLabel("Thiết lập phím", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        add(title, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(0, 3, 10, 8));
        grid.add(new JLabel("Hành động"));
        grid.add(new JLabel("Người chơi 1", SwingConstants.CENTER));
        grid.add(new JLabel("Người chơi 2", SwingConstants.CENTER));

        // Mỗi hàng là một hành động, mỗi cột chỉnh phím của một người chơi.
        for (Action action : Action.values()) {
            grid.add(new JLabel(label(action)));

            for (int player = 1; player <= keyButtons.length; player++) {
                int selectedPlayer = player;
                JButton button = new JButton();

                keyButtons[player - 1][action.ordinal()] = button;
                button.addActionListener(e -> captureKey(selectedPlayer, action));
                grid.add(button);
            }
        }
        add(grid, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));

        JButton reset = new JButton("Khôi phục mặc định");
        reset.addActionListener(e -> {
            bindings.reset();
            updateButtons();
            saveBindings();
        });

        JButton back = new JButton("Quay lại");
        back.addActionListener(e -> frame.showScreen("HOME"));

        footer.add(reset);
        footer.add(back);
        add(footer, BorderLayout.SOUTH);

        updateButtons();
    }

    // Chỉ thu phím trong thời gian hộp thoại đổi phím đang mở.
    private void captureKey(int player, Action action) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Đổi phím", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JLabel message = new JLabel("Nhấn phím mới cho P" + player
                + " – " + label(action) + " (Esc để hủy)");
        message.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        dialog.add(message);
        dialog.pack();
        dialog.setLocationRelativeTo(this);

        KeyboardFocusManager keyboard = KeyboardFocusManager.getCurrentKeyboardFocusManager();

        KeyEventDispatcher capture = event -> {
            if (keyboard.getActiveWindow() != dialog) return false;
            if (event.getID() != KeyEvent.KEY_PRESSED) return true;

            int key = event.getKeyCode();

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
                keyButtons[player - 1][action.ordinal()].setText(KeyEvent.getKeyText(key));
            }
        }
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
            case REVIVE -> "Hồi sinh đồng đội";
        };
    }
}