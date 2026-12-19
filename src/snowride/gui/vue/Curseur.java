package snowride.gui.vue;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.DoubleConsumer;

import javax.swing.JComponent;

import snowride.gui.rendu.Palette;

/** Curseur horizontal personnalisé (lecture d'une valeur continue ou d'une position de pas à pas). */
public class Curseur extends JComponent {
    private static final long serialVersionUID = 1L;
    private double min;
    private double max;
    private double valeur;
    private DoubleConsumer ecouteur;
    private boolean glisse;

    /**
     * @param min      minimum
     * @param max      maximum
     * @param valeur   valeur initiale
     * @param ecouteur appelé quand l'utilisateur déplace le curseur
     */
    public Curseur(double min, double max, double valeur, DoubleConsumer ecouteur) {
        this.min = min;
        this.max = max;
        this.valeur = valeur;
        this.ecouteur = ecouteur;
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        MouseAdapter ma = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                glisse = true;
                maj(e);
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (glisse) {
                    maj(e);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                glisse = false;
            }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);
    }

    private void maj(MouseEvent e) {
        double t = Math.max(0, Math.min(1, (e.getX() - 8) / (double) Math.max(1, getWidth() - 16)));
        valeur = min + t * (max - min);
        repaint();
        if (ecouteur != null) {
            ecouteur.accept(valeur);
        }
    }

    /** Fixe les bornes. */
    public void setBornes(double mn, double mx) {
        this.min = mn;
        this.max = Math.max(mn + 1e-9, mx);
        repaint();
    }

    /** Fixe la valeur sans appeler l'écouteur. */
    public void setValeur(double v) {
        this.valeur = Math.max(min, Math.min(max, v));
        repaint();
    }

    /** @return valeur courante */
    public double getValeur() {
        return valeur;
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(200, 26);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, 26);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Ui.lisser(g);
        int w = getWidth();
        int h = getHeight();
        double t = (valeur - min) / Math.max(1e-9, max - min);
        double x = 8 + t * (w - 16);
        g.setColor(new Color(40, 62, 92));
        g.fill(new RoundRectangle2D.Double(8, h / 2.0 - 3, w - 16, 6, 6, 6));
        g.setColor(Palette.GLACE);
        g.fill(new RoundRectangle2D.Double(8, h / 2.0 - 3, x - 8, 6, 6, 6));
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new Ellipse2D.Double(x - 8, h / 2.0 - 6, 16, 16));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(x - 8, h / 2.0 - 8, 16, 16));
        g.dispose();
    }
}
