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

    // Khởi tạo riêng tư để ngăn tạo đối tượng từ bên ngoài.
    // Lớp này chỉ cung cấp các phương thức tìm đường BFS tĩnh.
    private BFS() {}

    // Tìm đường đi ngắn nhất từ điểm xuất phát đến đúng một ô đích chỉ định.
    // Trả về danh sách tọa độ các bước đi theo thứ tự từ đầu tới cuối.
    public static List<int[]> findPath(int[][] map, int startCol, int startRow,
                                       int endCol, int endRow,
                                       BiPredicate<Integer, Integer> canVisit) {
        return findNearest(map, startCol, startRow, canVisit,
                (col, row) -> col == endCol && row == endRow);
    }

    // Tìm đường đuổi theo người chơi còn sống phù hợp nhất trong phạm vi truy đuổi.
    // Có thể chọn đường BFS ngắn nhất hoặc mục tiêu gần nhất tùy chế độ xuyên tường.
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

            //chaseRadius là Phạm vi đuổi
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

    // Tìm đường tới ô sàn hợp lệ gần nhất bằng thuật toán BFS.
    // Bỏ qua các ô bom trong quá trình duyệt để tìm chỗ đứng an toàn.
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

    // Thực thi BFS tìm đường ngắn nhất tới ô đầu tiên thỏa điều kiện đích.
    // Trả về đường đi gồm cả ô bắt đầu và ô đích, hoặc danh sách rỗng nếu không có.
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

    // Kiểm tra mảng bản đồ 2D có hợp lệ và không rỗng hay không.
    // Tránh lỗi truy cập chỉ số khi bản đồ chưa được khởi tạo đúng.
    private static boolean isValidMap(int[][] map) {
        return map != null && map.length > 0 && map[0] != null && map[0].length > 0;
    }

    // Kiểm tra tọa độ ô có nằm trong phần sân đấu bên trong viền ngoài hay không.
    // Giúp loại trừ các ô tường biên của bản đồ.
    private static boolean isInsideArena(int[][] map, int col, int row) {
        return col >= 1 && col < map[0].length - 1
                && row >= 1 && row < map.length - 1;
    }

    // Kiểm tra ô có thể dùng làm đường đi khi đuổi mục tiêu hay không.
    // Chấp nhận ô trống hoặc ô đang có bom theo quy ước truy đuổi.
    private static boolean isChaseFloor(int tile) {
        return tile == 0 || isBomb(tile);
    }

    // Kiểm tra giá trị ô có đại diện cho bom trên bản đồ hay không.
    // Bao gồm cả trạng thái người chơi đang đứng trên bom và bom vật thể rắn.
    private static boolean isBomb(int tile) {
        return tile == Bomb.TILE_BOMB_PLAYER_ON || tile == Bomb.TILE_BOMB_SOLID;
    }

    // Kiểm tra ô có phải mặt sàn đứng được cho thực thể hay không.
    // Bao gồm ô trống và các ô vật phẩm có mã từ 5 đến 9.
    private static boolean isFloor(int tile) {
        return tile == 0 || (tile >= 5 && tile <= 9);
    }
}