package utils;

import javafx.application.Platform;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;

import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.BooleanControl;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import javax.swing.event.SwingPropertyChangeSupport;
import java.beans.PropertyChangeListener;
import java.io.FileNotFoundException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.prefs.Preferences;

public final class SoundManager {
    private static final String MENU_TRACK = "/audio/homestart.wav";

    private static final List<String> GAME_TRACKS = List.of(
            "/audio/Hold up.mp3",
            "/audio/Godzilla.mp3",
            "/audio/You Need To Calm Down.mp3",
            "/audio/Wildest Dreams.mp3",
            "/audio/Dưới tán thông.mp3",
            "/audio/Cung Trăng.mp3",
            "/audio/What's this.mp3"
    );

    private static final ExecutorService AUDIO_WORKER =
            Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "bomberman-audio");
                thread.setDaemon(true);
                return thread;
            });

    private static final Preferences SETTINGS =
            Preferences.userNodeForPackage(SoundManager.class).node("audio");

    private static final SwingPropertyChangeSupport MUSIC_EVENTS =
            new SwingPropertyChangeSupport(SoundManager.class, true);

    private static volatile int musicVolume =
            clampVolume(SETTINGS.getInt("music", 25));
    private static volatile int effectsVolume =
            clampVolume(SETTINGS.getInt("effects", 100));

    private static volatile boolean musicPaused;
    private static volatile boolean fxStarted;
    private static volatile String musicTitle;
    private static volatile Runnable nextMusicAction;

    // Chỉ luồng JavaFX truy cập player nhạc nền.
    private static MediaPlayer musicPlayer;
    private static String currentTrack;

//    private SoundManager() {
//    }

    public static void playMenuMusic() {
        playMusic(List.of(MENU_TRACK));
    }

    public static void playGameMusic() {
        playMusic(GAME_TRACKS);
    }

    public static String getMusicTitle() {
        return musicTitle;
    }

    public static boolean isMusicPaused() {
        return musicPaused;
    }

    public static boolean hasNextTrack() {
        return nextMusicAction != null;
    }

    public static void playNextTrack() {
        Runnable next = nextMusicAction;
        if (next != null) {
            Platform.runLater(next);
        }
    }

    public static void addMusicListener(PropertyChangeListener listener) {
        MUSIC_EVENTS.addPropertyChangeListener(listener);
    }

    public static void setMusicPaused(boolean paused) {
        boolean previous = musicPaused;
        musicPaused = paused;

        if (fxStarted) {
            Platform.runLater(SoundManager::syncMusicPlayback);
        }

        MUSIC_EVENTS.firePropertyChange("musicPaused", previous, paused);
    }

    public static int getMusicVolume() {
        return musicVolume;
    }

    public static int getEffectsVolume() {
        return effectsVolume;
    }

    public static void setMusicVolume(int volume) {
        musicVolume = clampVolume(volume);

        if (fxStarted) {
            Platform.runLater(() -> {
                if (musicPlayer != null) {
                    musicPlayer.setVolume(musicVolume / 100.0);
                }
            });
        }
    }

    public static void setEffectsVolume(int volume) {
        effectsVolume = clampVolume(volume);
    }

    public static void saveVolumes() {
        SETTINGS.putInt("music", musicVolume);
        SETTINGS.putInt("effects", effectsVolume);
    }

    private static int clampVolume(int volume) {
        return Math.max(0, Math.min(100, volume));
    }

    // Game dùng Swing nên khởi tạo JavaFX riêng cho phần phát nhạc.
    private static synchronized void startJavaFx() {
        if (fxStarted) return;

        Platform.startup(() -> Platform.setImplicitExit(false));
        fxStarted = true;
    }

    private static void playMusic(List<String> paths) {
        List<String> tracks = findAvailableTracks(paths);

        if (tracks.isEmpty()) {
            if (fxStarted) {
                Platform.runLater(SoundManager::closeMusic);
            }
            return;
        }

        try {
            startJavaFx();
            Platform.runLater(() -> playTrack(tracks, 0));
        } catch (RuntimeException e) {
            logError(tracks.getFirst(), e);
        }
    }

    // Bỏ qua bài thiếu tệp để các bài còn lại vẫn phát được.
    private static List<String> findAvailableTracks(List<String> paths) {
        List<String> tracks = new ArrayList<>();

        for (String path : paths) {
            if (SoundManager.class.getResource(path) != null) {
                if (!tracks.contains(path)) {
                    tracks.add(path);
                }
            } else {
                logError(path, new FileNotFoundException(path));
            }
        }

        return tracks;
    }

    private static void playTrack(List<String> tracks, int index) {
        String path = tracks.get(index);

        if (musicPlayer != null && path.equals(currentTrack)) return;

        closeMusic();

        try {
            URL resource = SoundManager.class.getResource(path);
            Media media = new Media(resource.toExternalForm());
            MediaPlayer player = new MediaPlayer(media);

            musicPlayer = player;
            currentTrack = path;

            // Lấy tiêu đề trong MP3. Nếu thiếu thì dùng tên tệp.
            player.setOnReady(() -> {
                if (musicPlayer != player) return;

                Object title = media.getMetadata().get("title");
                setMusicTitle(title instanceof String name && !name.isBlank()
                        ? name
                        : titleFromPath(path));
            });

            player.setOnError(() -> {
                if (musicPlayer == player) {
                    logError(path, player.getError());
                    closeMusic();
                }
            });

            if (tracks.size() == 1) {
                player.setCycleCount(MediaPlayer.INDEFINITE);
            } else {
                // Hết bài hoặc bấm Bài tiếp đều chuyển theo cùng thứ tự.
                nextMusicAction = () -> {
                    if (musicPlayer == player) {
                        int nextIndex = (index + 1) % tracks.size();
                        playTrack(tracks, nextIndex);
                    }
                };

                player.setOnEndOfMedia(nextMusicAction);
            }

            player.setVolume(musicVolume / 100.0);
            syncMusicPlayback();
        } catch (RuntimeException e) {
            closeMusic();
            logError(path, e);
        }
    }

    private static String titleFromPath(String path) {
        int start = path.lastIndexOf('/') + 1;
        int end = path.lastIndexOf('.');

        return path.substring(start, end > start ? end : path.length())
                .replace('_', ' ');
    }

    private static void setMusicTitle(String title) {
        String previous = musicTitle;
        musicTitle = title;
        MUSIC_EVENTS.firePropertyChange("musicTitle", previous, title);
    }

    private static void syncMusicPlayback() {
        if (musicPlayer == null) return;

        if (musicPaused) {
            musicPlayer.pause();
        } else {
            musicPlayer.play();
        }
    }

    private static void closeMusic() {
        nextMusicAction = null;

        if (musicPlayer != null) {
            MediaPlayer previous = musicPlayer;
            musicPlayer = null;
            previous.dispose();
        }

        currentTrack = null;
        setMusicTitle(null);
    }

    // Hiệu ứng WAV phát bằng Clip riêng và tự đóng sau khi phát xong.
    public static void playSoundEffect(String path) {
        AUDIO_WORKER.execute(() -> {
            int volume = effectsVolume;
            if (volume == 0) return;

            Clip clip = null;

            try {
                clip = openClip(path);
                applyVolume(clip, volume);

                clip.addLineListener(event -> {
                    if (event.getType() == LineEvent.Type.STOP) {
                        event.getLine().close();
                    }
                });

                clip.start();
            } catch (Exception e) {
                if (clip != null) clip.close();
                logError(path, e);
            }
        });
    }

    private static void applyVolume(Clip clip, int percent) {
        if (clip.isControlSupported(BooleanControl.Type.MUTE)) {
            BooleanControl mute =
                    (BooleanControl) clip.getControl(BooleanControl.Type.MUTE);
            mute.setValue(percent == 0);
        }

        if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain =
                    (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);

            float db = percent == 0
                    ? gain.getMinimum()
                    : (float) (20 * Math.log10(percent / 100.0));

            gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
        } else if (clip.isControlSupported(FloatControl.Type.VOLUME)) {
            FloatControl gain =
                    (FloatControl) clip.getControl(FloatControl.Type.VOLUME);

            float volume = percent / 100f;
            gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), volume)));
        }
    }

    private static Clip openClip(String path) throws Exception {
        URL resource = SoundManager.class.getResource(path);
        if (resource == null) throw new FileNotFoundException(path);

        try (var audio = AudioSystem.getAudioInputStream(resource)) {
            Clip clip = AudioSystem.getClip();

            try {
                clip.open(audio);
                return clip;
            } catch (Exception e) {
                clip.close();
                throw e;
            }
        }
    }

    private static void logError(String path, Exception error) {
        System.err.println("Không phát được âm thanh " + path + ": " + error.getMessage());
    }
}