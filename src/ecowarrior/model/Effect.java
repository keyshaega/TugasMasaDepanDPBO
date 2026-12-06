package ecowarrior.model;

/**
 * Efek visual singkat. Model hanya mencatat jenis, posisi, dan umur efek;
 * View yang menentukan cara menggambarnya.
 */
public class Effect {
    public enum Type {
        SPLASH,      // cipratan air saat peluru mengenai target
        STEAM,       // uap saat air mengenai api
        SPARKLE,     // percikan hijau saat api berhasil dipadamkan
        HIT,         // percikan merah saat Destroyer terkena serangan
        EXPLOSION,   // Destroyer dikalahkan
        TEXT,        // teks melayang, misalnya "+1"
        MARKER,      // penanda target yang dipilih pemain
        TARGET,      // Eco Warrior baru mendapat target
        RECRUIT      // Eco Warrior baru direkrut
    }

    public final Type type;
    public final double x, y;
    public final double life;       // total durasi (detik)
    public double age = 0;
    public final String text;
    public final int color;         // warna RGB (dipakai untuk TEXT)

    // Constructor singkat: warna teks memakai hijau bawaan.
    public Effect(Type type, double x, double y, double life, String text) {
        this(type, x, y, life, text, 0x28A03C);
    }

    // Constructor lengkap dengan warna teks.
    public Effect(Type type, double x, double y, double life, String text, int color) {
        this.type = type; this.x = x; this.y = y; this.life = life; this.text = text; this.color = color;
    }

    /** 0.0 (baru muncul) sampai 1.0 (selesai). */
    public double progress() { return Math.min(1.0, age / life); }
}
