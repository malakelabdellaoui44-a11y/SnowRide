package snowride.gui.rendu;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.Random;

import snowride.gui.moteur.Bruit;
import snowride.gui.moteur.Environnement;

/** Ciel : dégradé selon l'heure, soleil / lune, étoiles, nuages, montagnes lointaines en parallaxe. */
public final class RenduCiel {
    private static final Bruit BRUIT = new Bruit(2026);
    private static final double[][] ETOILES = new double[160][3];

    static {
        Random r = new Random(7);
        for (double[] e : ETOILES) {
            e[0] = r.nextDouble();
            e[1] = r.nextDouble() * 0.7;
            e[2] = 0.5 + r.nextDouble() * 1.4;
        }
    }

    private RenduCiel() {
    }

    /**
     * Dessine le ciel dans tout l'écran.
     *
     * @param g   contexte
     * @param w   largeur
     * @param h   hauteur
     * @param env environnement (heure, météo)
     * @param t   temps d'animation
     * @param cx  décalage de caméra (parallaxe)
     * @param cy  décalage de caméra
     */
    public static void dessiner(Graphics2D g, int w, int h, Environnement env, double t, double cx, double cy) {
        // Le fond (dégradé, astres, étoiles, montagnes) change lentement : il est mis en cache.
        String cle = w + "x" + h + "|" + Math.round(env.getHeure() * 12) + "|" + env.getMeteo() + "|" + Math.round(cx / 24)
                + "|" + (int) (t * 1.5);
        if (!cle.equals(cleCache) || cache == null) {
            if (cache == null || cache.getWidth() != w || cache.getHeight() != h) {
                cache = new java.awt.image.BufferedImage(Math.max(1, w), Math.max(1, h), java.awt.image.BufferedImage.TYPE_INT_RGB);
            }
            Graphics2D cg = cache.createGraphics();
            cg.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            fond(cg, w, h, env, t, cx);
            cg.dispose();
            cleCache = cle;
        }
        g.drawImage(cache, 0, 0, null);
        double voile = env.getMeteo().getVoile();
        for (int k = 0; k < 7; k++) {
            double vitesse = 4 + k * 1.7;
            double x = ((k * 241 + t * vitesse) % (w + 400)) - 200;
            double y = h * (0.1 + 0.07 * k % 0.4) + Math.sin(k * 2.1) * 12;
            nuage(g, x - cx * 0.02, y, 70 + (k % 3) * 28, env, voile);
        }
    }

    private static java.awt.image.BufferedImage cache;
    private static String cleCache = "";

    private static void fond(Graphics2D g, int w, int h, Environnement env, double t, double cx) {
        Color haut = new Color(env.cielHaut());
        Color bas = new Color(env.cielBas());
        double voile = env.getMeteo().getVoile();
        Color gris = new Color(150, 165, 182);
        haut = Palette.melange(haut, Palette.luminosite(gris, env.luminosite()), voile * 0.6);
        bas = Palette.melange(bas, Palette.luminosite(gris, env.luminosite() + 0.1), voile * 0.6);
        g.setPaint(new GradientPaint(0, 0, haut, 0, h, bas));
        g.fillRect(0, 0, w, h);
        double lum = env.luminosite();
        // étoiles
        if (lum < 0.7) {
            double a = (0.7 - lum) / 0.52 * (1 - voile);
            for (double[] e : ETOILES) {
                double tw = 0.6 + 0.4 * Math.sin(t * 2 + e[0] * 50);
                g.setColor(new Color(255, 255, 255, (int) Math.max(0, Math.min(255, 200 * a * tw))));
                g.fill(new Ellipse2D.Double(e[0] * w, e[1] * h, e[2], e[2]));
            }
        }
        // astre : soleil le jour, lune la nuit
        double hr = env.getHeure();
        boolean jour = hr >= 6 && hr <= 19;
        double p = jour ? (hr - 6) / 13.0 : ((hr + 24 - 19) % 24) / 11.0;
        double ax = w * (0.08 + 0.84 * p);
        double ay = h * (0.5 - 0.40 * Math.sin(Math.PI * p));
        if (jour) {
            Color sol = Palette.melange(new Color(255, 246, 214), new Color(255, 150, 70), env.crepuscule());
            RadialGradientPaint halo = new RadialGradientPaint(new Point2D.Double(ax, ay), (float) (h * 0.35),
                    new float[] {0f, 1f}, new Color[] {Palette.alpha(sol, (int) (130 * (1 - voile * 0.7))), Palette.alpha(sol, 0)});
            g.setPaint(halo);
            g.fill(new Ellipse2D.Double(ax - h * 0.35, ay - h * 0.35, h * 0.7, h * 0.7));
            g.setColor(Palette.alpha(sol, (int) (255 * (1 - voile * 0.8))));
            g.fill(new Ellipse2D.Double(ax - 20, ay - 20, 40, 40));
        } else {
            RadialGradientPaint halo = new RadialGradientPaint(new Point2D.Double(ax, ay), (float) (h * 0.22),
                    new float[] {0f, 1f}, new Color[] {new Color(170, 200, 255, (int) (90 * (1 - voile))), new Color(170, 200, 255, 0)});
            g.setPaint(halo);
            g.fill(new Ellipse2D.Double(ax - h * 0.22, ay - h * 0.22, h * 0.44, h * 0.44));
            g.setColor(new Color(236, 242, 255, (int) (240 * (1 - voile * 0.7))));
            g.fill(new Ellipse2D.Double(ax - 15, ay - 15, 30, 30));
            g.setColor(new Color(200, 214, 240, (int) (160 * (1 - voile * 0.7))));
            g.fill(new Ellipse2D.Double(ax - 7, ay - 5, 7, 7));
        }
        // montagnes lointaines (deux plans)
        for (int plan = 0; plan < 2; plan++) {
            double par = plan == 0 ? 0.03 : 0.06;
            double base = h * (plan == 0 ? 0.58 : 0.68);
            double amp = h * (plan == 0 ? 0.20 : 0.14);
            Path2D.Double mont = new Path2D.Double();
            mont.moveTo(-10, h + 10);
            for (int x = -10; x <= w + 20; x += 14) {
                double yy = base - amp * Math.pow(BRUIT.fbm((x - cx * par) * 0.004 + plan * 17, plan * 3.1, 4), 1.4) * 1.9;
                mont.lineTo(x, yy);
            }
            mont.lineTo(w + 20, h + 10);
            mont.closePath();
            Color c0 = Palette.melange(new Color(120, 150, 190), new Color(20, 30, 60), 1 - (lum - 0.18) / 0.82);
            Color c1 = Palette.melange(bas, c0, plan == 0 ? 0.55 : 0.8);
            g.setColor(c1);
            g.fill(mont);
        }
    }

    private static void nuage(Graphics2D g, double x, double y, double r, Environnement env, double voile) {
        Color c = Palette.melange(new Color(255, 255, 255), new Color(40, 50, 80), 1 - (env.luminosite() - 0.18) / 0.82 * 1.0);
        int a = (int) (110 + 90 * voile);
        g.setColor(Palette.alpha(c, a));
        g.fill(new Ellipse2D.Double(x, y, r * 1.6, r * 0.4));
        g.fill(new Ellipse2D.Double(x + r * 0.3, y - r * 0.18, r, r * 0.45));
        g.fill(new Ellipse2D.Double(x + r * 0.7, y - r * 0.08, r * 0.9, r * 0.4));
    }
}
