package ecowarrior;

/*
 * ==========================  HONESTY PLEDGE  ==========================
 * Saya [ISI NAMA] dengan NIM [ISI NIM] mengerjakan evaluasi Tugas Masa Depan
 * dalam mata kuliah Desain dan Pemrograman Berorientasi Objek untuk
 * keberkahanNya maka saya tidak melakukan kecurangan seperti yang telah
 * dispesifikasikan. Aamiin.
 * =======================================================================
 */

import ecowarrior.presenter.GamePresenter;
import ecowarrior.util.Assets;
import ecowarrior.view.MainFrame;
import java.io.IOException;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Titik masuk program: memuat aset, membuat View, lalu menyerahkan kendali ke Presenter. */
public class Main {
    // Program dimulai dari sini.
    public static void main(String[] args) {
        // Semua kode Swing harus dijalankan di thread Swing, makanya dibungkus invokeLater.
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                try {
                    UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());  // warna tombol sama di semua OS
                } catch (Exception ignored) { }
                try {
                    Assets.loadAll();   // semua gambar dimuat sekali di awal
                } catch (IOException e) {
                    JOptionPane.showMessageDialog(null, e.getMessage(), "Eco Warrior - Aset tidak ditemukan",
                            JOptionPane.ERROR_MESSAGE);
                    System.exit(1);
                    return;
                }
                // Buat View (jendela), lalu serahkan ke Presenter yang mengatur jalannya program.
                MainFrame frame = new MainFrame();
                new GamePresenter(frame).start();
            }
        });
    }
}
