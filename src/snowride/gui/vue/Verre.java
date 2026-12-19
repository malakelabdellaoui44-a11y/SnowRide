package snowride.gui.vue;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.geom.RoundRectangle2D;

import javax.swing.BorderFactory;
import javax.swing.JPanel;

/** Panneau « verre dépoli » : fond sombre translucide, bord lumineux, coins arrondis. */
public class Verre extends JPanel {
    private static final long serialVersionUID = 1L;
    private final int rayon;
    private float opacite = 0.86f;

    /**
     * @param rayon  rayon des coins
     * @param marge  marge intérieure
     */
    public Verre(int rayon, int marge) {
        this.rayon = rayon;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(marge, marge, marge, marge));
    }

    /** Règle l'opacité du fond (0..1). */
    public void setOpacite(float o) {
        this.opacite = o;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Ui.lisser(g);
        RoundRectangle2D.Double f = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, rayon, rayon);
        g.setPaint(new GradientPaint(0, 0, new Color(18, 34, 58, (int) (255 * opacite)),
                0, getHeight(), new Color(9, 20, 38, (int) (255 * opacite))));
        g.fill(f);
        g.setColor(new Color(150, 200, 255, 46));
        g.draw(f);
        g.setColor(new Color(255, 255, 255, 14));
        g.drawLine(rayon / 2, 1, getWidth() - rayon / 2, 1);
        g.dispose();
        super.paintComponent(g0);
    }
}
