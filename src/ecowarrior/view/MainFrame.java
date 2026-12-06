package ecowarrior.view;

import java.awt.CardLayout;
import java.awt.Dimension;
import javax.swing.JFrame;
import javax.swing.JPanel;

/** VIEW: jendela utama (JFrame). Berpindah antara tampilan menu dan tampilan game dengan CardLayout. */
public class MainFrame extends JFrame {
    // CardLayout dipakai untuk bergantian antara layar menu dan layar permainan di jendela yang sama.
    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private final MenuPanel menuPanel = new MenuPanel();
    private final GamePanel gamePanel = new GamePanel();

    // Constructor: membuat jendela, memasang dua layar, lalu mengatur ukuran dan posisinya.
    public MainFrame() {
        super("Eco Warrior");
        // Menutup jendela berarti menghentikan program.
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        root.add(menuPanel, "menu");
        root.add(gamePanel, "game");
        setContentPane(root);
        root.setPreferredSize(new Dimension(1000, 680));
        // Ukuran minimum jendela supaya tampilan tidak rusak.
        setMinimumSize(new Dimension(760, 560));
        pack();
        setLocationRelativeTo(null);
    }

    // Getter dan pengganti layar. Dipakai oleh Presenter.
    public MenuPanel getMenuPanel() { return menuPanel; }
    public GamePanel getGamePanel() { return gamePanel; }
    public void showMenu() { cards.show(root, "menu"); menuPanel.focusUsername(); }
    public void showGame() { cards.show(root, "game"); gamePanel.requestFocusInWindow(); }
}
