package snowride.gui.vue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import snowride.gui.rendu.Palette;

/** Carte de notification (incident, résultat...) avec liseré coloré, texte et boutons d'action. */
public final class Notification extends Verre {
    private static final long serialVersionUID = 1L;
    private final Color accent;
    private Runnable fermeture;

    /**
     * @param titre   titre
     * @param texte   texte (HTML simple)
     * @param accent  couleur du liseré
     * @param boutons boutons d'action
     */
    public Notification(String titre, String texte, Color accent, Bouton... boutons) {
        super(18, 14);
        this.accent = accent;
        setLayout(new java.awt.BorderLayout());
        JPanel col = Ui.colonne();
        JLabel t = Ui.label(titre, 14f, true, Palette.TEXTE);
        Ui.ajouter(col, t, 0);
        Ui.ajouter(col, Ui.paragraphe(texte, 292, 12.5f, Palette.TEXTE_DOUX), 4);
        if (boutons.length > 0) {
            JComponent l = Ui.ligne(boutons);
            Ui.ajouter(col, l, 10);
        }
        add(col, java.awt.BorderLayout.CENTER);
        Bouton x = new Bouton("×", Bouton.Style.DISCRET, () -> {
            if (fermeture != null) {
                fermeture.run();
            }
        });
        x.setPreferredSize(new Dimension(30, 28));
        JPanel coin = new JPanel(new java.awt.BorderLayout());
        coin.setOpaque(false);
        coin.add(x, java.awt.BorderLayout.NORTH);
        add(coin, java.awt.BorderLayout.EAST);
        setAlignmentX(LEFT_ALIGNMENT);
    }

    /** Définit l'action de fermeture. */
    public void setFermeture(Runnable r) {
        this.fermeture = r;
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        Ui.lisser(g);
        g.setColor(accent);
        g.fill(new RoundRectangle2D.Double(0, 14, 4, getHeight() - 28, 4, 4));
        g.dispose();
    }
}
