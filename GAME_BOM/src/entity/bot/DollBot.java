package entity.bot;

import bomb.Bomb;
import entity.Player;
import entity.mob.Mob;
import utils.Direction;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.util.List;
import javax.swing.ImageIcon;

public class DollBot extends Mob {
    private static final int TILE_SIZE = 32;
    private static final int CHASE_RADIUS = 7;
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

    public DollBot(double x, double y, int width, int height,
                   int speed, int hp, int attackPower,
                   long attackCooldown, Player[] players, int[][] mapHash) {
        super(x, y, width, height, speed, 0, 0, hp, attackPower);

        this.players = players;
        this.mapHash = mapHash;
        this.attackCooldown = attackCooldown;
        this.movement = new BotMovement(this, mapHash);
        this.currentDirection = movement.getRandomDirection();

        loadImages();
    }

    public DollBot(double x, double y, int width, int height,
                   int speed, int hp, int attackPower,
                   long attackCooldown, Player targetPlayer, int[][] mapHash) {
        this(x, y, width, height, speed, hp, attackPower, attackCooldown,
                targetPlayer != null ? new Player[]{targetPlayer} : null, mapHash);
    }

    // Tải ảnh theo hướng di chuyển và các khung hình khi chết.
    private void loadImages() {
        try {
            var left = getClass().getResource("/Bot/DollBot/left.png");
            var right = getClass().getResource("/Bot/DollBot/right.png");
            var dead1 = getClass().getResource("/Bot/DollBot/dead1.png");
            var dead2 = getClass().getResource("/Bot/DollBot/dead2.png");

            leftImg = left != null ? new ImageIcon(left).getImage() : null;
            rightImg = right != null ? new ImageIcon(right).getImage() : null;
            deadImgs[0] = dead1 != null ? new ImageIcon(dead1).getImage() : null;
            deadImgs[1] = dead2 != null ? new ImageIcon(dead2).getImage() : null;
        } catch (Exception e) {
            System.err.println("Lỗi khi tải ảnh DollBot: " + e.getMessage());
        }
    }

    @Override
    public void update() {
        if (!survival) return;

        attackPlayer();

        // Hoàn thành bước hiện tại trước khi chọn lại đường đuổi.
        if (moving) {
            moveToTargetCell();
        } else if (!chasePlayer()) {
            randomMove();
        }

        animTimer++;
        if (animTimer > 10) {
            animIndex++;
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
            }
        }
    }

    // Chọn ô tiếp theo trên đường BFS, hoặc căn lại vị trí vào lưới trước.
    private boolean chasePlayer() {
        if (players == null || mapHash == null
                || mapHash.length == 0 || mapHash[0].length == 0) {
            return false;
        }

        int startCol = getCurrentCol();
        int startRow = getCurrentRow();
        if (!insideMap(startCol, startRow)) return false;

        List<int[]> path = findPathToPlayer(startCol, startRow);
        if (path.isEmpty()) return false;
        if (path.size() == 1) return true;

        double gridX = startCol * TILE_SIZE;
        double gridY = startRow * TILE_SIZE;

        if (Math.abs(x - gridX) > EPSILON || Math.abs(y - gridY) > EPSILON) {
            if (!movement.isRandomPositionValid(gridX, gridY)) return false;

            targetCol = startCol;
            targetRow = startRow;
        } else {
            int[] nextCell = path.get(1);
            targetCol = nextCell[0];
            targetRow = nextCell[1];
        }

        moving = true;
        moveToTargetCell();
        return true;
    }

    // Chọn đường BFS ngắn nhất trong các người chơi còn sống và trong tầm.
    private List<int[]> findPathToPlayer(int startCol, int startRow) {
        List<int[]> bestPath = List.of();

        for (Player player : players) {
            if (player == null || !player.isSurvival()) continue;

            int endCol = (int) ((player.getX() + player.getWidth() / 2.0) / TILE_SIZE);
            int endRow = (int) ((player.getY() + player.getHeight() / 2.0) / TILE_SIZE);

            if (!insideMap(endCol, endRow)
                    || Math.abs(endCol - startCol) > CHASE_RADIUS
                    || Math.abs(endRow - startRow) > CHASE_RADIUS) {
                continue;
            }

            List<int[]> path = movement.findPath(
                    startCol, startRow, endCol, endRow, this::canVisit
            );

            if (!path.isEmpty() && (bestPath.isEmpty() || path.size() < bestPath.size())) {
                bestPath = path;
            }
        }

        return bestPath;
    }

    private void moveToTargetCell() {
        moving = !movement.stepToward(
                targetCol * TILE_SIZE, targetRow * TILE_SIZE,
                movement::isRandomPositionValid
        );
    }

    // BFS xét địa hình cố định. Bom vẫn chặn bước di chuyển thật.
    private boolean canVisit(int col, int row) {
        if (!insideMap(col, row)) return false;

        int tile = mapHash[row][col];
        return tile == Bomb.TILE_EMPTY
                || tile == Bomb.TILE_BOMB_PLAYER_ON
                || tile == Bomb.TILE_BOMB_SOLID;
    }

    private boolean insideMap(int col, int row) {
        return row >= 1 && row < mapHash.length - 1
                && col >= 1 && col < mapHash[0].length - 1;
    }

    private int getCurrentCol() {
        return (int) ((x + width / 2.0) / TILE_SIZE);
    }

    private int getCurrentRow() {
        return (int) ((y + height / 2.0) / TILE_SIZE);
    }

    private void randomMove() {
        movement.moveRandomly(movement::isRandomPositionValid);
    }

    @Override
    public void draw(Graphics2D g2d) {
        if (!survival && !deading) return;

        if (!survival) {
            Image deadImg = deadImgs[animIndex % deadImgs.length];
            if (deadImg != null) {
                g2d.drawImage(deadImg, (int) x, (int) y, width, height, null);
            }
            return;
        }

        Image currentImg = currentDirection == Direction.LEFT
                ? (leftImg != null ? leftImg : rightImg)
                : (rightImg != null ? rightImg : leftImg);

        if (currentImg != null) {
            g2d.drawImage(currentImg, (int) x, (int) y, width, height, null);
        } else {
            g2d.setColor(new Color(219, 112, 147));
            g2d.fillRect((int) x, (int) y, width, height);
            g2d.setColor(Color.BLACK);
            g2d.drawRect((int) x, (int) y, width, height);
        }

        drawHpBar(g2d, width, 3);
    }
}