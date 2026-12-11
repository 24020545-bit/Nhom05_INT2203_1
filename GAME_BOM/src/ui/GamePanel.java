package ui;

import bomb.Bomb;
import entity.Player;
import entity.bot.BotSpawner;
import entity.mob.Mob;
import entity.mob.Mobs;
import item.Item;
import map.GameMap;
import ui.screen.LevelSelectScreen;
import utils.Direction;
import utils.KeyBindings;
import utils.KeyBindings.Action;
import utils.SaveManager;
import utils.SoundManager;

import javax.swing.*;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

public class GamePanel extends JPanel {
    private static final int TILE_SIZE = 32;
    private static final int HUD_HEIGHT = 75;
    private static final long REVIVE_DELAY_NANOS = 5_000_000_000L;
    private static final int REVIVE_PROXIMITY_PX = TILE_SIZE + 8;

    private long reviveAtNanos;
    private final GameFrame parentFrame;
    private final int currentLevel;
    private final int playerCount;

    private final GameMap gameMap;
    private final KeyBindings keyBindings;
    private final Set<Integer> pressedKeys = new HashSet<>();

    private final List<Player> players;
    private final List<Bomb> activeBombs;
    private final List<Item> activeItems;
    private final Timer gameTimer;

    private boolean isLevelCompleted;
    private boolean victoryPending;
    // Khôi phục thông số đã lưu. File cũ thiếu trường nào thì lấy chỉ số gốc.
    private void restorePlayersAndBots(Properties save) {
        int count = Math.clamp(
                savedInt(save, "playerCount", playerCount), 1, 2
        );

        for (int i = 0; i < count; i++) {
            String key = "player_" + i + "_";
            double x = Double.parseDouble(save.getProperty(key + "x", "32"));
            double y = Double.parseDouble(save.getProperty(key + "y", "32"));

            Player player = new Player(x, y, gameMap.getGrid());
            player.setPlayerName("Player " + (i + 1));
            player.setHp(savedInt(save, key + "hp", player.getHp()));
            player.setPower(savedInt(save, key + "power", player.getPower()));
            player.setSpeed(savedInt(save, key + "speed", player.getSpeed()));
            player.setAttackPower(savedInt(save, key + "attackPower", player.getAttackPower()));
            player.setBombLimit(savedInt(save, key + "bombLimit", player.getBombLimit()));

            players.add(player);
            if (player.isSurvival()) Mobs.add(player);
        }

        Player[] team = players.toArray(Player[]::new);
        int botCount = savedInt(save, "botCount", 0);

        for (int i = 0; i < botCount; i++) {
            String key = "bot_" + i + "_";
            String className = save.getProperty(key + "type", "");
            String type = className.substring(className.lastIndexOf('.') + 1);
            double x = Double.parseDouble(save.getProperty(key + "x"));
            double y = Double.parseDouble(save.getProperty(key + "y"));

            BotSpawner.Stats defaults = BotSpawner.defaultStats(type, currentLevel, count);
            int hp = savedInt(save, key + "hp", defaults.maxHp());

            BotSpawner.Stats stats = new BotSpawner.Stats(
                    savedInt(save, key + "speed", defaults.speed()),
                    savedInt(save, key + "maxHp", Math.max(hp, defaults.maxHp())),
                    savedInt(save, key + "attackPower", defaults.attackPower()),
                    Long.parseLong(save.getProperty(
                            key + "cooldown", String.valueOf(defaults.cooldown())
                    ))
            );

            // Tạo bot với máu tối đa, sau đó mới gán lượng máu còn lại.
            Mob bot = BotSpawner.createBot(type, x, y, stats, team, gameMap.getGrid());
            bot.setHp(hp);
            if (bot.isSurvival()) Mobs.add(bot);
        }
    }

    private int savedInt(Properties save, String key, int defaultValue) {
        return Integer.parseInt(save.getProperty(key, String.valueOf(defaultValue)));
    }

    public GamePanel(GameFrame parentFrame, int levelIndex,
                     int playerCount, Properties saveProps) {
        this.parentFrame = parentFrame;
        this.keyBindings = parentFrame != null ? parentFrame.getKeyBindings() : new KeyBindings();
        this.currentLevel = levelIndex;
        this.playerCount = Math.clamp(playerCount, 1, 2);

        setFocusable(true);
        setBackground(Color.DARK_GRAY);

        Mobs.clear();
        gameMap = GameMap.getInstance();
        gameMap.loadLevelMap(levelIndex);

        activeBombs = new ArrayList<>();
        activeItems = new ArrayList<>();
        players = new ArrayList<>();

        // Khôi phục bản đồ và thực thể. Nếu nạp lỗi thì khởi tạo lại màn.
        if (saveProps != null) {
            try {
                String gridStr = saveProps.getProperty("mapGrid");
                if (gridStr != null && !gridStr.isEmpty()) {
                    String[] parts = gridStr.split(",");
                    int height = gameMap.getHeight();
                    int width = gameMap.getWidth();
                    int[][] loadedGrid = new int[height][width];
                    int index = 0;

                    for (int y = 0; y < height; y++) {
                        for (int x = 0; x < width; x++) {
                            if (index < parts.length) {
                                int tile = Integer.parseInt(parts[index++]);

                                // Bom đang hoạt động không được lưu, nên bỏ dấu bom cũ.
                                loadedGrid[y][x] = tile == Bomb.TILE_BOMB_PLAYER_ON
                                        || tile == Bomb.TILE_BOMB_SOLID
                                        ? Bomb.TILE_EMPTY : tile;
                            }
                        }
                    }

                    gameMap.setGrid(loadedGrid);
                }

                restorePlayersAndBots(saveProps);
            } catch (Exception e) {
                players.clear();
                Mobs.clear();
                gameMap.loadLevelMap(levelIndex);
                initDefaultGame(levelIndex, this.playerCount);
            }
        } else {
            initDefaultGame(levelIndex, this.playerCount);
        }

        adjustWindowSize();
        loadItemsFromGrid();

        // Chỉ xử lý một lần cho mỗi lần nhấn, kể cả khi hệ điều hành lặp phím.
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (victoryPending) return;
                if (!pressedKeys.add(e.getKeyCode())) return;

                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    gameTimer.stop();
                    SaveManager.saveGameProgress(currentLevel, players, gameMap.getGrid());
                    JOptionPane.showMessageDialog(
                            GamePanel.this, "Đã lưu tiến trình màn chơi!",
                            "Thông báo", JOptionPane.INFORMATION_MESSAGE
                    );
                    parentFrame.showScreen("LEVEL_SELECT");
                    return;
                }

                handlePlayerInput(e.getKeyCode(), true);
            }

            @Override
            public void keyReleased(KeyEvent e) {
                pressedKeys.remove(e.getKeyCode());
                handlePlayerInput(e.getKeyCode(), false);
            }
        });

        // Tránh giữ hướng di chuyển khi cửa sổ mất focus trước lúc nhả phím.
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                pressedKeys.clear();
                players.forEach(Player::clearMovement);
            }
        });

        gameTimer = new Timer(20, e -> {
            updateGame();
            repaint();
        });

        gameTimer.start();
    }

    // Tạm dừng vòng lặp trận và bộ đếm hồi sinh khi chỉnh âm lượng.
    void withPausedGame(Runnable action) {
        boolean wasRunning = gameTimer.isRunning();
        long pausedAt = System.nanoTime();

        gameTimer.stop();
        pressedKeys.clear();
        players.forEach(Player::clearMovement);

        try {
            action.run();
        } finally {
            if (wasRunning) {
                if (reviveAtNanos != 0) {
                    reviveAtNanos += System.nanoTime() - pausedAt;
                }
                gameTimer.start();
            }
            requestFocusInWindow();
        }
    }

    public void adjustWindowSize() {
        if (gameMap == null) return;

        int mapWidthPixel = gameMap.getWidth() * TILE_SIZE;
        int mapHeightPixel = gameMap.getHeight() * TILE_SIZE + HUD_HEIGHT;
        Dimension dim = new Dimension(mapWidthPixel, mapHeightPixel);

        setPreferredSize(dim);
        setMinimumSize(dim);
        setSize(dim);

        if (parentFrame != null) {
            int state = parentFrame.getExtendedState();
            // Chỉ thu gọn và căn giữa cửa sổ nếu người dùng KHÔNG phóng to toàn màn hình
            if ((state & Frame.MAXIMIZED_BOTH) == 0) {
                parentFrame.getContentPane().setPreferredSize(dim);
                parentFrame.pack();
                parentFrame.setLocationRelativeTo(null);
            }
        }
    }

    private void loadItemsFromGrid() {
        int[][] grid = gameMap.getGrid();

        for (int y = 0; y < grid.length; y++) {
            for (int x = 0; x < grid[y].length; x++) {
                Item.ItemType type = switch (grid[y][x]) {
                    case 5 -> Item.ItemType.DAMAGE_UP;
                    case 6 -> Item.ItemType.SPEED_UP;
                    case 7 -> Item.ItemType.RANGE_UP;
                    case 8 -> Item.ItemType.HEAL;
                    case 9 -> Item.ItemType.BOMB_UP;
                    default -> null;
                };

                if (type != null) {
                    activeItems.add(new Item(x * TILE_SIZE, y * TILE_SIZE, type, grid));
                }
            }
        }
    }

    // Tra phím theo cấu hình rồi gửi hành động cho đúng người chơi.
    private void handlePlayerInput(int keyCode, boolean pressed) {
        for (int i = 0; i < Math.min(2, players.size()); i++) {
            Player player = players.get(i);
            Action action = keyBindings.getAction(i + 1, keyCode);

            if (action == null || (pressed && !player.isSurvival())) continue;

            switch (action) {
                case UP -> player.setMoving(Direction.UP, pressed);
                case DOWN -> player.setMoving(Direction.DOWN, pressed);
                case LEFT -> player.setMoving(Direction.LEFT, pressed);
                case RIGHT -> player.setMoving(Direction.RIGHT, pressed);
                case BOMB -> {
                    if (pressed) player.dropBomb(gameMap.getGrid(), activeBombs);
                }
            }
        }
    }

    // Chỉ đếm ngược hồi sinh khi đồng đội còn sống đứng đủ gần xác; rời đi sẽ đếm lại từ đầu.
    private void updateAutoRevive() {
        if (players.size() != 2
                || players.get(0).isSurvival() == players.get(1).isSurvival()) {
            reviveAtNanos = 0;
            return;
        }

        Player first = players.get(0);
        Player second = players.get(1);
        Player survivor = first.isSurvival() ? first : second;
        Player fallen = first.isSurvival() ? second : first;

        if (!survivor.isNearCorpse(fallen, REVIVE_PROXIMITY_PX)) {
            reviveAtNanos = 0;
            return;
        }

        long now = System.nanoTime();

        if (reviveAtNanos == 0) {
            reviveAtNanos = now + REVIVE_DELAY_NANOS;
            return;
        }

        if (now - reviveAtNanos < 0) return;

        // Ưu tiên hồi sinh ngay tại vị trí xác; nếu bị kẹt thì thử ô của đồng đội.
        if (reviveOnTile(fallen, fallen) || reviveOnTile(fallen, survivor)) {
            if (!Mobs.MOBS.contains(fallen)) Mobs.add(fallen);
            reviveAtNanos = 0;
        }
    }

    // Căn người chơi vào ô lưới rồi dùng kiểm tra tường và bom có sẵn trong Player.
    private boolean reviveOnTile(Player fallen, Player reference) {
        if (reference == fallen && fallen.revive()) {
            return true;
        }

        double oldX = fallen.getX();
        double oldY = fallen.getY();

        Rectangle bounds = reference.getBounds();
        int col = (int) Math.floor(bounds.getCenterX() / TILE_SIZE);
        int row = (int) Math.floor(bounds.getCenterY() / TILE_SIZE);
        fallen.setLocation(col * TILE_SIZE, row * TILE_SIZE);

        if (fallen.revive()) return true;

        fallen.setLocation(oldX, oldY);
        return false;
    }

    private void initDefaultGame(int levelIndex, int numPlayers) {
        double[][] spawnPositions = {
                {TILE_SIZE, TILE_SIZE},
                {(gameMap.getWidth() - 2) * TILE_SIZE, (gameMap.getHeight() - 2) * TILE_SIZE}
        };

        for (int i = 0; i < numPlayers; i++) {
            Player player = new Player(
                    spawnPositions[i][0], spawnPositions[i][1], gameMap.getGrid()
            );
            player.setPlayerName("Player " + (i + 1));
            players.add(player);
            Mobs.add(player);
        }

        initBots(levelIndex, numPlayers);
    }

    // Tọa độ và loại bot được bố trí riêng cho từng màn.
    private void initBots(int levelIndex, int numPlayers) {
        BotSpawner.setGrid(gameMap.getGrid());

        switch (levelIndex) {
            case 1:
                BotSpawner.spawn("Doll", 19, 1, levelIndex, numPlayers);
                BotSpawner.spawn("Doll", 1, 19, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 10, 9, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 2, 11, levelIndex, numPlayers);
                break;

            case 2:
                BotSpawner.spawn("Doll", 18, 1, levelIndex, numPlayers);
                BotSpawner.spawn("Doll", 2, 17, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 9, 8, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 17, 9, levelIndex, numPlayers);
                break;

            case 3:
                BotSpawner.spawn("Boss", 8, 18, levelIndex, numPlayers);
                BotSpawner.spawn("Doll", 19, 2, levelIndex, numPlayers);
                BotSpawner.spawn("Doll", 28, 7, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 18, 14, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 10, 6, levelIndex, numPlayers);
                break;

            case 4:
                BotSpawner.spawn("Boss", 16, 2, levelIndex, numPlayers);
                BotSpawner.spawn("Doll", 7, 11, levelIndex, numPlayers);
                BotSpawner.spawn("Doll", 26, 1, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 17, 11, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 9, 4, levelIndex, numPlayers);
                break;

            case 5:
                BotSpawner.spawn("Boss", 15, 10, levelIndex, numPlayers);
                BotSpawner.spawn("Doll", 26, 2, levelIndex, numPlayers);
                BotSpawner.spawn("Doll", 3, 17, levelIndex, numPlayers);
                BotSpawner.spawn("Doll", 15, 17, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 24, 10, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 6, 8, levelIndex, numPlayers);
                break;

            case 6:
                BotSpawner.spawn("Boss", 7, 6, levelIndex, numPlayers);
                BotSpawner.spawn("Boss", 22, 12, levelIndex, numPlayers);
                BotSpawner.spawn("Doll", 2, 2, levelIndex, numPlayers);
                BotSpawner.spawn("Doll", 27, 17, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 5, 12, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 24, 7, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 14, 5, levelIndex, numPlayers);
                break;

            default:
                BotSpawner.spawn("Boss", 16, 2, levelIndex, numPlayers);
                BotSpawner.spawn("Doll", 7, 11, levelIndex, numPlayers);
                BotSpawner.spawn("Kondoria", 17, 11, levelIndex, numPlayers);
                break;
        }
    }

    // Cập nhật nhân vật, item và bom rồi kiểm tra kết quả màn.
    private void updateGame() {
        if (isLevelCompleted) return;

        if (victoryPending) {
            removeDefeatedBots();
            finishVictoryWhenReady();
            return;
        }

        for (int i = 0; i < Mobs.MOBS.size(); i++) {
            Mobs.MOBS.get(i).update();
        }

        for (Item item : activeItems) {
            for (Player player : players) {
                if (player.isSurvival()) {
                    item.update(player);
                }
            }
        }

        activeItems.removeIf(Item::isCollected);
        removeDefeatedBots();

        for (int i = activeBombs.size() - 1; i >= 0; i--) {
            Bomb bomb = activeBombs.get(i);
            bomb.update();

            if (!bomb.isActive()) {
                activeBombs.remove(i);
            }
        }

        updateAutoRevive();
        boolean anyPlayerAlive = players.stream().anyMatch(Player::isSurvival);

        if (anyPlayerAlive) {
            boolean anyBotAlive = Mobs.MOBS.stream()
                    .anyMatch(mob -> !(mob instanceof Player) && mob.isSurvival());

            if (!anyBotAlive) {
                victoryPending = true;
                finishVictoryWhenReady();
            }
        } else {
            isLevelCompleted = true;
            gameTimer.stop();
            SaveManager.clearSaveFile();

            SoundManager.playSoundEffect("/audio/dead2.wav");
            JOptionPane.showMessageDialog(
                    this, "Tất cả người chơi đã hy sinh! Trò chơi kết thúc.",
                    "Thua Cuộc", JOptionPane.ERROR_MESSAGE
            );

            parentFrame.showScreen("LEVEL_SELECT");
        }
    }

    private void removeDefeatedBots() {
        for (int i = Mobs.MOBS.size() - 1; i >= 0; i--) {
            Mob mob = Mobs.MOBS.get(i);

            if (mob.isSurvival() || mob instanceof Player) continue;

            if (mob.isDeathAnimationPlaying()) {
                if (mob.advanceDeathAnimation()) {
                    SoundManager.playSoundEffect("/audio/dead1.wav");
                }

                if (mob.isDeathAnimationPlaying()) continue;
            } else {
                SoundManager.playSoundEffect("/audio/dead1.wav");
            }

            Mobs.MOBS.remove(i);
        }
    }

    private void finishVictoryWhenReady() {
        for (Mob mob : Mobs.MOBS) {
            if (mob.isDeathAnimationPlaying()) return;
        }

        isLevelCompleted = true;
        gameTimer.stop();
        LevelSelectScreen.unlockNextLevel(currentLevel);
        SaveManager.clearSaveFile();

        SoundManager.playSoundEffect("/audio/quaman.wav");
        JOptionPane.showMessageDialog(
                this,
                "Chúc mừng! Đội của bạn đã vượt qua Cửa ải " + currentLevel + "!",
                "Chiến Thắng!", JOptionPane.INFORMATION_MESSAGE
        );

        parentFrame.showScreen("LEVEL_SELECT");
    }
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;

        g2d.setRenderingHint(
                RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON
        );

        int mapWidthPixel = gameMap.getWidth() * TILE_SIZE;
        int mapHeightPixel = gameMap.getHeight() * TILE_SIZE;
        int totalContentHeight = mapHeightPixel + HUD_HEIGHT;

        // Căn giữa toàn bộ khối (HUD + map) theo kích thước thực tế của GamePanel
        int offsetX = Math.max(0, (getWidth() - mapWidthPixel) / 2);
        int offsetY = Math.max(0, (getHeight() - totalContentHeight) / 2);
        g2d.translate(offsetX, offsetY);

        // Vẽ HUD ở trên cùng, rồi dịch gốc tọa độ xuống vùng bản đồ.
        g2d.setColor(Color.WHITE);
        g2d.setFont(new Font("Arial", Font.BOLD, 13));

        int yText = 15;

        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            String status = player.isSurvival() ? "" : " [ĐÃ HY SINH]";

            g2d.drawString(
                    "P" + (i + 1) + " | HP: " + player.getHp()
                            + " | Sát thương: " + player.getAttackPower()
                            + " | Tầm nổ: " + player.getPower()
                            + " | Tốc độ: " + player.getSpeed() + status,
                    10, yText
            );

            yText += 15;
        }

        if (players.size() == 2) {
            String reviveMsg = "Đứng gần xác đồng đội 5s để hồi sinh (rời đi sẽ đếm lại)";
            if (reviveAtNanos != 0) {
                long remainingNanos = Math.max(0L, reviveAtNanos - System.nanoTime());
                double remainingSec = remainingNanos / 1_000_000_000.0;
                reviveMsg = String.format("Đang hồi sinh đồng đội: %.1fs...", remainingSec);
            }
            g2d.setColor(reviveAtNanos != 0 ? Color.YELLOW : Color.WHITE);
            g2d.drawString(reviveMsg, 10, yText + 15);
            g2d.setColor(Color.WHITE);
        }

        g2d.drawString("Cửa ải: " + currentLevel + " [ESC để lưu & thoát]", 10, yText);

        g2d.translate(0, HUD_HEIGHT);
        gameMap.draw(g2d);

        for (Item item : activeItems) {
            item.draw(g2d);
        }

        for (Bomb bomb : activeBombs) {
            bomb.draw(g2d);
        }

        for (Mob mob : Mobs.MOBS) {
            mob.draw(g2d);
        }

        if (players.size() == 2 && reviveAtNanos != 0L) {
            for (Player p : players) {
                p.drawReviveCountdown(g2d, reviveAtNanos, REVIVE_DELAY_NANOS);
            }
        }

        g2d.translate(0, -HUD_HEIGHT);
    }
}