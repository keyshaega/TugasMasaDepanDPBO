package ecowarrior.util;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Satu-satunya tempat memuat gambar. Semua gambar dimuat SEKALI di awal program,
 * lalu dipakai ulang oleh View (tidak membaca file setiap frame -> game tidak lambat).
 *
 * Path memakai folder "assets" relatif terhadap root project, sehingga project
 * tetap jalan setelah dipindah ke komputer lain.
 */
public class Assets {

    // Semua gambar disimpan di variabel static ini supaya bisa dipakai di mana saja tanpa dibaca ulang dari file.
    public static BufferedImage arenaGround;
    public static BufferedImage[] treeHealthy = new BufferedImage[3];
    public static BufferedImage treeDamaged, treeCharred, scorchedGround;
    public static BufferedImage ecoWarrior, destroyerDragon;
    public static BufferedImage ecoBunker, destroyerBunker;
    public static BufferedImage fire, waterProjectile, waterSplash;

    // Folder assets. Terisi setelah folder berhasil ditemukan.
    private static File assetsDir;

    /** Root project = folder yang berisi folder "assets". */
    public static File projectRoot() {
        File dir = locateAssetsDir();
        return dir != null ? dir.getParentFile() : new File(System.getProperty("user.dir"));
    }

    /** Mencari folder assets dari working directory (dan beberapa folder di atasnya). */
    private static File locateAssetsDir() {
        if (assetsDir != null) return assetsDir;
        File start = new File(System.getProperty("user.dir")).getAbsoluteFile();
        for (File d = start; d != null; d = d.getParentFile()) {
            File a = new File(d, "assets");
            if (a.isDirectory()) { assetsDir = a; return a; }
            File b = new File(d, "EcoWarrior/assets"); // jika dibuka dari folder induk
            if (b.isDirectory()) { assetsDir = b; return b; }
        }
        return null;
    }

    /** Memuat seluruh aset. Jika ada yang hilang, lempar IOException dengan daftar lengkapnya. */
    public static void loadAll() throws IOException {
        File dir = locateAssetsDir();
        if (dir == null) {
            throw new IOException("Folder 'assets' tidak ditemukan. Jalankan program dari folder root project EcoWarrior "
                    + "(working directory saat ini: " + System.getProperty("user.dir") + ").");
        }
        // Daftar file yang gagal dimuat, supaya pesan error langsung menyebut semuanya.
        List<String> missing = new ArrayList<String>();
        // Muat gambar satu per satu sesuai nama file di folder assets.
        arenaGround     = read(dir, "environment/arena_ground.png", missing);
        treeHealthy[0]  = read(dir, "environment/tree_healthy_1.png", missing);
        treeHealthy[1]  = read(dir, "environment/tree_healthy_2.png", missing);
        treeHealthy[2]  = read(dir, "environment/tree_healthy_3.png", missing);
        treeDamaged     = read(dir, "environment/tree_damaged.png", missing);
        treeCharred     = read(dir, "environment/tree_charred.png", missing);
        scorchedGround  = read(dir, "environment/scorched_ground.png", missing);
        ecoWarrior      = read(dir, "characters/eco_warrior.png", missing);
        destroyerDragon = read(dir, "characters/destroyer_dragon.png", missing);
        ecoBunker       = read(dir, "buildings/eco_bunker.png", missing);
        destroyerBunker = read(dir, "buildings/destroyer_bunker.png", missing);
        fire            = read(dir, "effects/fire.png", missing);
        waterProjectile = read(dir, "effects/water_projectile.png", missing);
        waterSplash     = read(dir, "effects/water_splash.png", missing);
        if (!missing.isEmpty()) {
            throw new IOException("Aset berikut tidak dapat dimuat (di " + dir + "):\n - " + String.join("\n - ", missing));
        }
    }

    // Membaca satu gambar. Kalau gagal, nama filenya dicatat ke daftar missing.
    private static BufferedImage read(File dir, String path, List<String> missing) {
        try {
            File f = new File(dir, path);
            BufferedImage img = ImageIO.read(f);
            if (img == null) missing.add(path + " (format tidak dikenali)");
            return img;
        } catch (IOException e) {
            missing.add(path);
            return null;
        }
    }
}
