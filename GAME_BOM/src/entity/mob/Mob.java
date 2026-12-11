package entity.mob;

import utils.Direction;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Image;
public abstract class Mob {
    protected double x;
    protected double y;
    protected int width;
    protected int height;
    protected int CHASE_RADIUS;
    protected static final int DEATH_FRAME_TICKS = 4;
    private int deathAnimationTicks;

    protected boolean survival;
    protected boolean deading;

    protected int speed;
    protected int power;
    protected int bombLimit;

    protected int hp;
    protected int maxHp;
    protected int attackPower;

    protected Direction currentDirection;

    protected long lastAttackTime = 0;
    protected long attackCooldown = 1000;

    protected Mob(double x, double y, int width, int height,
                  int speed, int power, int bombLimit, int hp, int attackPower) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.speed = speed;
        this.power = power;
        this.bombLimit = bombLimit;

        this.hp = Math.max(0, hp);
        this.maxHp = Math.max(0, hp);
        this.attackPower = attackPower;

        this.survival = hp > 0;
        this.deading = false;
        this.currentDirection = Direction.DOWN;
    }

    public abstract void update();

    public abstract void draw(Graphics2D g2d);
    protected int deathAnimationDuration() {
        return 0;
    }

    public final boolean isDeathAnimationPlaying() {
        return !survival && deading && deathAnimationTicks < deathAnimationDuration();
    }

    // Trả về true ở tick đầu để GamePanel phát âm thanh đúng một lần.
    public final boolean advanceDeathAnimation() {
        if (!isDeathAnimationPlaying()) return false;

        boolean firstTick = deathAnimationTicks == 0;
        deathAnimationTicks++;
        return firstTick;
    }

    protected final float deathAnimationProgress() {
        return (float) deathAnimationTicks / deathAnimationDuration();
    }

    protected final void drawDeathFrames(Graphics2D g2d, Image[] frames) {
        if (!isDeathAnimationPlaying()) return;

        Image frame = frames[deathAnimationTicks / DEATH_FRAME_TICKS];
        if (frame != null) {
            g2d.drawImage(frame, (int) x, (int) y, width, height, null);
        }
    }
    protected void drawHpBar(Graphics2D g2d, int barWidth, int barHeight) {
        int maxHealth = Math.max(1, getMaxHp());
        int currentHealth = Math.max(0, Math.min(hp, maxHealth));

        int gap = 1;
        int cellWidth = Math.max(2, (barWidth - (maxHealth - 1) * gap) / maxHealth);
        int totalWidth = maxHealth * cellWidth + (maxHealth - 1) * gap;

        // Căn giữa thanh máu theo nhân vật, kể cả khi thanh rộng hơn sprite.
        int barX = (int) x + (width - totalWidth) / 2;
        int barY = (int) y - barHeight - 4;

        g2d.setColor(Color.BLACK);
        g2d.fillRect(barX - 1, barY - 1, totalWidth + 2, barHeight + 2);

        Color lostHealthColor = new Color(100, 0, 0);

        for (int i = 0; i < maxHealth; i++) {
            int cellX = barX + i * (cellWidth + gap);
            g2d.setColor(i < currentHealth ? Color.GREEN : lostHealthColor);
            g2d.fillRect(cellX, barY, cellWidth, barHeight);
        }
    }

    public void takeDamage(int damage) {
        if (!survival || damage <= 0) return;

        hp = Math.max(0, hp - damage);
        if (hp == 0) {
            survival = false;
            deading = true;
        }
    }

    public void heal(int amount) {
        if (!survival || amount <= 0) return;
        hp = Math.min(maxHp, hp + amount);
    }

    public int getHp() {
        return hp;
    }

    public void setHp(int hp) {
        this.hp = Math.max(0, Math.min(maxHp, hp));

        if (this.hp == 0) {
            survival = false;
            deading = true;
        }
    }

    public int getMaxHp() {
        return maxHp;
    }

    public int getAttackPower() {
        return attackPower;
    }

    public void setAttackPower(int attackPower) {
        this.attackPower = attackPower;
    }

    public Rectangle getBounds() {
        return new Rectangle((int) x, (int) y, width, height);
    }

    public double getX() {
        return x;
    }

    public void setX(double x) {
        this.x = x;
    }

    public double getY() {
        return y;
    }

    public void setY(double y) {
        this.y = y;
    }

    public void setLocation(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public boolean isSurvival() {
        return survival;
    }

    public int getSpeed() {
        return speed;
    }

    public void setSpeed(int speed) {
        this.speed = speed;
    }

    public int getPower() {
        return power;
    }

    public void setPower(int power) {
        this.power = power;
    }

    public int getBombLimit() {
        return bombLimit;
    }

    public void setBombLimit(int bombLimit) {
        this.bombLimit = bombLimit;
    }

    public void setCurrentDirection(Direction currentDirection) {
        this.currentDirection = currentDirection;
    }

    public long getAttackCooldown() {
        return attackCooldown;
    }

    public void setCHASE_RADIUS(int a){
        this.CHASE_RADIUS=a;
    }
}