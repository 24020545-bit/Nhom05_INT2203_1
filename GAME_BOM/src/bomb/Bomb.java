package bomb;

import entity.Player;
import entity.mob.Mob;
import entity.mob.Mobs;
import utils.SoundManager;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.net.URL;
import java.util.List;
import javax.swing.ImageIcon;

public class Bomb {
    // ==================== HẰNG SỐ & TRẠNG THÁI BẢN ĐỒ ====================
    // Trạng thái ô bản đồ
    public static final int TILE_EMPTY = 0;
    public static final int TILE_BRICK = 1;
    public static final int TILE_BOMB_PLAYER_ON = 3;
    public static final int TILE_BOMB_SOLID = 4;
    private boolean hasBecomeSolid = false;

    // Cấu hình bom
    private static final int TILE_SIZE = 32;
    private static final int FUSE_TIME = 70;
    private static final int EXPLOSION_TIME = 20;
    private static final int DAMAGE_INTERVAL = 15;
    private static final int ANIMATION_INTERVAL = 6;

    // ==================== THUỘC TÍNH BOM & HÌNH ẢNH ====================
    private final double x;
    private final double y;
    private final int[][] mapHash;
    private final List<Bomb> globalBombs;
    private final int explosionRange;
    private final int damage;

    // Bộ đếm thời gian
    private int fuseTimer = 0;
    private int explodeTimer = 0;

    // Trạng thái bom
    private boolean exploded = false;
    private boolean active = true;

    // Phạm vi lửa
    private int flameLeft = 0;
    private int flameRight = 0;
    private int flameUp = 0;
    private int flameDown = 0;

    // Hình ảnh bom
    private final Image[] bombImages = new Image[5];
    private int animIndex = 0;
    private int animTimer = 0;

    // Hình ảnh lửa
    private Image flameMid;
    private Image flameHorizontal;
    private Image flameVertical;
    private Image flameTop;
    private Image flameBot;
    private Image flameLeftImg;
    private Image flameRightImg;

    // ==================== KHỞI TẠO ====================
    // Khởi tạo bom và tải hình ảnh
    public Bomb(double x, double y, int[][] mapHash, List<Bomb> globalBombs, int explosionRange, int damage) {
        this.x = Math.floorDiv((int) x, TILE_SIZE) * TILE_SIZE;
        this.y = Math.floorDiv((int) y, TILE_SIZE) * TILE_SIZE;
        this.mapHash = mapHash;
        this.globalBombs = globalBombs;
        this.explosionRange = explosionRange;
        this.damage = damage;

        loadImages();
        updateMapHash(TILE_BOMB_PLAYER_ON);
    }

    // ==================== VÒNG ĐỜI: CẬP NHẬT & VẼ ====================
    // Cập nhật trạng thái bom
    public void update() {
        if (!active) return;
        animTimer++;
        if (animTimer >= ANIMATION_INTERVAL) {
            animIndex = (animIndex + 1) % bombImages.length;
            animTimer = 0;
        }
        if (!exploded) {
            if (!hasBecomeSolid && !isPlayerStandingOnThisTile(getTileX(), getTileY())) {
                updateMapHash(TILE_BOMB_SOLID);
                hasBecomeSolid = true;
            }
            fuseTimer++;
            if (fuseTimer >= FUSE_TIME) {
                explode();
            }
        } else {
            explodeTimer++;
            checkFlameDamage();
            if (explodeTimer >= EXPLOSION_TIME) {
                clearBombFromMapHash();
                active = false;
            }
        }
    }

    // Vẽ bom và hiệu ứng nổ
    public void draw(Graphics2D g2d) {
        if (!active) return;
        int ix = (int) x;
        int iy = (int) y;
        if (!exploded) {
            if (bombImages[animIndex] != null) {
                g2d.drawImage(bombImages[animIndex], ix, iy, TILE_SIZE, TILE_SIZE, null);
            } else {
                g2d.setColor(Color.DARK_GRAY);
                g2d.fillOval(ix + 4, iy + 4, 24, 24);
            }
        } else {
            drawFlameTile(g2d, flameMid, ix, iy);
            for (int i = 1; i <= flameRight; i++) {
                Image image = (i == flameRight) ? flameRightImg : flameHorizontal;
                drawFlameTile(g2d, image, ix + i * TILE_SIZE, iy);
            }
            for (int i = 1; i <= flameLeft; i++) {
                Image image = (i == flameLeft) ? flameLeftImg : flameHorizontal;
                drawFlameTile(g2d, image, ix - i * TILE_SIZE, iy);
            }
            for (int i = 1; i <= flameDown; i++) {
                Image image = (i == flameDown) ? flameBot : flameVertical;
                drawFlameTile(g2d, image, ix, iy + i * TILE_SIZE);
            }
            for (int i = 1; i <= flameUp; i++) {
                Image image = (i == flameUp) ? flameTop : flameVertical;
                drawFlameTile(g2d, image, ix, iy - i * TILE_SIZE);
            }
        }
    }

    // Vẽ một ô lửa
    private void drawFlameTile(Graphics2D g2d, Image image, int drawX, int drawY) {
        if (image != null) {
            g2d.drawImage(image, drawX, drawY, TILE_SIZE, TILE_SIZE, null);
        } else {
            g2d.setColor(Color.ORANGE);
            g2d.fillRect(drawX, drawY, TILE_SIZE, TILE_SIZE);
        }
    }

    // ==================== XỬ LÝ NỔ, PHẠM VI LỬA & SÁT THƯƠNG ====================
    // Kích nổ bom ngay lập tức
    public void triggerExplosion() {
        if (!exploded && active) {
            explode();
        }
    }

    // Xử lý quá trình phát nổ
    private void explode() {
        if (exploded || !active) return;
        exploded = true;
        explodeTimer = 0;
        calculateFlameRange();
        clearBombFromMapHash();
        SoundManager.playSoundEffect("/audio/boom.wav");
    }

    // Tính phạm vi lửa bốn hướng
    private void calculateFlameRange() {
        flameRight = calculateFlameInDirection(1, 0);
        flameLeft = calculateFlameInDirection(-1, 0);
        flameUp = calculateFlameInDirection(0, -1);
        flameDown = calculateFlameInDirection(0, 1);
    }

    // Tính phạm vi lửa theo một hướng
    private int calculateFlameInDirection(int dx, int dy) {
        int tileX = getTileX();
        int tileY = getTileY();
        int flameLength = 0;
        for (int i = 1; i <= explosionRange; i++) {
            int targetX = tileX + dx * i;
            int targetY = tileY + dy * i;
            if (isOutsideMap(targetX, targetY)) {
                break;
            }
            checkAndTriggerOtherBomb(targetX, targetY);
            int tileVal = mapHash[targetY][targetX];
            if (canFlamePassThrough(tileVal)) {
                flameLength++;
            } else {
                if (tileVal == TILE_BRICK) {
                    flameLength++;
                    mapHash[targetY][targetX] = TILE_EMPTY;
                }
                break;
            }
        }
        return flameLength;
    }

    // Kiểm tra lửa có thể đi qua ô
    private boolean canFlamePassThrough(int tileVal) {
        return tileVal == TILE_EMPTY
                || tileVal == TILE_BOMB_PLAYER_ON
                || tileVal == TILE_BOMB_SOLID
                || (tileVal >= 5 && tileVal <= 9);
    }

    // Kích nổ bom khác trong phạm vi lửa
    private void checkAndTriggerOtherBomb(int targetTileX, int targetTileY) {
        if (globalBombs == null) return;
        for (Bomb bomb : globalBombs) {
            if (bomb == this || !bomb.isActive() || bomb.isExploded()) {
                continue;
            }
            if (bomb.getTileX() == targetTileX && bomb.getTileY() == targetTileY) {
                bomb.triggerExplosion();
            }
        }
    }

    // Kiểm tra va chạm và gây sát thương
    private void checkFlameDamage() {
        if (explodeTimer % DAMAGE_INTERVAL != 0) {
            return;
        }
        Rectangle bombCenterRect = getBounds();
        for (Mob mob : Mobs.MOBS) {
            if (!mob.isSurvival()) continue;
            Rectangle mobBounds = mob.getBounds();
            boolean hit = mobBounds.intersects(bombCenterRect);
            if (!hit && flameRight>0) {
                hit = mobBounds.intersects(new Rectangle((int) x + TILE_SIZE, (int) y, flameRight * TILE_SIZE, TILE_SIZE));
            }
            if (!hit && flameLeft>0) {
                hit = mobBounds.intersects(new Rectangle((int) x - flameLeft * TILE_SIZE, (int) y, flameLeft * TILE_SIZE, TILE_SIZE));
            }
            if (!hit && flameUp>0) {
                hit = mobBounds.intersects(new Rectangle((int) x, (int) y - flameUp * TILE_SIZE, TILE_SIZE, flameUp * TILE_SIZE));
            }
            if (!hit && flameDown>0) {
                hit = mobBounds.intersects(new Rectangle((int) x, (int) y + TILE_SIZE, TILE_SIZE, flameDown * TILE_SIZE));
            }
            if (hit) {
                mob.takeDamage(damage);
            }
        }
    }

    // ==================== BẢN ĐỒ, TỌA ĐỘ & VA CHẠM ====================
    // Kiểm tra người chơi có đứng trên bom
    private boolean isPlayerStandingOnThisTile(int bombTileX, int bombTileY) {
        Rectangle bombTileBounds = new Rectangle(bombTileX * TILE_SIZE, bombTileY * TILE_SIZE, TILE_SIZE, TILE_SIZE);
        for (Mob mob : Mobs.MOBS) {
            if (mob instanceof Player && mob.isSurvival()) {
                if (mob.getBounds().intersects(bombTileBounds)) {
                    return true;
                }
            }
        }
        return false;
    }

    // Cập nhật trạng thái ô bom
    private void updateMapHash(int value) {
        int tileX = getTileX();
        int tileY = getTileY();
        if (isOutsideMap(tileX, tileY)) return;
        int currentValue = mapHash[tileY][tileX];
        if (currentValue == TILE_EMPTY || currentValue == TILE_BOMB_PLAYER_ON || currentValue == TILE_BOMB_SOLID) {
            mapHash[tileY][tileX] = value;
        }
    }

    // Xóa trạng thái bom khỏi bản đồ
    private void clearBombFromMapHash() {
        int tileX = getTileX();
        int tileY = getTileY();
        if (isOutsideMap(tileX, tileY)) return;
        int currentValue = mapHash[tileY][tileX];
        if (currentValue == TILE_BOMB_PLAYER_ON || currentValue == TILE_BOMB_SOLID) {
            mapHash[tileY][tileX] = TILE_EMPTY;
        }
    }

    // Kiểm tra tọa độ trong bản đồ
    private boolean isOutsideMap(int tileX, int tileY) {
        return tileY < 0 || tileY >= mapHash.length
                || tileX < 0 || tileX >= mapHash[0].length;
    }

    // ==================== TẢI HÌNH ẢNH ====================
    // Tải hình ảnh bom và lửa
    private void loadImages() {
        for (int i = 0; i < bombImages.length; i++) {
            bombImages[i] = loadImageSafely("/BombImage/bom" + (i + 1) + ".png");
        }
        flameMid = loadImageSafely("/BombImage/flame_mid.png");
        flameHorizontal = loadImageSafely("/BombImage/flame_h.png");
        flameVertical = loadImageSafely("/BombImage/flame_v.png");
        flameTop = loadImageSafely("/BombImage/flame_top.png");
        flameBot = loadImageSafely("/BombImage/flame_bot.png");
        flameLeftImg = loadImageSafely("/BombImage/flame_left.png");
        flameRightImg = loadImageSafely("/BombImage/flame_right.png");
    }

    // Tải ảnh an toàn
    private Image loadImageSafely(String path) {
        URL url = getClass().getResource(path);
        if (url == null) {
            System.err.println("Không tìm thấy tệp ảnh: " + path);
            return null;
        }
        return new ImageIcon(url).getImage();
    }

    // ==================== GETTER & SETTER ====================
    // Lấy vùng va chạm của bom
    public Rectangle getBounds() {
        return new Rectangle((int) x, (int) y, TILE_SIZE, TILE_SIZE);
    }

    // Lấy cột của bom
    private int getTileX() {
        return (int) (x / TILE_SIZE);
    }

    // Lấy hàng của bom
    private int getTileY() {
        return (int) (y / TILE_SIZE);
    }

    // Kiểm tra bom còn hoạt động
    public boolean isActive() {
        return active;
    }

    // Kiểm tra bom đã nổ
    public boolean isExploded() {
        return exploded;
    }
}