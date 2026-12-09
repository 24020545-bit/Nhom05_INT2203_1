package entity.bot;

import entity.mob.Mob;
import utils.Direction;
import utils.RandomMovement;

import java.util.function.BiPredicate;

final class BotMovement {
    private static final double EPSILON = 0.01;

    private final Mob bot;
    private final RandomMovement randomMovement;

    BotMovement(Mob bot, int[][] grid) {
        this.bot = bot;
        randomMovement = new RandomMovement(
                bot.getX(), bot.getY(), bot.getWidth(), bot.getHeight(),
                bot.getSpeed(), grid
        );
    }

    boolean isRandomPositionValid(double x, double y) {
        return randomMovement.isValidPosition(x, y);
    }

    Direction getRandomDirection() {
        return randomMovement.getCurrentDirection();
    }

    // Kiểm tra bước ngẫu nhiên trước khi cập nhật vị trí bot.
    void moveRandomly(BiPredicate<Double, Double> canMove) {
        randomMovement.update(bot.getX(), bot.getY());

        double x = randomMovement.getX();
        double y = randomMovement.getY();

        if (canMove.test(x, y)) {
            bot.setLocation(x, y);
        }

        bot.setCurrentDirection(randomMovement.getCurrentDirection());
    }

    // Trả về true khi tới ô đích hoặc bước hiện tại bị chặn.
    boolean stepToward(double targetX, double targetY,
                       BiPredicate<Double, Double> canMove) {
        double x = bot.getX();
        double y = bot.getY();
        double dx = targetX - x;
        double dy = targetY - y;

        double nextX = x;
        double nextY = y;
        Direction direction;

        if (Math.abs(dx) > EPSILON) {
            nextX += Math.copySign(Math.min(bot.getSpeed(), Math.abs(dx)), dx);
            direction = dx > 0 ? Direction.RIGHT : Direction.LEFT;
        } else if (Math.abs(dy) > EPSILON) {
            nextY += Math.copySign(Math.min(bot.getSpeed(), Math.abs(dy)), dy);
            direction = dy > 0 ? Direction.DOWN : Direction.UP;
        } else {
            bot.setLocation(targetX, targetY);
            return true;
        }

        bot.setCurrentDirection(direction);

        // Khi bị cản, giữ nguyên vị trí để tick sau bot chọn lại đường.
        if (!canMove.test(nextX, nextY)) {
            return true;
        }

        bot.setLocation(nextX, nextY);

        return Math.abs(targetX - nextX) <= EPSILON
                && Math.abs(targetY - nextY) <= EPSILON;
    }
}