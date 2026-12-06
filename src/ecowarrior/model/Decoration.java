package ecowarrior.model;

/**
 * Dekorasi lingkungan yang murni hiasan (rumput, bunga, semak, batu).
 * Tidak mempengaruhi gameplay. Posisinya dibuat oleh GameModel supaya tidak menimpa pohon dan bunker.
 * Bentuknya digambar oleh View memakai Java 2D, jadi tidak butuh file gambar tambahan.
 */
public class Decoration {
    // Jenis dekorasi
    public enum Type { GRASS, FLOWER, BUSH, ROCK }

    public final Type type;

    // Titik pangkal dekorasi (tengah-bawah)
    public final double x, y;

    // Ukuran dekorasi
    public final double size;

    // Angka acak untuk membedakan bentuk dan warna antar dekorasi
    public final int seed;

    public Decoration(Type type, double x, double y, double size, int seed) {
        this.type = type; this.x = x; this.y = y; this.size = size; this.seed = seed;
    }
}
