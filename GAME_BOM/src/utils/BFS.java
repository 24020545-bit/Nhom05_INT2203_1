package utils;

import bomb.Bomb;
import entity.Player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.function.BiPredicate;

public final class BFS {
    private static final int[][] STEPS = {
            {0, -1}, {0, 1}, {-1, 0}, {1, 0}
    };

    private BFS() {}

    // Tìm đường ngắn nhất tới một ô đích cụ thể.
    public static List<int[]> findPath(int[][] map, int startCol, int startRow,
                                       int endCol, int endRow,
                                       BiPredicate<Integer, Integer> canVisit) {
        return findNearest(map, startCol, startRow, canVisit,
                (col, row) -> col == endCol && row == endRow);
    }

    // Doll chọn người có đường BFS ngắn nhất.
    // Kondoria chọn người gần nhất theo tọa độ rồi đuổi xuyên tường.
    public static List<int[]> findPathToPlayer(
            int[][] map, int startCol, int startRow, Player[] players,
            int tileSize, int chaseRadius, boolean throughWalls) {
        if (!isValidMap(map) || players == null
                || !isInsideArena(map, startCol, startRow)) {
            return List.of();
        }

        List<int[]> bestPath = List.of();
        int bestScore = Integer.MAX_VALUE;

        for (Player player : players) {
            if (player == null || !player.isSurvival()) continue;

            int col = (int) ((player.getX() + player.getWidth() / 2.0) / tileSize);
            int row = (int) ((player.getY() + player.getHeight() / 2.0) / tileSize);
            int dx = col - startCol;
            int dy = row - startRow;

            if (!isInsideArena(map, col, row)
                    || Math.abs(dx) > chaseRadius || Math.abs(dy) > chaseRadius) {
                continue;
            }

            // BFS vẫn xét ô bom khi tìm đường đuổi.
            // Bot kiểm tra va chạm lúc bước thật và dừng trước bom.
            List<int[]> path = findPath(map, startCol, startRow, col, row,
                    (c, r) -> isInsideArena(map, c, r)
                            && (throughWalls || isChaseFloor(map[r][c])));

            int score = throughWalls ? dx * dx + dy * dy : path.size();
            if (!path.isEmpty() && score < bestScore) {
                bestScore = score;
                bestPath = path;
            }
        }

        return bestPath;
    }

    // Tìm ô sàn gần nhất cho bot xuyên tường. Ô bom bị loại khi duyệt.
    public static List<int[]> findPathToFloor(
            int[][] map, int startCol, int startRow,
            BiPredicate<Integer, Integer> canStand) {
        return findNearest(map, startCol, startRow,
                (col, row) -> isInsideArena(map, col, row)
                        && !isBomb(map[row][col]),
                (col, row) -> isInsideArena(map, col, row)
                        && isFloor(map[row][col])
                        && canStand.test(col, row));
    }

    // BFS chung. Đường trả về gồm cả ô xuất phát và ô đích.
    public static List<int[]> findNearest(int[][] map, int startCol, int startRow,
                                          BiPredicate<Integer, Integer> canVisit,
                                          BiPredicate<Integer, Integer> isGoal) {
        if (!isValidMap(map)) return List.of();

        int rows = map.length;
        int cols = map[0].length;

        if (startCol < 0 || startCol >= cols || startRow < 0 || startRow >= rows) {
            return List.of();
        }

        boolean[][] visited = new boolean[rows][cols];
        int[][][] parent = new int[rows][cols][];
        Queue<int[]> queue = new ArrayDeque<>();

        queue.add(new int[]{startCol, startRow});
        visited[startRow][startCol] = true;

        while (!queue.isEmpty()) {
            int[] cell = queue.remove();
            int col = cell[0];
            int row = cell[1];

            if (isGoal.test(col, row)) {
                List<int[]> path = new ArrayList<>();

                // Lần theo ô cha từ đích về điểm xuất phát.
                for (int[] step = cell; step != null; step = parent[step[1]][step[0]]) {
                    path.add(step);
                }

                Collections.reverse(path);
                return path;
            }

            for (int[] direction : STEPS) {
                int nextCol = col + direction[0];
                int nextRow = row + direction[1];

                if (nextCol < 0 || nextCol >= cols || nextRow < 0 || nextRow >= rows
                        || visited[nextRow][nextCol] || !canVisit.test(nextCol, nextRow)) {
                    continue;
                }

                visited[nextRow][nextCol] = true;
                parent[nextRow][nextCol] = cell;
                queue.add(new int[]{nextCol, nextRow});
            }
        }

        return List.of();
    }

    private static boolean isValidMap(int[][] map) {
        return map != null && map.length > 0 && map[0] != null && map[0].length > 0;
    }

    private static boolean isInsideArena(int[][] map, int col, int row) {
        return col >= 1 && col < map[0].length - 1
                && row >= 1 && row < map.length - 1;
    }

    private static boolean isChaseFloor(int tile) {
        return tile == Bomb.TILE_EMPTY || isBomb(tile);
    }

    private static boolean isBomb(int tile) {
        return tile == Bomb.TILE_BOMB_PLAYER_ON || tile == Bomb.TILE_BOMB_SOLID;
    }

    private static boolean isFloor(int tile) {
        return tile == Bomb.TILE_EMPTY || (tile >= 5 && tile <= 9);
    }
}