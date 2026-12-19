package snowride.gui.rendu;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.util.Random;

/** Flocons de neige animés (espace écran), nombre et vent réglés par la météo. */
public final class Particules {
    private static final int MAX = 900;
    private final float[] x = new float[MAX];
    private final float[] y = new float[MAX];
    private final float[] vx = new float[MAX];
    private final float[] vy = new float[MAX];
    private final float[] taille = new float[MAX];
    private final float[] phase = new float[MAX];
    private final Random rnd = new Random(42);
    private int largeur = 1280;
    private int hauteur = 720;

    /** Crée le champ de particules. */
    public Particules() {
        for (int i = 0; i < MAX; i++) {
            reinit(i, true);
        }
    }

    private void reinit(int i, boolean partout) {
        x[i] = rnd.nextFloat() * (largeur + 200) - 100;
        y[i] = partout ? rnd.nextFloat() * hauteur : -10 - rnd.nextFloat() * 40;
        float profondeur = 0.4f + rnd.nextFloat() * 0.9f;
        taille[i] = 0.9f + profondeur * 1.6f;
        vy[i] = 28 + 70 * profondeur;
        vx[i] = -12 + rnd.nextFloat() * 10;
        phase[i] = rnd.nextFloat() * 6.28f;
    }

    /**
     * Met à jour et dessine.
     *
     * @param g      contexte graphique (espace écran)
     * @param w      largeur
     * @param h      hauteur
     * @param nombre nombre de flocons visibles
     * @param vent   vent horizontal (px/s)
     * @param dt     pas de temps
     * @param t      temps
     * @param lum    luminosité de la scène (les flocons s'assombrissent la nuit)
     */
    public void dessiner(Graphics2D g, int w, int h, int nombre, double vent, double dt, double t, double lum) {
        largeur = w;
        hauteur = h;
        int n = Math.min(MAX, nombre);
        int c = (int) (190 + 60 * lum);
        for (int i = 0; i < n; i++) {
            x[i] += (vx[i] + (float) vent) * dt + Math.sin(t * 1.3 + phase[i]) * 0.35;
            y[i] += vy[i] * dt;
            if (y[i] > h + 6 || x[i] < -120 || x[i] > w + 120) {
                reinit(i, false);
            }
            g.setColor(new Color(c, c, 255, (int) (110 + 110 * (taille[i] - 0.9) / 2.2)));
            g.fill(new Ellipse2D.Float(x[i], y[i], taille[i], taille[i]));
        }
    }
}
