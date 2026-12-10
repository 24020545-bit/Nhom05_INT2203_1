package entity;

import bomb.Bomb;
import entity.mob.Mob;
import utils.Direction;
import utils.SoundManager;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.util.ArrayList;
import java.util.List;
import javax.swing.ImageIcon;

public class Player extends Mob {
    private static final int TILE_SIZE = 32;
    private static final int PLAYER_WIDTH = 20;
    private static final int PLAYER_HEIGHT = 28;

    private boolean goUp, goDown, goLeft, goRight;
    private final int[][] mapHash;

    // Mỗi người chơi quản lý riêng số bom mình đã đặt.
    private final List<Bomb> myBombs = new ArrayList<>();

    private final Image[] downImgs = new Image[4];
    private final Image[] upImgs = new Image[4];
    private final Image[] leftImgs = new Image[4];
    private final Image[] rightImgs = new Image[4];
    private final Image[] dead = new Image[3];

    private int animIndex;
    private int animTimer;
    private String playerName = "Player";

    public Player(double startX, double startY, int[][] mapHash) {
        super(startX, startY, PLAYER_WIDTH, PLAYER_HEIGHT, 3, 1, 2, 10, 1);
        this.mapHash = mapHash;
        loadImages();
    }

    public void setPlayerName(String playerName) {
        this.playerName = playerName;
    }

    // Tải ảnh theo hướng di chuyển và ảnh khi chết.
    private void loadImages() {
        String basePath = "/PlayerImage/";

        for (int i = 0; i < 4; i++) {
            downImgs[i] = loadImage(basePath + "d" + (i + 1) + ".png");
            upImgs[i] = loadImage(basePath + "u" + (i + 1) + ".png");
            leftImgs[i] = loadImage(basePath + "l" + (i + 1) + ".png");
            rightImgs[i] = loadImage(basePath + "r" + (i + 1) + ".png");
        }

        for (int i = 0; i < 3; i++) {
            dead[i] = loadImage(basePath + "dead" + (i + 1) + ".png");
        }
    }

    private Image loadImage(String path) {
        var url = getClass().getResource(path);
        if (url == null) {
            System.err.println("Không tìm thấy ảnh player: " + path);
            return null;
        }
        return new ImageIcon(url).getImage();
    }

    @Override
    public void draw(Graphics2D g2d) {
        if (!survival) {
            Image deadImg = dead[Math.min(animIndex, dead.length - 1)];
            if (deadImg != null) {
                g2d.drawImage(deadImg, (int) x, (int) y, width, height, null);
            }
            return;
        }

        Image currentImg = switch (currentDirection) {
            case UP -> upImgs[animIndex % upImgs.length];
            case LEFT -> leftImgs[animIndex % leftImgs.length];
            case RIGHT -> rightImgs[animIndex % rightImgs.length];
            default -> downImgs[animIndex % downImgs.length];
        };

        if (currentImg != null) {
            g2d.drawImage(currentImg, (int) x, (int) y, width, height, null);
        } else {
            g2d.setColor(Color.RED);
            g2d.fillRect((int) x, (int) y, width, height);
        }

        g2d.setFont(new Font("Arial", Font.BOLD, 13));
        g2d.setColor(Color.YELLOW);
        g2d.drawString(playerName, (int) x - 2, (int) y - 12);
        drawHpBar(g2d, width, 4);
    }

    // Vẽ đồng hồ đếm ngược hồi sinh ngay phía trên đầu khi người chơi đang nằm xuống.
    public void drawReviveCountdown(Graphics2D g2d, long reviveAtNanos, long reviveDurationNanos) {
        if (survival || reviveAtNanos == 0L || reviveDurationNanos <= 0L) return;

        long remainingNanos = Math.max(0L, reviveAtNanos - System.nanoTime());
        double progress = Math.min(1.0, 1.0 - (double) remainingNanos / reviveDurationNanos);
        double remainingSec = remainingNanos / 1_000_000_000.0;

        int barW = 28;
        int barH = 5;
        int barX = (int) x + (width - barW) / 2;
        int barY = Math.max(14, (int) y - 10);

        g2d.setColor(Color.DARK_GRAY);
        g2d.fillRect(barX, barY, barW, barH);

        g2d.setColor(Color.GREEN);
        g2d.fillRect(barX, barY, (int) (barW * progress), barH);

        g2d.setColor(Color.YELLOW);
        g2d.setFont(new Font("Arial", Font.BOLD, 11));
        g2d.drawString(String.format("%.1fs", remainingSec), barX, barY - 2);
    }

    // GamePanel đổi mã phím thành hướng trước khi gọi Player.
    public void setMoving(Direction direction, boolean pressed) {
        switch (direction) {
            case UP -> goUp = pressed;
            case DOWN -> goDown = pressed;
            case LEFT -> goLeft = pressed;
            case RIGHT -> goRight = pressed;
        }

        if (!goUp && !goDown && !goLeft && !goRight) {
            animIndex = 0;
        }
    }

    public void clearMovement() {
        goUp = goDown = goLeft = goRight = false;
        animIndex = 0;
        animTimer = 0;
    }

    // Chỉ hồi sinh tại chỗ khi toàn bộ hitbox nằm trên sàn, tránh tường và bom.
    public boolean revive() {
        if (survival || mapHash == null || mapHash.length == 0) return false;

        int left = (int) Math.floor(x / TILE_SIZE);
        int right = (int) Math.floor((x + width - 1) / TILE_SIZE);
        int top = (int) Math.floor(y / TILE_SIZE);
        int bottom = (int) Math.floor((y + height - 1) / TILE_SIZE);

        if (top < 0 || bottom >= mapHash.length || left < 0) return false;

        for (int row = top; row <= bottom; row++) {
            if (right >= mapHash[row].length) return false;

            for (int col = left; col <= right; col++) {
                int tile = mapHash[row][col];
                if (tile != 0 && (tile < 5 || tile > 9)) return false;
            }
        }

        hp = Math.max(1, maxHp / 4);
        survival = true;
        deading = false;
        clearMovement();
        return true;
    }

    // Kiểm tra xem có đứng cạnh xác player khác không
    public boolean isNearCorpse(Player fallen, int proximityPx) {
        if (fallen == null || !this.survival || fallen.survival) return false;

        double myCenterX = this.x + this.width / 2.0;
        double myCenterY = this.y + this.height / 2.0;
        double fallenCenterX = fallen.x + fallen.width / 2.0;
        double fallenCenterY = fallen.y + fallen.height / 2.0;

        double dx = Math.abs(myCenterX - fallenCenterX);
        double dy = Math.abs(myCenterY - fallenCenterY);

        return dx <= proximityPx && dy <= proximityPx;
    }

    // Kiểm tra các ô chạm vào hộp va chạm ở vị trí tiếp theo.
    private boolean isValidPosition(double nextX, double nextY) {
        if (mapHash == null) return true;

        int padding = 3;
        int leftTile = (int) ((nextX + padding) / TILE_SIZE);
        int rightTile = (int) ((nextX + width - padding - 1) / TILE_SIZE);
        int topTile = (int) ((nextY + padding) / TILE_SIZE);
        int bottomTile = (int) ((nextY + height - 1) / TILE_SIZE);

        try {
            return isWalkable(mapHash[topTile][leftTile])
                    && isWalkable(mapHash[topTile][rightTile])
                    && isWalkable(mapHash[bottomTile][leftTile])
                    && isWalkable(mapHash[bottomTile][rightTile]);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isWalkable(int tileValue) {
        return tileValue == 0 || tileValue == 3 || (tileValue >= 5 && tileValue <= 9);
    }

    @Override
    public void update() {
        if (!survival) return;

        myBombs.removeIf(bomb -> !bomb.isActive());
        boolean isMoving = false;

        if (goLeft) {
            currentDirection = Direction.LEFT;
            isMoving = true;
            moveWithSlide(-speed, 0);
        } else if (goRight) {
            currentDirection = Direction.RIGHT;
            isMoving = true;
            moveWithSlide(speed, 0);
        }

        if (goUp) {
            currentDirection = Direction.UP;
            isMoving = true;
            moveWithSlide(0, -speed);
        } else if (goDown) {
            currentDirection = Direction.DOWN;
            isMoving = true;
            moveWithSlide(0, speed);
        }

        if (isMoving) {
            animTimer++;
            if (animTimer > 8) {
                animIndex = (animIndex + 1) % 4;
                animTimer = 0;
            }
        }
    }

    // Bước từng pixel. Khi bị cản, thử lệch một pixel để lách góc.
    private void moveWithSlide(int dx, int dy) {
        int steps = Math.max(Math.abs(dx), Math.abs(dy));
        int stepX = Integer.compare(dx, 0);
        int stepY = Integer.compare(dy, 0);

        for (int i = 0; i < steps; i++) {
            if (isValidPosition(x + stepX, y + stepY)) {
                x += stepX;
                y += stepY;
            } else {
                if (stepX != 0) {
                    if (isValidPosition(x + stepX, y - 1)) {
                        y -= 1;
                        x += stepX;
                    } else if (isValidPosition(x + stepX, y + 1)) {
                        y += 1;
                        x += stepX;
                    }
                } else if (stepY != 0) {
                    if (isValidPosition(x - 1, y + stepY)) {
                        x -= 1;
                        y += stepY;
                    } else if (isValidPosition(x + 1, y + stepY)) {
                        x += 1;
                        y += stepY;
                    }
                }

                break;
            }
        }
    }

    // Căn bom vào ô lưới và tránh đặt trùng ô đã có bom.
    public void dropBomb(int[][] mapHash, List<Bomb> globalBombList) {
        myBombs.removeIf(bomb -> !bomb.isActive());

        if (myBombs.size() < getBombLimit()) {
            int bombX = (int) ((x + width / 2.0) / TILE_SIZE) * TILE_SIZE;
            int bombY = (int) ((y + height / 2.0) / TILE_SIZE) * TILE_SIZE;

            boolean alreadyHasBomb = globalBombList.stream()
                    .anyMatch(bomb -> bomb.isActive()
                            && (int) bomb.getBounds().getX() == bombX
                            && (int) bomb.getBounds().getY() == bombY);

            if (!alreadyHasBomb) {
                Bomb newBomb = new Bomb(
                        bombX, bombY, mapHash, globalBombList, power, attackPower
                );
                globalBombList.add(newBomb);
                myBombs.add(newBomb);
                SoundManager.playSoundEffect("/audio/putbomb.wav");
            }
        }
    }
}