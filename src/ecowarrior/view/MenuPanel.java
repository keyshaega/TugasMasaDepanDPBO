package ecowarrior.view;

import ecowarrior.model.PlayerStats;
import ecowarrior.presenter.GamePresenter;
import ecowarrior.util.Assets;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.*;

/**
 * VIEW: tampilan awal (main menu) bertema hutan.
 * Kiri  : judul, input username, tombol PLAY dan QUIT.
 * Kanan : FOREST LEADERBOARD (kartu per pemain, medali untuk peringkat 1-3).
 * Class ini hanya mengurus tampilan. Data leaderboard dikirim oleh Presenter (dari database).
 */
public class MenuPanel extends JPanel {

    // ===== Warna tema: hijau hutan, sage, krem, cokelat, dan aksen emas/oranye =====
    static final Color FOREST = new Color(38, 84, 52);
    static final Color FOREST_DARK = new Color(22, 54, 34);
    static final Color SAGE = new Color(143, 170, 130);
    static final Color CREAM = new Color(250, 243, 224);
    static final Color BROWN = new Color(110, 78, 50);
    static final Color ORANGE = new Color(228, 106, 36);
    static final Color ORANGE_DARK = new Color(190, 80, 20);
    static final Color GOLD = new Color(236, 184, 52);
    static final Color SILVER = new Color(188, 196, 204);
    static final Color BRONZE = new Color(205, 127, 62);

    // Komponen yang perlu diakses Presenter: kolom username, label pesan, dan daftar kartu leaderboard.
    private final JTextField usernameField = new JTextField(14);
    private final JLabel statusLabel = new JLabel(" ");
    private final JPanel rowsPanel = new RowsPanel();   // tempat semua kartu pemain
    private JLabel countLabel;                           // "N pemain"
    private GamePresenter presenter;
    // Slider volume (0-100) untuk backsound dan sound effect; dipasang sebelum pemain menekan PLAY.
    private final JSlider musicSlider = new JSlider(0, 100, 50);
    private final JSlider sfxSlider = new JSlider(0, 100, 80);
    private boolean updatingSliders = false;   // true saat nilai slider diatur lewat kode (bukan oleh pemain)

    // Constructor: menyusun dua kolom (kiri: judul + login, kanan: leaderboard) dan pesan di bawah.
    public MenuPanel() {
        setLayout(new BorderLayout(0, 6));
        setBorder(BorderFactory.createEmptyBorder(22, 36, 12, 36));

        JPanel columns = new JPanel(new GridBagLayout());
        columns.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1;
        gc.gridx = 0; gc.weightx = 0.42; gc.insets = new Insets(0, 0, 0, 14);
        columns.add(buildLeft(), gc);
        gc.gridx = 1; gc.weightx = 0.58; gc.insets = new Insets(0, 14, 0, 0);
        columns.add(buildLeaderboard(), gc);
        add(columns, BorderLayout.CENTER);

        statusLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        statusLabel.setForeground(CREAM);
        statusLabel.setHorizontalAlignment(SwingConstants.CENTER);
        add(statusLabel, BorderLayout.SOUTH);
    }

    // ================= KOLOM KIRI =================
    // Judul + subtitle + gambar karakter, lalu panel username/PLAY, lalu tombol QUIT.
    private JComponent buildLeft() {
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));

        // --- Header: judul bertingkat ---
        JLabel small = centered("— THE LAST DEFENDERS —", 13, Font.BOLD, GOLD);
        JLabel eco = centered("ECO", 30, Font.BOLD, CREAM);
        JLabel warrior = centered("WARRIOR", 58, Font.BOLD, CREAM);
        warrior.setBorder(BorderFactory.createEmptyBorder(-8, 0, 0, 0));
        JLabel sub = centered("Protect the Forest. Defeat the Destroyers.", 14, Font.ITALIC, new Color(226, 236, 210));

        // --- Gambar karakter: Eco Warrior di kiri, Destroyer di kanan ---
        JPanel chars = new JPanel(new BorderLayout());
        chars.setOpaque(false);
        chars.add(new JLabel(icon(Assets.ecoWarrior, 70)), BorderLayout.WEST);
        JLabel vs = centered("VS", 26, Font.BOLD, GOLD);
        chars.add(vs, BorderLayout.CENTER);
        chars.add(new JLabel(icon(Assets.destroyerDragon, 70)), BorderLayout.EAST);
        chars.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));

        for (JComponent c : new JComponent[]{small, eco, warrior, sub, chars}) {
            c.setAlignmentX(Component.CENTER_ALIGNMENT);
            left.add(c);
        }
        left.add(Box.createVerticalStrut(8));
        JComponent login = buildLoginPanel();
        login.setAlignmentX(Component.CENTER_ALIGNMENT);
        left.add(login);
        left.add(Box.createVerticalStrut(6));
        JComponent audio = buildAudioPanel();
        audio.setAlignmentX(Component.CENTER_ALIGNMENT);
        left.add(audio);
        left.add(Box.createVerticalStrut(6));

        // Tombol QUIT: menutup aplikasi.
        JButton quit = styledButton("QUIT", 15, new Color(120, 70, 50), new Color(90, 50, 35));
        quit.setPreferredSize(new Dimension(120, 32));
        quit.setMaximumSize(new Dimension(120, 32));
        quit.setAlignmentX(Component.CENTER_ALIGNMENT);
        quit.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                Window w = SwingUtilities.getWindowAncestor(MenuPanel.this);
                if (w != null) w.dispose();
                System.exit(0);
            }
        });
        left.add(quit);
        left.add(Box.createVerticalGlue());
        return left;
    }

    // Panel username: kartu krem membulat berisi input, tombol PLAY besar, dan petunjuk singkat.
    private JComponent buildLoginPanel() {
        JPanel p = new RoundPanel(new Color(250, 243, 224, 235), BROWN, 26);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));
        p.setMaximumSize(new Dimension(420, 220));

        JLabel lbl = new JLabel("ENTER YOUR NAME");
        lbl.setFont(new Font("SansSerif", Font.BOLD, 13));
        lbl.setForeground(FOREST);
        lbl.setAlignmentX(Component.CENTER_ALIGNMENT);

        // Kolom username dengan border membulat gaya modern.
        usernameField.setFont(new Font("SansSerif", Font.PLAIN, 19));
        usernameField.setHorizontalAlignment(JTextField.CENTER);
        usernameField.setForeground(FOREST_DARK);
        usernameField.setCaretColor(ORANGE);
        usernameField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(SAGE, 2, true),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        usernameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        usernameField.setAlignmentX(Component.CENTER_ALIGNMENT);

        // Tombol PLAY besar berwarna oranye. Aksinya sama seperti sebelumnya: kirim username ke Presenter.
        JButton play = styledButton("▶  PLAY", 26, ORANGE, ORANGE_DARK);
        play.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        play.setPreferredSize(new Dimension(260, 56));
        play.setAlignmentX(Component.CENTER_ALIGNMENT);
        ActionListener doPlay = new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                if (presenter != null) presenter.onPlay(usernameField.getText());
            }
        };
        play.addActionListener(doPlay);
        usernameField.addActionListener(doPlay);   // tekan Enter = Play

        JLabel hint = new JLabel("<html><div style='text-align:center'>Klik naga / pohon terbakar dengan mouse.<br>"
                + "Tekan <b>Space</b> untuk jeda &amp; simpan.</div></html>", SwingConstants.CENTER);
        hint.setFont(new Font("SansSerif", Font.PLAIN, 12));
        hint.setForeground(BROWN);
        hint.setAlignmentX(Component.CENTER_ALIGNMENT);

        p.add(lbl);
        p.add(Box.createVerticalStrut(6));
        p.add(usernameField);
        p.add(Box.createVerticalStrut(10));
        p.add(play);
        p.add(Box.createVerticalStrut(8));
        p.add(hint);
        return p;
    }


    // Panel pengaturan suara: slider Music dan SFX dengan angka persen. Pemain mengatur ini sebelum bermain.
    private JComponent buildAudioPanel() {
        JPanel p = new RoundPanel(new Color(24, 56, 36, 200), SAGE, 20);
        p.setLayout(new GridBagLayout());
        p.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        p.setMaximumSize(new Dimension(420, 90));
        addVolumeRow(p, 0, "MUSIC", musicSlider, false);
        addVolumeRow(p, 1, "SFX", sfxSlider, true);
        return p;
    }

    // Satu baris: label, slider, dan angka persen. Perubahan slider diteruskan ke Presenter.
    private void addVolumeRow(JPanel p, int row, String text, final JSlider slider, final boolean isSfx) {
        final JLabel pct = new JLabel(slider.getValue() + "%", SwingConstants.RIGHT);
        pct.setFont(new Font("SansSerif", Font.BOLD, 12));
        pct.setForeground(GOLD);
        JLabel name = new JLabel("\u266A " + text);
        name.setFont(new Font("SansSerif", Font.BOLD, 12));
        name.setForeground(CREAM);
        slider.setOpaque(false);
        slider.setFocusable(false);          // supaya tombol Space tetap tidak terpengaruh slider
        slider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent e) {
                pct.setText(slider.getValue() + "%");
                if (updatingSliders || presenter == null) return;
                if (isSfx) { if (!slider.getValueIsAdjusting()) presenter.onSfxVolume(slider.getValue(), true); }
                else presenter.onMusicVolume(slider.getValue());
            }
        });
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = row; gc.insets = new Insets(2, 0, 2, 6);
        gc.gridx = 0; gc.anchor = GridBagConstraints.WEST; p.add(name, gc);
        gc.gridx = 1; gc.weightx = 1; gc.fill = GridBagConstraints.HORIZONTAL; p.add(slider, gc);
        gc.gridx = 2; gc.weightx = 0; gc.fill = GridBagConstraints.NONE; gc.insets = new Insets(2, 0, 2, 0);
        gc.ipadx = 14; p.add(pct, gc);
    }

    // ================= KOLOM KANAN: LEADERBOARD =================
    private JComponent buildLeaderboard() {
        JPanel box = new RoundPanel(new Color(24, 56, 36, 215), GOLD, 28);
        box.setLayout(new BorderLayout(0, 8));
        box.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        // Judul dengan ikon piala di kiri.
        JPanel head = new JPanel(new BorderLayout(10, 0));
        head.setOpaque(false);
        head.add(new TrophyIcon(), BorderLayout.WEST);
        JPanel titles = new JPanel(new GridLayout(2, 1));
        titles.setOpaque(false);
        titles.add(centered("FOREST LEADERBOARD", 22, Font.BOLD, GOLD, SwingConstants.LEFT));
        countLabel = centered("Top Eco Warriors", 12, Font.ITALIC, new Color(214, 226, 200), SwingConstants.LEFT);
        titles.add(countLabel);
        head.add(titles, BorderLayout.CENTER);

        // Baris judul kolom (sejajar dengan isi kartu).
        JPanel cols = new JPanel(new BorderLayout());
        cols.setOpaque(false);
        cols.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 32));   // kanan lebih lebar: menyesuaikan lebar scrollbar
        cols.add(columnLabel("NAME", SwingConstants.LEFT), BorderLayout.CENTER);
        cols.add(statsHeader(), BorderLayout.EAST);

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.setOpaque(false);
        top.add(head, BorderLayout.NORTH);
        top.add(cols, BorderLayout.SOUTH);
        box.add(top, BorderLayout.NORTH);

        // Daftar kartu di dalam JScrollPane supaya semua pemain bisa dilihat.
        JScrollPane scroll = new JScrollPane(rowsPanel,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        box.add(scroll, BorderLayout.CENTER);
        return box;
    }

    // Lebar tetap kolom angka supaya semua kartu rapi sejajar.
    private static final int COL_W = 78;
    private static final int ACH_W = 96;

    private JComponent statsHeader() {
        JPanel p = new JPanel(new GridLayout(1, 3));
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(COL_W * 2 + ACH_W, 18));
        p.add(columnLabel("DESTROYER", SwingConstants.CENTER));
        p.add(columnLabel("FIRE", SwingConstants.CENTER));
        p.add(columnLabel("SCORE", SwingConstants.CENTER));
        return p;
    }

    private JLabel columnLabel(String t, int align) {
        JLabel l = new JLabel(t, align);
        l.setFont(new Font("SansSerif", Font.BOLD, 11));
        l.setForeground(SAGE);
        return l;
    }

    // Membuat satu kartu pemain: lencana peringkat | username | destroyer | fire | achievement.
    private JComponent buildRow(int rank, PlayerStats s) {
        // Warna kartu: 3 besar memakai warna medali sebagai aksen tepi.
        Color accent = rank == 1 ? GOLD : rank == 2 ? SILVER : rank == 3 ? BRONZE : null;
        JPanel row = new RoundPanel(new Color(250, 243, 224, rank <= 3 ? 245 : 228),
                accent != null ? accent : new Color(190, 176, 140), 20);
        row.setLayout(new BorderLayout(10, 0));
        row.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 14));
        row.setPreferredSize(new Dimension(300, 52));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));

        row.add(new RankBadge(rank), BorderLayout.WEST);

        JLabel name = new JLabel(s.username);
        name.setFont(new Font("SansSerif", Font.BOLD, 16));
        name.setForeground(FOREST_DARK);
        row.add(name, BorderLayout.CENTER);

        JPanel stats = new JPanel(new GridLayout(1, 3));
        stats.setOpaque(false);
        stats.setPreferredSize(new Dimension(COL_W * 2 + ACH_W, 40));
        stats.add(statLabel(String.valueOf(s.destroyer), 15, Font.PLAIN, BROWN));
        stats.add(statLabel(String.valueOf(s.fire), 15, Font.PLAIN, BROWN));
        // Achievement dibuat paling menonjol: besar, tebal, oranye.
        stats.add(statLabel(String.valueOf(s.achievement), 24, Font.BOLD, ORANGE_DARK));
        row.add(stats, BorderLayout.EAST);
        return row;
    }

    private JLabel statLabel(String t, int size, int style, Color c) {
        JLabel l = new JLabel(t, SwingConstants.CENTER);
        l.setFont(new Font("SansSerif", style, size));
        l.setForeground(c);
        return l;
    }

    // ================= Dipanggil Presenter =================
    public void setPresenter(GamePresenter p) {
        this.presenter = p;
        // Tampilkan volume yang tersimpan (tanpa memicu suara).
        updatingSliders = true;
        musicSlider.setValue(p.getMusicPercent());
        sfxSlider.setValue(p.getSfxPercent());
        updatingSliders = false;
    }

    // Isi leaderboard dengan data dari database (urutan sudah dari Model: achievement tertinggi dulu, lalu nama).
    public void showAchievements(List<PlayerStats> list) {
        rowsPanel.removeAll();
        int rank = 1;
        for (PlayerStats s : list) {
            rowsPanel.add(buildRow(rank++, s));
            rowsPanel.add(Box.createVerticalStrut(6));
        }
        if (list.isEmpty()) {
            JLabel empty = centered("Belum ada pemain. Jadilah Eco Warrior pertama!", 14, Font.ITALIC, CREAM);
            empty.setAlignmentX(Component.CENTER_ALIGNMENT);
            rowsPanel.add(Box.createVerticalStrut(30));
            rowsPanel.add(empty);
        }
        countLabel.setText(list.size() + " Eco Warriors terdaftar");
        rowsPanel.revalidate();
        rowsPanel.repaint();
        setStatus(list.isEmpty() ? "Belum ada data achievement. Masukkan username lalu tekan PLAY." : " ", false);
    }

    // Kosongkan leaderboard (dipakai kalau database gagal dibaca).
    public void clearAchievements() {
        rowsPanel.removeAll();
        countLabel.setText("Top Eco Warriors");
        rowsPanel.revalidate();
        rowsPanel.repaint();
    }

    // Tampilkan pesan di bawah menu. error = true membuat tulisannya merah muda terang.
    public void setStatus(String msg, boolean error) {
        statusLabel.setText(msg);
        statusLabel.setForeground(error ? new Color(255, 170, 150) : CREAM);
    }

    // Letakkan kursor di kolom username supaya pemain bisa langsung mengetik.
    public void focusUsername() { usernameField.requestFocusInWindow(); }

    // ================= Helper tampilan =================
    private static JLabel centered(String t, int size, int style, Color c) {
        return centered(t, size, style, c, SwingConstants.CENTER);
    }
    private static JLabel centered(String t, int size, int style, Color c, int align) {
        JLabel l = new JLabel(t, align);
        l.setFont(new Font("SansSerif", style, size));
        l.setForeground(c);
        return l;
    }

    // Mengecilkan gambar aset menjadi ikon dengan tinggi tertentu.
    private static ImageIcon icon(BufferedImage img, int height) {
        int w = img.getWidth() * height / img.getHeight();
        return new ImageIcon(img.getScaledInstance(w, height, Image.SCALE_SMOOTH));
    }

    // Tombol membulat dengan efek hover (warna lebih gelap saat mouse di atasnya).
    private static JButton styledButton(String text, int fontSize, final Color base, final Color hover) {
        JButton b = new JButton(text) {
            private boolean over;
            { addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { over = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { over = false; repaint(); }
              }); }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color c = over ? hover : base;
                g2.setPaint(new GradientPaint(0, 0, c.brighter(), 0, getHeight(), c));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 22, 22);
                g2.setColor(new Color(255, 255, 255, 70));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 22, 22);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setFont(new Font("SansSerif", Font.BOLD, fontSize));
        b.setForeground(Color.WHITE);
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    // ================= Latar menu =================
    /** Latar: rumput arena + gradasi hijau gelap + pohon dan daun dekoratif yang samar. */
    @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int w = getWidth(), h = getHeight();
        g2.drawImage(Assets.arenaGround, 0, 0, w, h, null);
        // Overlay gradasi: atas hijau tua, bawah sedikit lebih terang.
        g2.setPaint(new GradientPaint(0, 0, new Color(14, 40, 26, 215), 0, h, new Color(40, 86, 52, 170)));
        g2.fillRect(0, 0, w, h);
        // Cahaya lembut di tengah.
        g2.setPaint(new RadialGradientPaint(w * 0.3f, h * 0.3f, Math.max(w, h) * 0.6f,
                new float[]{0f, 1f}, new Color[]{new Color(255, 240, 170, 45), new Color(255, 240, 170, 0)}));
        g2.fillRect(0, 0, w, h);
        // Daun melayang (lingkaran kecil transparan) sebagai hiasan sederhana.
        g2.setColor(new Color(200, 230, 150, 40));
        for (int i = 0; i < 18; i++) {
            int x = (i * 211) % Math.max(w, 1), y = (i * 137) % Math.max(h, 1), r = 6 + (i % 4) * 4;
            g2.fillOval(x, y, r, r * 2 / 3);
        }
        // Pohon dekoratif di pojok bawah, dibuat agak transparan agar tidak mengganggu teks.
        Composite old = g2.getComposite();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.55f));
        int th = Math.min(h / 3, 190);
        BufferedImage t1 = Assets.treeHealthy[0], t2 = Assets.treeHealthy[1];
        g2.drawImage(t1, -20, h - th + 20, t1.getWidth() * th / t1.getHeight(), th, null);
        int tw2 = t2.getWidth() * th / t2.getHeight();
        g2.drawImage(t2, w - tw2 + 20, h - th + 20, tw2, th, null);
        g2.setComposite(old);
        g2.dispose();
    }

    // ================= Komponen kecil buatan sendiri =================
    /** Panel dengan sudut membulat, warna isi dan garis tepi sendiri. */
    private static class RoundPanel extends JPanel {
        private final Color fill, border;
        private final int arc;
        RoundPanel(Color fill, Color border, int arc) { this.fill = fill; this.border = border; this.arc = arc; setOpaque(false); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            g2.setColor(border);
            g2.setStroke(new BasicStroke(2f));
            g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, arc, arc);
            g2.dispose();
        }
    }

    /** Wadah kartu pemain: selalu selebar viewport sehingga daftar ikut responsif dan hanya scroll ke bawah. */
    private static class RowsPanel extends JPanel implements Scrollable {
        RowsPanel() { setOpaque(false); setLayout(new BoxLayout(this, BoxLayout.Y_AXIS)); }
        public Dimension getPreferredScrollableViewportSize() { return new Dimension(300, 200); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 18; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 90; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }

    /** Lencana peringkat: medali emas/perak/perunggu untuk 1-3, lingkaran sage untuk sisanya. */
    private static class RankBadge extends JComponent {
        private final int rank;
        RankBadge(int rank) { this.rank = rank; setPreferredSize(new Dimension(40, 40)); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int cx = getWidth() / 2, cy = getHeight() / 2;
            Color c = rank == 1 ? GOLD : rank == 2 ? SILVER : rank == 3 ? BRONZE : null;
            if (c != null) {
                // Pita medali (dua segitiga merah di belakang lingkaran).
                g2.setColor(new Color(190, 50, 40));
                Path2D rib = new Path2D.Double();
                rib.moveTo(cx - 10, cy - 18); rib.lineTo(cx, cy - 2); rib.lineTo(cx - 3, cy + 2); rib.lineTo(cx - 15, cy - 14);
                rib.closePath(); g2.fill(rib);
                Path2D rib2 = new Path2D.Double();
                rib2.moveTo(cx + 10, cy - 18); rib2.lineTo(cx, cy - 2); rib2.lineTo(cx + 3, cy + 2); rib2.lineTo(cx + 15, cy - 14);
                rib2.closePath(); g2.fill(rib2);
                // Badan medali.
                g2.setPaint(new GradientPaint(cx - 14, cy - 10, c.brighter(), cx + 14, cy + 18, c.darker()));
                g2.fillOval(cx - 15, cy - 9, 30, 30);
                g2.setColor(c.darker().darker());
                g2.setStroke(new BasicStroke(2f));
                g2.drawOval(cx - 15, cy - 9, 30, 30);
                g2.setFont(new Font("SansSerif", Font.BOLD, 17));
                g2.setColor(FOREST_DARK);
                String t = String.valueOf(rank);
                g2.drawString(t, cx - g2.getFontMetrics().stringWidth(t) / 2, cy + 12);
            } else {
                g2.setColor(new Color(143, 170, 130, 200));
                g2.fillOval(cx - 15, cy - 15, 30, 30);
                g2.setColor(FOREST);
                g2.setFont(new Font("SansSerif", Font.BOLD, rank > 99 ? 11 : 14));
                String t = String.valueOf(rank);
                g2.drawString(t, cx - g2.getFontMetrics().stringWidth(t) / 2, cy + 5);
            }
            g2.dispose();
        }
    }

    /** Ikon piala emas yang digambar dengan Java 2D (tanpa aset tambahan). */
    private static class TrophyIcon extends JComponent {
        TrophyIcon() { setPreferredSize(new Dimension(46, 46)); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setPaint(new GradientPaint(0, 0, GOLD.brighter(), 0, 46, BRONZE));
            // Gagang kiri-kanan
            g2.setStroke(new BasicStroke(3f));
            g2.drawArc(2, 8, 12, 14, 90, 180);
            g2.drawArc(32, 8, 12, 14, -90, 180);
            // Cangkir
            Path2D cup = new Path2D.Double();
            cup.moveTo(11, 6); cup.lineTo(35, 6); cup.curveTo(35, 26, 30, 30, 23, 31);
            cup.curveTo(16, 30, 11, 26, 11, 6); cup.closePath();
            g2.fill(cup);
            // Batang dan alas
            g2.fillRect(21, 31, 4, 7);
            g2.fillRoundRect(13, 38, 20, 6, 4, 4);
            // Bintang kecil di cangkir
            g2.setColor(FOREST_DARK);
            g2.fillOval(20, 12, 6, 6);
            g2.dispose();
        }
    }
}
