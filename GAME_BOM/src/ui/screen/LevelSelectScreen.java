package ui.screen;

import ui.GameFrame;
import utils.SaveManager;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class LevelSelectScreen extends JPanel {
    private static final int TOTAL_LEVELS = 6;
    private static int unlockedLevel = 3; // Ví dụ: đang mở khóa tới cửa ải 3

    private static final int BASE_W = 1024;
    private static final int BASE_H = 576;

    private final GameFrame parentFrame;
    private Image backgroundImage;
    private final JPanel levelGrid;
    private final GridLayout levelGridLayout;
    private final JButton backBtn;

    public LevelSelectScreen(GameFrame frame) {
        this.parentFrame = frame;
        setLayout(null);
        setBackground(Color.DARK_GRAY);

        loadBackgroundImage("/Screen/LevelSelectScreen.png", "resources/Screen/LevelSelectScreen.png");

        // Bảng lưới 2 hàng x 3 cột
        levelGridLayout = new GridLayout(2, 3, 47, 25);
        levelGrid = new JPanel(levelGridLayout);
        levelGrid.setOpaque(false);

        buildLevelButtons();
        add(levelGrid);

        // Nút Quay lại Cài đặt vô hình đè lên nút sẵn có trên ảnh nền
        backBtn = createTransparentBackButton();
        backBtn.addActionListener(e -> frame.showScreen("GAME_SETTING"));
        add(backBtn);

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

        // Tương ứng vùng giữa bên dưới topSpacer (144 + 15 = 159) và hai bên (167, 179)
        int gridX = (int) Math.round(167 * sx);
        int gridY = (int) Math.round(159 * sy);
        int gridW = (int) Math.round((BASE_W - 167 - 179) * sx);
        int gridH = (int) Math.round((BASE_H - 159 - 95 - 13) * sy);
        levelGrid.setBounds(gridX, gridY, gridW, gridH);

        levelGridLayout.setHgap((int) Math.round(47 * sx));
        levelGridLayout.setVgap((int) Math.round(22 * sy));

        // Nút quay lại ở vùng đáy (95px cao, rộng 310px, căn giữa ngang)
        int btnW = (int) Math.round(310 * sx);
        int btnH = (int) Math.round(60 * sy);
        int btnX = (w - btnW) / 2;
        int btnY = (int) Math.round((BASE_H - 95 + 10) * sy);
        backBtn.setBounds(btnX, btnY, btnW, btnH);

        revalidate();
    }

    public void buildLevelButtons() {
        levelGrid.removeAll();

        for (int i = 1; i <= TOTAL_LEVELS; i++) {
            final int levelId = i;
            boolean isUnlocked = (i <= unlockedLevel);

            JButton levelBtn = createLevelCardButton(levelId, isUnlocked);
            if (isUnlocked) {
                levelBtn.addActionListener(e -> handleLevelClick(levelId));
            }
            levelGrid.add(levelBtn);
        }

        levelGrid.revalidate();
        levelGrid.repaint();
    }

    private JButton createLevelCardButton(int levelId, boolean isUnlocked) {
        JButton btn = new JButton() {
            private boolean isHovered;

            {
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        if (isUnlocked) {
                            isHovered = true;
                            repaint();
                        }
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        isHovered = false;
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                int w = getWidth();
                int h = getHeight();
                int arc = Math.max(10, (int) (h * 0.16));

                if (isUnlocked) {
                    if (isHovered) {
                        g2.setColor(new Color(255, 255, 200, 55));
                        g2.fillRoundRect(2, 2, w - 4, h - 4, arc, arc);

                        g2.setStroke(new BasicStroke(5f));
                        g2.setColor(new Color(255, 240, 80));
                        g2.drawRoundRect(2, 2, w - 5, h - 5, arc, arc);
                    }
                } else {
                    g2.setColor(new Color(0, 0, 0, 145));
                    g2.fillRoundRect(2, 2, w - 4, h - 4, arc, arc);

                    g2.setStroke(new BasicStroke(3f));
                    g2.setColor(new Color(90, 90, 90));
                    g2.drawRoundRect(2, 2, w - 5, h - 5, arc, arc);

                    int fontSize = Math.max(11, (int) (h * 0.12));
                    g2.setColor(new Color(220, 220, 220));
                    g2.setFont(new Font("Arial", Font.BOLD, fontSize));

                    String text = "CHƯA MỞ";
                    FontMetrics fm = g2.getFontMetrics();
                    int tx = (w - fm.stringWidth(text)) / 2;
                    int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
                    g2.drawString(text, tx, ty);
                }

                g2.dispose();
            }
        };

        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(new Cursor(
                isUnlocked ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR
        ));
        btn.setEnabled(isUnlocked);

        return btn;
    }

    private JButton createTransparentBackButton() {
        JButton btn = new JButton();
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return btn;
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

    private void handleLevelClick(int levelId) {
        Properties saveProps = SaveManager.loadGameProgress();

        if (saveProps != null) {
            int savedLevel = Integer.parseInt(saveProps.getProperty("currentLevel", "0"));

            if (savedLevel == levelId) {
                String[] options = {"Chơi tiếp (Dở trận)", "Chơi lại từ đầu", "Hủy"};
                int choice = JOptionPane.showOptionDialog(
                        this,
                        "Bạn đang có tiến trình chơi dở ở Cửa ải " + levelId + ". Bạn muốn tiếp tục hay chơi lại từ đầu?",
                        "Tùy chọn chơi",
                        JOptionPane.DEFAULT_OPTION,
                        JOptionPane.QUESTION_MESSAGE,
                        null,
                        options,
                        options[0]
                );

                if (choice == 0) {
                    parentFrame.startLevelWithSave(levelId, saveProps);
                    return;
                } else if (choice == 1) {
                    SaveManager.clearSaveFile();
                    parentFrame.startLevel(levelId);
                    return;
                } else {
                    return;
                }
            }
        }

        parentFrame.startLevel(levelId);
    }

    public static void setUnlockedLevel(int level) {
        unlockedLevel = level;
    }

    public static void unlockNextLevel(int completedLevel) {
        if (completedLevel >= unlockedLevel && completedLevel < TOTAL_LEVELS) {
            unlockedLevel = completedLevel + 1;
            SaveManager.saveGame(unlockedLevel);
        }
    }
}