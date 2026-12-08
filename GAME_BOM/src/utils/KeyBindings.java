package utils;

import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;

public final class KeyBindings {
    public enum Action {
        UP, DOWN, LEFT, RIGHT, BOMB, REVIVE
    }

    private static final Path FILE = Path.of("controls.properties");

    private static final int[][] DEFAULTS = {
            {KeyEvent.VK_W, KeyEvent.VK_S, KeyEvent.VK_A, KeyEvent.VK_D,
                    KeyEvent.VK_SPACE, KeyEvent.VK_E},
            {KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT,
                    KeyEvent.VK_ENTER, KeyEvent.VK_P}
    };

    private final int[][] keys = {DEFAULTS[0].clone(), DEFAULTS[1].clone()};

    public int getKey(int player, Action action) {
        return keys[player - 1][action.ordinal()];
    }

    public Action getAction(int player, int keyCode) {
        for (Action action : Action.values()) {
            if (getKey(player, action) == keyCode) return action;
        }
        return null;
    }

    // Kiểm tra trùng trên cả hai bộ phím. Escape dành cho lưu và thoát.
    public boolean setKey(int player, Action action, int keyCode) {
        if (!isAllowed(keyCode)) return false;

        for (int otherPlayer = 1; otherPlayer <= keys.length; otherPlayer++) {
            Action existing = getAction(otherPlayer, keyCode);

            if (existing != null && (otherPlayer != player || existing != action)) {
                return false;
            }
        }

        keys[player - 1][action.ordinal()] = keyCode;
        return true;
    }

    public void reset() {
        for (int i = 0; i < keys.length; i++) {
            System.arraycopy(DEFAULTS[i], 0, keys[i], 0, keys[i].length);
        }
    }

    public static KeyBindings load() {
        KeyBindings bindings = new KeyBindings();
        if (!Files.isRegularFile(FILE)) return bindings;

        Properties properties = new Properties();
        Set<Integer> used = new HashSet<>();

        try (var input = Files.newInputStream(FILE)) {
            properties.load(input);

            for (int player = 1; player <= bindings.keys.length; player++) {
                for (Action action : Action.values()) {
                    int code = Integer.parseInt(properties.getProperty(property(player, action)));

                    if (!isAllowed(code) || !used.add(code)) {
                        return new KeyBindings();
                    }

                    bindings.keys[player - 1][action.ordinal()] = code;
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Không đọc được cấu hình phím: " + e.getMessage());
            return new KeyBindings();
        }

        return bindings;
    }

    public void save() throws IOException {
        Properties properties = new Properties();

        for (int player = 1; player <= keys.length; player++) {
            for (Action action : Action.values()) {
                properties.setProperty(
                        property(player, action), String.valueOf(getKey(player, action))
                );
            }
        }

        // Ghi hoàn chỉnh ra tệp tạm trước khi thay cấu hình cũ.
        Path destination = FILE.toAbsolutePath();
        Path temp = Files.createTempFile(destination.getParent(), "controls-", ".tmp");

        try {
            try (var output = Files.newOutputStream(temp)) {
                properties.store(output, "Bomberman controls");
            }

            try {
                Files.move(temp, destination, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static String property(int player, Action action) {
        return "P" + player + "." + action.name();
    }

    private static boolean isAllowed(int code) {
        return code > KeyEvent.VK_UNDEFINED
                && code != KeyEvent.VK_ESCAPE
                && code != KeyEvent.VK_ALT
                && code != KeyEvent.VK_ALT_GRAPH
                && code != KeyEvent.VK_CONTROL
                && code != KeyEvent.VK_META
                && code != KeyEvent.VK_SHIFT
                && code != KeyEvent.VK_TAB;
    }
}