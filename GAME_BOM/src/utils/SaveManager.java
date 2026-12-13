package utils;

import entity.Player;
import entity.mob.Mob;
import entity.mob.Mobs;

import java.io.*;
import java.util.Properties;

public class SaveManager {
    private static final String SAVE_FILE = "save.properties";
    private static int unlockedLevel = 1;

    // Tải màn chơi đã mở khóa từ file lưu
    public static void loadGame() {
        File file = new File(SAVE_FILE);
        if (!file.exists()) return;

        Properties props = new Properties();
        try (InputStream input = new FileInputStream(file)) {
            props.load(input);
            String lvlStr = props.getProperty("unlockedLevel");
            if (lvlStr != null) {
                unlockedLevel = Integer.parseInt(lvlStr);
                ui.screen.LevelSelectScreen.setUnlockedLevel(unlockedLevel);
            }
        } catch (IOException e) {
            System.err.println("Lỗi khi load game: " + e.getMessage());
        }
    }

    // Lưu màn chơi cao nhất đã mở khóa
    public static void saveGame(int level) {
        unlockedLevel = Math.max(unlockedLevel, level);
        Properties props = new Properties();
        props.setProperty("unlockedLevel", String.valueOf(unlockedLevel));

        try (OutputStream output = new FileOutputStream(SAVE_FILE)) {
            props.store(output, "Bomberman Save Data");
        } catch (IOException e) {
            System.err.println("Lỗi khi lưu game: " + e.getMessage());
        }
    }

    // Lưu toàn bộ trạng thái màn chơi (người chơi, bản đồ và bot)
    public static void saveGameProgress(int currentLevel,
                                        java.util.List<Player> players,
                                        int[][] grid) {
        Properties props = new Properties();
        props.setProperty("unlockedLevel", String.valueOf(unlockedLevel));
        props.setProperty("currentLevel", String.valueOf(currentLevel));
        props.setProperty("playerCount", String.valueOf(players.size()));

        // Lưu cả người đang chờ hồi sinh và các chỉ số đã nâng cấp.
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            String key = "player_" + i + "_";

            props.setProperty(key + "x", String.valueOf(player.getX()));
            props.setProperty(key + "y", String.valueOf(player.getY()));
            props.setProperty(key + "hp", String.valueOf(player.getHp()));
            props.setProperty(key + "power", String.valueOf(player.getPower()));
            props.setProperty(key + "speed", String.valueOf(player.getSpeed()));
            props.setProperty(key + "attackPower", String.valueOf(player.getAttackPower()));
            props.setProperty(key + "bombLimit", String.valueOf(player.getBombLimit()));
        }

        // Lưu lưới bản đồ theo từng hàng.
        StringBuilder gridStr = new StringBuilder();
        for (int y = 0; y < grid.length; y++) {
            for (int x = 0; x < grid[y].length; x++) {
                if (gridStr.length() > 0) gridStr.append(',');
                gridStr.append(grid[y][x]);
            }
        }
        props.setProperty("mapGrid", gridStr.toString());

        // Lưu riêng máu hiện tại và máu tối đa của từng bot.
        int botCount = 0;
        for (Mob mob : Mobs.MOBS) {
            if (mob instanceof Player || !mob.isSurvival()) continue;

            String key = "bot_" + botCount + "_";
            props.setProperty(key + "type", mob.getClass().getName());
            props.setProperty(key + "x", String.valueOf(mob.getX()));
            props.setProperty(key + "y", String.valueOf(mob.getY()));
            props.setProperty(key + "hp", String.valueOf(mob.getHp()));
            props.setProperty(key + "maxHp", String.valueOf(mob.getMaxHp()));
            props.setProperty(key + "speed", String.valueOf(mob.getSpeed()));
            props.setProperty(key + "attackPower", String.valueOf(mob.getAttackPower()));
            props.setProperty(key + "cooldown", String.valueOf(mob.getAttackCooldown()));
            botCount++;
        }
        props.setProperty("botCount", String.valueOf(botCount));

        try (OutputStream output = new FileOutputStream(SAVE_FILE)) {
            props.store(output, "Bomberman In-Game Full State Save");
            System.out.println("Đã lưu tiến trình màn chơi!");
        } catch (IOException e) {
            System.err.println("Lỗi khi lưu game dở: " + e.getMessage());
        }
    }

    // Xóa tiến trình lưu dở, giữ lại màn đã mở khóa
    public static void clearSaveFile() {
        saveGame(unlockedLevel);
    }

    // Đọc dữ liệu tiến trình màn chơi đã lưu
    public static Properties loadGameProgress() {
        File file = new File(SAVE_FILE);
        if (!file.exists()) return null;

        Properties props = new Properties();
        try (InputStream input = new FileInputStream(file)) {
            props.load(input);
            if (!props.containsKey("currentLevel")) return null;
            return props;
        } catch (IOException e) {
            return null;
        }
    }
}