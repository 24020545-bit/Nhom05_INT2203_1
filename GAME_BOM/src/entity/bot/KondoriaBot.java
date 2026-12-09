package entity.bot;

import bomb.Bomb;
import entity.Player;
import entity.mob.Mob;
import utils.Direction;
import utils.BFS;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.util.List;
import javax.swing.ImageIcon;

public class KondoriaBot extends Mob {
    private static final int TILE_SIZE = 32;
    private static final int CHASE_RADIUS = 4;
    private static final double EPSILON = 0.01;

    private final Player[] players;
    private final int[][] mapHash;
    private final BotMovement movement;

    private int targetCol = -1;
    private int targetRow = -1;
    private boolean moving;

    private Image leftImg;
    private Image rightImg;
    private final Image[] deadImgs = new Image[2];
    private int animIndex;
    private int animTimer;

    public KondoriaBot(double x, double y, int width, int height,
                       int speed, int hp, int attackPower,
                       long attackCooldown, Player[] players, int[][] mapHash) {
        super(x, y, width, height, speed, 0, 0, hp, attackPower);

        this.players = players;
        this.mapHash = mapHash;
        this.movement = new BotMovement(this, mapHash);
        this.attackCooldown = attackCooldown;
        this.currentDirection = Direction.LEFT;

        loadImages();
    }

    // Tải ảnh theo hướng và các khung hình khi chết.
    private void loadImages() {
        String path = "/Bot/KondoriaBot/";
        leftImg = loadImage(path + "left.png");
        rightImg = loadImage(path + "right.png");
        deadImgs[0] = loadImage(path + "dead1.png");
        deadImgs[1] = loadImage(path + "dead2.png");
    }

    private Image loadImage(String path) {
        var url = getClass().getResource(path);
        if (url == null) {
            System.err.println("Không tìm thấy ảnh: " + path);
            return null;
        }
        return new ImageIcon(url).getImage();
    }

    // Đổi giữa tọa độ pixel và tọa độ ô lưới.
    private double getCellX(int col) {
        return col * TILE_SIZE + (TILE_SIZE - width) / 2.0;
    }

    private double getCellY(int row) {
        return row * TILE_SIZE + (TILE_SIZE - height) / 2.0;
    }

    private int getCurrentCol() {
        return (int) Math.round((x + width / 2.0) / TILE_SIZE - 0.5);
    }

    private int getCurrentRow() {
        return (int) Math.round((y + height / 2.0) / TILE_SIZE - 0.5);
    }

    private boolean isBombAtCell(int col, int row) {
        if (!isValidMap() || row < 0 || row >= mapHash.length
                || col < 0 || col >= mapHash[0].length) {
            return false;
        }

        int value = mapHash[row][col];
        return value == Bomb.TILE_BOMB_PLAYER_ON || value == Bomb.TILE_BOMB_SOLID;
    }

    private boolean isWalkableFloorValue(int value) {
        return value == Bomb.TILE_EMPTY || (value >= 5 && value <= 9);
    }

    // Chặn bước vào ô bom, nhưng cho phép bot rời ô bom đang chồng lên nó.
    private boolean hasBombAt(double nextX, double nextY) {
        int left = (int) Math.floor(nextX / TILE_SIZE);
        int right = (int) Math.floor((nextX + width - EPSILON) / TILE_SIZE);
        int top = (int) Math.floor(nextY / TILE_SIZE);
        int bottom = (int) Math.floor((nextY + height - EPSILON) / TILE_SIZE);

        int curLeft = (int) Math.floor(x / TILE_SIZE);
        int curRight = (int) Math.floor((x + width - EPSILON) / TILE_SIZE);
        int curTop = (int) Math.floor(y / TILE_SIZE);
        int curBottom = (int) Math.floor((y + height - EPSILON) / TILE_SIZE);

        for (int row = top; row <= bottom; row++) {
            for (int col = left; col <= right; col++) {
                boolean alreadyOnCell = row >= curTop && row <= curBottom
                        && col >= curLeft && col <= curRight;

                if (!alreadyOnCell && isBombAtCell(col, row)) {
                    return true;
                }
            }
        }

        return false;
    }

    @Override
    public void update() {
        if (!survival) {
            updateAnimation();
            return;
        }

        attackPlayer();

        // Hoàn thành bước hiện tại trước khi gọi BFS lấy đường mới.
        if (moving) {
            moveToTargetCell();
            updateAnimation();
            return;
        }

        List<int[]> path = BFS.findPathToPlayer(
                mapHash, getCurrentCol(), getCurrentRow(),
                players, TILE_SIZE, CHASE_RADIUS, true
        );

        if (!path.isEmpty()) {
            followPath(path);
        } else if (!canMoveOnFloor(x, y)) {
            escapeToFloor();
        } else {
            randomMove();
        }

        updateAnimation();
        clampToBounds();
    }

    // Lấy đường ra sàn từ BFS rồi bước theo kết quả.
    private void escapeToFloor() {
        List<int[]> path = BFS.findPathToFloor(
                mapHash, getCurrentCol(), getCurrentRow(),
                (col, row) -> canMoveOnFloor(getCellX(col), getCellY(row))
        );

        if (path.isEmpty()) return;

        // Đường chỉ có một ô nghĩa là bot cần căn lại vào ô hiện tại.
        int[] next = path.get(path.size() == 1 ? 0 : 1);
        setTargetCell(next[0], next[1]);
        moveToTargetCell();
    }

    private void updateAnimation() {
        if (++animTimer >= 10) {
            animIndex = (animIndex + 1) % 2;
            animTimer = 0;
        }
    }

    private void attackPlayer() {
        if (players == null) return;

        long now = System.currentTimeMillis();

        for (Player player : players) {
            if (player == null || !player.isSurvival()) continue;

            if (getBounds().intersects(player.getBounds())
                    && now - lastAttackTime >= attackCooldown) {
                player.takeDamage(attackPower);
                lastAttackTime = now;
                break;
            }
        }
    }



    private void randomMove() {
        movement.moveRandomly(this::canMoveOnFloor);
    }

    private void followPath(List<int[]> path) {
        if (path.size() < 2) return;

        int[] next = path.get(1);
        setTargetCell(next[0], next[1]);
        moveToTargetCell();
    }

    private void setTargetCell(int col, int row) {
        targetCol = col;
        targetRow = row;
        moving = true;
    }

    private void moveToTargetCell() {
        moving = !movement.stepToward(
                getCellX(targetCol), getCellY(targetRow), this::canMove
        );
    }

    // Khi đi ngẫu nhiên, toàn bộ hitbox phải nằm trên sàn hợp lệ.
    private boolean canMoveOnFloor(double nextX, double nextY) {
        if (!isValidMap() || hasBombAt(nextX, nextY)) return false;

        int left = (int) Math.floor(nextX / TILE_SIZE);
        int right = (int) Math.floor((nextX + width - EPSILON) / TILE_SIZE);
        int top = (int) Math.floor(nextY / TILE_SIZE);
        int bottom = (int) Math.floor((nextY + height - EPSILON) / TILE_SIZE);

        int maxRow = mapHash.length - 1;
        int maxCol = mapHash[0].length - 1;

        if (left < 1 || top < 1 || right >= maxCol || bottom >= maxRow) {
            return false;
        }

        for (int row = top; row <= bottom; row++) {
            for (int col = left; col <= right; col++) {
                if (!isWalkableFloorValue(mapHash[row][col])) {
                    return false;
                }
            }
        }

        return true;
    }

    // Khi bước theo BFS, Kondoria xuyên tường nhưng vẫn bị chặn bởi biên và bom.
    private boolean canMove(double nextX, double nextY) {
        if (!isValidMap()) return false;

        int left = (int) Math.floor(nextX / TILE_SIZE);
        int right = (int) Math.floor((nextX + width - EPSILON) / TILE_SIZE);
        int top = (int) Math.floor(nextY / TILE_SIZE);
        int bottom = (int) Math.floor((nextY + height - EPSILON) / TILE_SIZE);

        boolean inBounds = left >= 1 && top >= 1
                && right < mapHash[0].length - 1
                && bottom < mapHash.length - 1;

        return inBounds && !hasBombAt(nextX, nextY);
    }

    private boolean isValidMap() {
        return mapHash != null && mapHash.length > 0
                && mapHash[0] != null && mapHash[0].length > 0;
    }



    private void clampToBounds() {
        if (!isValidMap()) return;

        double minX = TILE_SIZE;
        double minY = TILE_SIZE;
        double maxX = (mapHash[0].length - 1) * TILE_SIZE - width;
        double maxY = (mapHash.length - 1) * TILE_SIZE - height;

        x = Math.max(minX, Math.min(x, maxX));
        y = Math.max(minY, Math.min(y, maxY));
    }

    @Override
    public void draw(Graphics2D g2d) {
        if (!survival && !deading) return;

        if (!survival) {
            Image img = deadImgs[animIndex];
            if (img != null) {
                g2d.drawImage(img, (int) x, (int) y, width, height, null);
            }
            return;
        }

        Image img = currentDirection == Direction.LEFT ? leftImg : rightImg;

        if (img != null) {
            g2d.drawImage(img, (int) x, (int) y, width, height, null);
        } else {
            g2d.setColor(Color.ORANGE);
            g2d.fillRect((int) x, (int) y, width, height);
            g2d.setColor(Color.BLACK);
            g2d.drawRect((int) x, (int) y, width, height);
        }

        drawHpBar(g2d, width, 3);
    }
}