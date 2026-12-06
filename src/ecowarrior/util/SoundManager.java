package ecowarrior.util;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.prefs.Preferences;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;

/**
 * Pengatur suara: backsound (musik loop) dan sound effect (SFX), dengan volume terpisah.
 * - File suara ada di folder assets/audio (format .wav).
 * - Kalau komputer tidak punya perangkat audio atau file hilang, game TETAP jalan tanpa suara (tidak error).
 * - Volume disimpan di Preferences Java, jadi pengaturan pemain diingat saat game dibuka lagi.
 */
public class SoundManager {

    // Nama file SFX. Tiap SFX punya beberapa Clip supaya bisa bunyi bersamaan (misal banyak tembakan).
    private static final String[] SFX_NAMES = {"click", "water", "splash", "fireball", "explosion",
            "roar", "recruit", "point", "victory", "gameover"};
    private static final int COPIES = 4;

    private final Map<String, Clip[]> sfx = new HashMap<String, Clip[]>();
    private final Map<String, Integer> nextCopy = new HashMap<String, Integer>();
    private final Map<String, Clip> music = new HashMap<String, Clip>();
    private Clip currentMusic;
    private String currentMusicName = "";

    // Volume 0.0 (hening) sampai 1.0 (maksimal).
    private double musicVolume = 0.5;
    private double sfxVolume = 0.8;
    private final Preferences prefs = Preferences.userNodeForPackage(SoundManager.class);

    public SoundManager() {
        try { musicVolume = prefs.getDouble("musicVolume", 0.5); sfxVolume = prefs.getDouble("sfxVolume", 0.8); }
        catch (Exception e) { /* pakai nilai awal */ }
        load();
    }

    // Memuat semua file wav sekali di awal.
    private void load() {
        File dir = new File(Assets.projectRoot(), "assets/audio");
        for (String n : SFX_NAMES) {
            Clip[] copies = new Clip[COPIES];
            for (int i = 0; i < COPIES; i++) copies[i] = openClip(new File(dir, n + ".wav"));
            sfx.put(n, copies);
            nextCopy.put(n, 0);
        }
        for (String m : new String[]{"music_menu", "music_game"}) {
            Clip c = openClip(new File(dir, m + ".wav"));
            if (c != null) music.put(m, c);
        }
    }

    // Membuka satu file wav menjadi Clip. Mengembalikan null kalau gagal.
    private Clip openClip(File f) {
        try {
            if (!f.isFile()) return null;
            AudioInputStream in = AudioSystem.getAudioInputStream(f);
            Clip clip = AudioSystem.getClip();
            clip.open(in);
            in.close();
            return clip;
        } catch (Throwable e) {      // tidak ada perangkat audio / format tidak didukung
            return null;
        }
    }

    // Mengubah volume 0..1 menjadi desibel lalu memasangnya ke Clip.
    private void applyGain(Clip c, double vol) {
        if (c == null) return;
        try {
            FloatControl g = (FloatControl) c.getControl(FloatControl.Type.MASTER_GAIN);
            double v = Math.max(vol, 0.0001);
            float db = (float) (20.0 * Math.log10(v));
            g.setValue(Math.max(g.getMinimum(), Math.min(g.getMaximum(), db)));
        } catch (Throwable e) { /* kontrol volume tidak tersedia */ }
    }

    // ===== Musik =====
    /** Memutar musik loop (music_menu atau music_game). Kalau musik yang sama sudah jalan, dibiarkan. */
    public void playMusic(String name) {
        if (name.equals(currentMusicName) && currentMusic != null && currentMusic.isRunning()) return;
        stopMusic();
        Clip c = music.get(name);
        currentMusicName = name;
        if (c == null) return;
        applyGain(c, musicVolume);
        c.setFramePosition(0);
        c.loop(Clip.LOOP_CONTINUOUSLY);
        currentMusic = c;
    }

    public void stopMusic() {
        if (currentMusic != null) { currentMusic.stop(); currentMusic = null; }
        currentMusicName = "";
    }

    // ===== SFX =====
    /** Memainkan satu efek suara sekali. */
    public void play(String name) {
        Clip[] copies = sfx.get(name);
        if (copies == null || sfxVolume <= 0.001) return;
        int i = nextCopy.get(name);
        nextCopy.put(name, (i + 1) % COPIES);
        Clip c = copies[i];
        if (c == null) return;
        c.stop();
        applyGain(c, sfxVolume);
        c.setFramePosition(0);
        c.start();
    }

    // ===== Volume =====
    public double getMusicVolume() { return musicVolume; }
    public double getSfxVolume() { return sfxVolume; }

    public void setMusicVolume(double v) {
        musicVolume = Math.max(0, Math.min(1, v));
        applyGain(currentMusic, musicVolume);
        // Musik dijeda saat volume 0 supaya benar-benar hening.
        if (currentMusic != null) {
            if (musicVolume <= 0.001) currentMusic.stop();
            else if (!currentMusic.isRunning()) currentMusic.loop(Clip.LOOP_CONTINUOUSLY);
        }
        save();
    }

    public void setSfxVolume(double v) { sfxVolume = Math.max(0, Math.min(1, v)); save(); }

    private void save() {
        try { prefs.putDouble("musicVolume", musicVolume); prefs.putDouble("sfxVolume", sfxVolume); }
        catch (Exception e) { /* tidak masalah kalau gagal disimpan */ }
    }
}
