package ui;

import utils.SoundManager;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSlider;
import java.awt.Component;
import java.awt.GridLayout;
import java.util.function.IntConsumer;

final class AudioSettingsDialog {
    private AudioSettingsDialog() {
    }

    static void show(Component parent) {
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 6));

        addSlider(panel, "Nhạc nền", SoundManager.getMusicVolume(),
                SoundManager::setMusicVolume);

        addSlider(panel, "Hiệu ứng", SoundManager.getEffectsVolume(),
                SoundManager::setEffectsVolume);

        JButton preview = new JButton("Thử tiếng đặt bom");
        preview.addActionListener(event ->
                SoundManager.playSoundEffect("/audio/putbomb.wav"));
        panel.add(preview);

        JOptionPane.showMessageDialog(
                parent, panel, "Âm lượng", JOptionPane.PLAIN_MESSAGE
        );

        SoundManager.saveVolumes();
    }

    private static void addSlider(JPanel panel, String label, int initial,
                                  IntConsumer updateVolume) {
        JLabel value = new JLabel(label + "   " + initial + "%");
        JSlider slider = new JSlider(0, 100, initial);
        value.setLabelFor(slider);

        slider.addChangeListener(event -> {
            int percent = slider.getValue();
            value.setText(label + "   " + percent + "%");
            updateVolume.accept(percent);
        });

        panel.add(value);
        panel.add(slider);
    }
}