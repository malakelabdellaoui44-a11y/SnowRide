package snowride.gui.vue;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;

import javax.swing.JComponent;
import javax.swing.Timer;

import snowride.gui.rendu.Palette;

/** Interrupteur à glissière avec libellé et animation douce. */
public class Interrupteur extends JComponent {
    private static final long serialVersionUID = 1L;
    private final String texte;
    private boolean etat;
    private double pos;
    private Consumer<Boolean> ecouteur;
    private final Timer anim;

    /**
     * @param texte   libellé
     * @param etat    état initial
     * @param ecouteur appelé à chaque changement
     */
    public Interrupteur(String texte, boolean etat, Consumer<Boolean> ecouteur) {
        this.texte = texte;
        this.etat = etat;
        this.pos = etat ? 1 : 0;
        this.ecouteur = ecouteur;
        setFont(Ui.police(12.5f, false));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        anim = new Timer(15, e -> {
            double cible = this.etat ? 1 : 0;
            pos += (cible - pos) * 0.3;
            if (Math.abs(cible - pos) < 0.01) {
                pos = cible;
                ((Timer) e.getSource()).stop();
            }
            repaint();
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                if (contains(e.getPoint())) {
                    basculer();
                }
            }
        });
    }

    private void basculer() {
        etat = !etat;
        anim.start();
        if (ecouteur != null) {
            ecouteur.accept(etat);
        }
    }

    /** @return état courant */
    public boolean isEtat() {
        return etat;
    }

    /** Fixe l'état sans appeler l'écouteur. */
    public void setEtat(boolean e) {
        this.etat = e;
        this.pos = e ? 1 : 0;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(texte) + 56, 28);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, 28);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Ui.lisser(g);
        int h = getHeight();
        g.setFont(getFont());
        g.setColor(Palette.TEXTE);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(texte, 0, (h + fm.getAscent() - fm.getDescent()) / 2f);
        int w = 40;
        int x = getWidth() - w;
        g.setColor(Palette.melange(new Color(52, 72, 100), new Color(70, 180, 230), pos));
        g.fill(new RoundRectangle2D.Double(x, h / 2.0 - 10, w, 20, 20, 20));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(x + 2 + pos * (w - 20), h / 2.0 - 8, 16, 16));
        g.dispose();
    }
}
