package entity.bot;

import entity.Player;
import entity.mob.Mob;
import entity.mob.Mobs;

public class BotSpawner {
    private static final int TILE_SIZE = 32;
    private static int[][] currentGrid;

    public record Stats(int speed, int maxHp, int attackPower, long cooldown) {}

    public static void setGrid(int[][] grid) {
        if (grid == null) {
            throw new IllegalArgumentException("Grid cannot be null!");
        }
        currentGrid = grid;
    }

    // Tính chỉ số gốc theo loại bot, cửa ải và số người chơi.
    public static Stats defaultStats(String type, int levelIndex, int numPlayers) {
        int level = levelIndex - 1;
        int bonus = numPlayers >= 2 ? 3 : 0;
        double speedBonus = level * 0.25;
        double cooldownRate = 1 - level * 0.05;
        int damage = (int) (1 + speedBonus);

        return switch (type) {
            case "DollBot" -> new Stats(
                    (int) Math.min(5, 2 + speedBonus),
                    5 + level * 2 + bonus,
                    damage,
                    (long) Math.max(500, 1000 * cooldownRate)
            );
            case "KondoriaBot" -> new Stats(
                    (int) Math.min(4, 1 + speedBonus),
                    4 + level * 2 + bonus,
                    damage,
                    (long) Math.max(750, 1500 * cooldownRate)
            );
            case "BossBot" -> new Stats(
                    (int) Math.min(4, 1 + speedBonus),
                    20 + level * 3 + bonus,
                    0,
                    (long) Math.max(4000, 8000 * cooldownRate)
            );
            default -> throw new IllegalArgumentException("Loại bot không hợp lệ: " + type);
        };
    }

    // Truyền tốc độ ngay khi tạo bot vì RandomMovement dùng chỉ số này.
    public static Mob createBot(String type, double x, double y, Stats stats,
                                Player[] players, int[][] grid) {
        return switch (type) {
            case "DollBot" -> new DollBot(
                    x, y, TILE_SIZE, TILE_SIZE, stats.speed(), stats.maxHp(),
                    stats.attackPower(), stats.cooldown(), players, grid
            );
            case "KondoriaBot" -> new KondoriaBot(
                    x, y, TILE_SIZE, TILE_SIZE, stats.speed(), stats.maxHp(),
                    stats.attackPower(), stats.cooldown(), players, grid
            );
            case "BossBot" -> new BossBot(
                    x, y, TILE_SIZE, TILE_SIZE, stats.speed(), stats.maxHp(),
                    stats.cooldown(), grid
            );
            default -> throw new IllegalArgumentException("Loại bot không hợp lệ: " + type);
        };
    }

    public static void spawn(String type, int tileX, int tileY,
                             int levelIndex, int numPlayers) {
        if (currentGrid == null) {
            throw new IllegalStateException("Grid has not been initialized!");
        }

        if (levelIndex < 1 || numPlayers < 1) {
            throw new IllegalArgumentException("Invalid level or player count!");
        }

        if (tileY < 0 || tileY >= currentGrid.length
                || tileX < 0 || tileX >= currentGrid[tileY].length) {
            throw new IllegalArgumentException("Invalid spawn position!");
        }

        String botType = switch (type) {
            case "Doll", "Kondoria", "Boss" -> type + "Bot";
            default -> null;
        };
        if (botType == null) return;

        Player[] allPlayers = Mobs.MOBS.stream()
                .filter(Player.class::isInstance)
                .map(Player.class::cast)
                .toArray(Player[]::new);

        Stats stats = defaultStats(botType, levelIndex, numPlayers);
        Mobs.add(createBot(botType, tileX * TILE_SIZE, tileY * TILE_SIZE,
                stats, allPlayers, currentGrid));
    }
}