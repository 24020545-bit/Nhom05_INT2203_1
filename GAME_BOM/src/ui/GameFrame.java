package ui;

import ui.screen.GameSettingScreen;
import ui.screen.HomeScreen;
import ui.screen.KeyBindScreen;
import ui.screen.LevelSelectScreen;
import utils.KeyBindings;
import utils.SaveManager;
import utils.SoundManager;

import javax.swing.*;
import java.awt.*;
import java.util.Properties;

public class GameFrame extends JFrame {
    private final CardLayout cardLayout;
    private final JPanel containerPanel;
    private final LevelSelectScreen levelSelectScreen;
    private final KeyBindings keyBindings = KeyBindings.load();

    private int playerCount = 1;

    public GameFrame() {
        SaveManager.loadGame();

        setTitle("Bomberman Game");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(800, 600);
        setResizable(true);

        cardLayout = new CardLayout();
        containerPanel = new JPanel(cardLayout);
        levelSelectScreen = new LevelSelectScreen(this);

        containerPanel.add(new HomeScreen(this), "HOME");
        containerPanel.add(new GameSettingScreen(this), "GAME_SETTING");
        containerPanel.add(new KeyBindScreen(this), "KEY_BIND");
        containerPanel.add(levelSelectScreen, "LEVEL_SELECT");

        add(containerPanel);
        setJMenuBar(createAudioMenu());

        cardLayout.show(containerPanel, "HOME");
        SoundManager.playMenuMusic();
        setLocationRelativeTo(null);
    }

    private JMenuBar createAudioMenu() {
        JMenuBar menuBar = new JMenuBar();

        JMenu audioMenu = new JMenu("Âm thanh");
        JMenuItem volumeItem = new JMenuItem("Chỉnh âm lượng…");
        volumeItem.addActionListener(event -> openAudioSettings());
        audioMenu.add(volumeItem);
        menuBar.add(audioMenu);

        JLabel musicLabel = new JLabel("Nhạc nền");
        musicLabel.setPreferredSize(new Dimension(205, 24));

        JButton toggleMusic = new JButton("Tạm dừng");
        JButton nextMusic = new JButton("Bài tiếp");

        toggleMusic.addActionListener(event -> {
            SoundManager.setMusicPaused(!SoundManager.isMusicPaused());

            GamePanel activeGame = findVisibleGamePanel();
            if (activeGame != null) {
                activeGame.requestFocusInWindow();
            }
        });

        nextMusic.addActionListener(event -> {
            SoundManager.playNextTrack();

            // Trả điều khiển bàn phím về màn chơi sau khi bấm.
            GamePanel activeGame = findVisibleGamePanel();
            if (activeGame != null) {
                activeGame.requestFocusInWindow();
            }
        });

        // Cập nhật tên bài và trạng thái nút khi nhạc thay đổi.
        Runnable refreshMusic = () -> {
            String title = SoundManager.getMusicTitle();
            boolean paused = SoundManager.isMusicPaused();
            String prefix = paused ? "Tạm dừng: " : "Đang phát: ";

            musicLabel.setText(title == null ? "Nhạc nền" : prefix + title);
            musicLabel.setToolTipText(title);

            toggleMusic.setText(paused ? "Phát tiếp" : "Tạm dừng");
            toggleMusic.setEnabled(title != null);
            nextMusic.setEnabled(title != null && SoundManager.hasNextTrack());
        };

        SoundManager.addMusicListener(event -> refreshMusic.run());
        refreshMusic.run();

        JPanel musicBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        musicBar.setBorder(
                BorderFactory.createMatteBorder(0, 1, 0, 0, new Color(210, 215, 220))
        );
        musicBar.add(musicLabel);
        musicBar.add(toggleMusic);
        musicBar.add(nextMusic);

        menuBar.add(Box.createHorizontalGlue());
        menuBar.add(musicBar);

        return menuBar;
    }

    //tra ve doi duong GamePanel dang hien thi
    private GamePanel findVisibleGamePanel() {
        for (Component component : containerPanel.getComponents()) {
            if (component.isVisible() && component instanceof GamePanel panel) {
                return panel;
            }
        }

        return null;
    }

    private void openAudioSettings() {
        GamePanel activeGame = findVisibleGamePanel();

        if (activeGame != null) {
            activeGame.withPausedGame(() -> AudioSettingsDialog.show(this));
        } else {
            AudioSettingsDialog.show(this);
        }
    }

    public KeyBindings getKeyBindings() {
        return keyBindings;
    }

    public void showScreen(String name) {
        if ("LEVEL_SELECT".equals(name)) {
            levelSelectScreen.buildLevelButtons();
        }

        cardLayout.show(containerPanel, name);

        if ("HOME".equals(name) || "GAME_SETTING".equals(name)
                || "KEY_BIND".equals(name) || "LEVEL_SELECT".equals(name)) {
            SoundManager.playMenuMusic();
        }//phần chứng minh âm thanh phát nền menu ở nhưng dâu
    }

    public int getPlayerCount() {
        return playerCount;
    }

    public void setPlayerCount(int playerCount) {
        this.playerCount = Math.max(1, Math.min(2, playerCount));
    }

    public void startLevel(int levelIndex) {
        startLevelWithSave(levelIndex, null);
    }

    public void startLevelWithSave(int levelIndex, Properties saveProps) {
        GamePanel gamePanel = new GamePanel(this, levelIndex, playerCount, saveProps);
        String cardName = "GAME_PLAY_" + levelIndex;

        containerPanel.add(gamePanel, cardName);
        cardLayout.show(containerPanel, cardName);

        gamePanel.adjustWindowSize();
        gamePanel.requestFocusInWindow();
        SoundManager.playGameMusic();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new GameFrame().setVisible(true));
    }
}