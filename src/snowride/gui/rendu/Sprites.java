package snowride.gui.rendu;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Dessin procédural (Java2D pur, aucune image externe : toutes les ressources graphiques sont
 * originales) des éléments de la station. Toutes les méthodes dessinent en coordonnées de base ;
 * {@code (x, y)} est le point au sol, au centre de la base de l'objet.
 */
public final class Sprites {
    private static final double C30 = Math.sqrt(3) / 2;

    private Sprites() {
    }

    private static Path2D poly(double... xy) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            p.lineTo(xy[i], xy[i + 1]);
        }
        p.closePath();
        return p;
    }

    /** Ombre portée (parallélogramme étiré) d'un objet haut. */
    public static void ombre(Graphics2D g, double x, double y, double hauteur, double largeur, double[] dir,
                             double longueur, int alpha) {
        double dx = dir[0] * hauteur * longueur;
        double dy = dir[1] * hauteur * longueur * 0.6;
        Path2D p = poly(x - largeur, y, x + largeur, y, x + largeur + dx, y + dy, x - largeur + dx, y + dy);
        g.setColor(new Color(10, 20, 45, alpha));
        g.fill(p);
    }

    /** Sapin. */
    public static void sapin(Graphics2D g, double x, double y, double taille, int variante, boolean enneige) {
        double h = 30 * taille;
        double w = 8.5 * taille;
        Color tronc = new Color(88, 62, 44);
        g.setColor(tronc);
        g.fill(new RoundRectangle2D.Double(x - 1.2 * taille, y - 5 * taille, 2.4 * taille, 5.2 * taille, 1, 1));
        Color[] vert = {new Color(30, 86, 68), new Color(26, 74, 62), new Color(38, 100, 74)};
        Color base = vert[variante % 3];
        int etages = 3 + (variante == 1 ? 1 : 0);
        for (int k = 0; k < etages; k++) {
            double t = k / (double) etages;
            double yb = y - 4 * taille - (h - 4 * taille) * t * 0.78;
            double ht = (h - 4 * taille) * (0.5 - 0.1 * t);
            double ww = w * (1.0 - 0.58 * t);
            Path2D gauche = poly(x, yb - ht, x - ww, yb, x, yb + 1.2 * taille);
            Path2D droite = poly(x, yb - ht, x + ww, yb, x, yb + 1.2 * taille);
            g.setColor(Palette.luminosite(base, 1.25 - 0.1 * t));
            g.fill(gauche);
            g.setColor(Palette.luminosite(base, 0.72));
            g.fill(droite);
            if (enneige) {
                g.setColor(new Color(240, 247, 252, 235));
                g.fill(poly(x, yb - ht, x - ww * 0.55, yb - ht * 0.42, x - ww * 0.12, yb - ht * 0.58,
                        x + ww * 0.2, yb - ht * 0.4, x + ww * 0.52, yb - ht * 0.5));
                g.setColor(new Color(190, 208, 230, 200));
                g.fill(poly(x, yb - ht, x + ww * 0.52, yb - ht * 0.5, x + ww * 0.2, yb - ht * 0.4));
            }
        }
    }

    /** Rocher. */
    public static void rocher(Graphics2D g, double x, double y, double taille, int variante) {
        double w = 9 * taille;
        double h = (6 + variante) * taille;
        Path2D gauche = poly(x - w, y, x - w * 0.6, y - h * 0.8, x, y - h, x, y);
        Path2D droite = poly(x, y - h, x + w * 0.7, y - h * 0.65, x + w, y, x, y);
        g.setColor(new Color(150, 158, 170));
        g.fill(gauche);
        g.setColor(new Color(96, 104, 118));
        g.fill(droite);
        g.setColor(new Color(240, 246, 252, 230));
        g.fill(poly(x - w * 0.6, y - h * 0.8, x, y - h, x + w * 0.7, y - h * 0.65, x + w * 0.1, y - h * 0.62, x - w * 0.3, y - h * 0.6));
    }

    /** Prisme isométrique (pavé) : retourne rien, dessine 3 faces. */
    public static void pave(Graphics2D g, double x, double y, double largeurX, double largeurY, double h,
                            Color gauche, Color droite, Color dessus) {
        double ax = largeurX * C30;
        double ay = largeurX * 0.5;
        double bx = -largeurY * C30;
        double by = largeurY * 0.5;
        // coins de la base : O = (x, y), A = O + a, B = O + b, C = O + a + b
        double ox = x - (ax + bx) / 2;
        double oy = y - (ay + by) / 2;
        double cx = ox + ax + bx;
        double cy = oy + ay + by;
        g.setColor(gauche); // face avant gauche (côté B)
        g.fill(poly(ox + bx, oy + by, cx, cy, cx, cy - h, ox + bx, oy + by - h));
        g.setColor(droite); // face avant droite (côté A)
        g.fill(poly(ox + ax, oy + ay, cx, cy, cx, cy - h, ox + ax, oy + ay - h));
        g.setColor(dessus);
        g.fill(poly(ox, oy - h, ox + ax, oy + ay - h, cx, cy - h, ox + bx, oy + by - h));
    }

    /** Chalet de montagne en bois avec toit enneigé. */
    public static void chalet(Graphics2D g, double x, double y, double taille, int variante, int orientation,
                              boolean nuit) {
        Color[] murs = {new Color(168, 112, 74), new Color(150, 96, 62), new Color(188, 134, 90)};
        Color m = murs[variante % 3];
        double w = 15 * taille;
        double d = 11 * taille;
        double h = 10 * taille;
        pave(g, x, y, w, d, h, Palette.luminosite(m, 1.1), Palette.luminosite(m, 0.74), m);
        // toit à deux pans (coins du dessus : T0 fond, TA droite, TC avant, TB gauche)
        double ax = w * C30;
        double ay = w * 0.5;
        double bx = -d * C30;
        double by = d * 0.5;
        double t0x = x - (ax + bx) / 2;
        double t0y = y - (ay + by) / 2 - h;
        double tax = t0x + ax;
        double tay = t0y + ay;
        double tbx = t0x + bx;
        double tby = t0y + by;
        double tcx = t0x + ax + bx;
        double tcy = t0y + ay + by;
        double sail = 7.5 * taille;
        double sur = 1.6 * taille; // débord du toit
        Color bois = Palette.luminosite(m, 0.8);
        if (orientation == 0) {
            double m1x = (t0x + tbx) / 2;
            double m1y = (t0y + tby) / 2 - sail;
            double m2x = (tax + tcx) / 2;
            double m2y = (tay + tcy) / 2 - sail;
            g.setColor(bois); // pignon visible (côté droit)
            g.fill(poly(tax, tay, tcx, tcy, m2x, m2y));
            g.setColor(new Color(236, 243, 250)); // pan avant, enneigé
            g.fill(poly(m1x, m1y - sur * 0.4, m2x, m2y - sur * 0.4, tcx + sur, tcy + sur, tbx - sur, tby + sur));
            g.setColor(new Color(176, 196, 222));
            g.setStroke(new BasicStroke(0.8f));
            g.draw(new java.awt.geom.Line2D.Double(m1x, m1y - sur * 0.4, m2x, m2y - sur * 0.4));
        } else {
            double n1x = (t0x + tax) / 2;
            double n1y = (t0y + tay) / 2 - sail;
            double n2x = (tbx + tcx) / 2;
            double n2y = (tby + tcy) / 2 - sail;
            g.setColor(bois); // pignon visible (face avant gauche)
            g.fill(poly(tbx, tby, tcx, tcy, n2x, n2y));
            g.setColor(new Color(196, 212, 232)); // pan gauche (ombre)
            g.fill(poly(t0x - sur, t0y + sur * 0.3, n1x, n1y - sur * 0.4, n2x, n2y - sur * 0.4, tbx - sur, tby + sur));
            g.setColor(new Color(240, 246, 252)); // pan droit (éclairé)
            g.fill(poly(n1x, n1y - sur * 0.4, tax + sur, tay + sur * 0.3, tcx + sur, tcy + sur, n2x, n2y - sur * 0.4));
        }
        // fenêtres
        Color fen = nuit ? new Color(255, 214, 120) : new Color(60, 52, 60);
        g.setColor(fen);
        g.fill(new RoundRectangle2D.Double(x + 1.5 * taille, y - 5.5 * taille, 3 * taille, 3.2 * taille, 1, 1));
        g.fill(new RoundRectangle2D.Double(x - 5.5 * taille, y - 4.4 * taille, 3 * taille, 3.2 * taille, 1, 1));
        // cheminée
        g.setColor(new Color(110, 92, 90));
        g.fill(new RoundRectangle2D.Double(x + 3 * taille, y - h - 8 * taille, 2.4 * taille, 5 * taille, 1, 1));
    }

    /** Pylône de remontée. */
    public static void pylone(Graphics2D g, double x, double ySol, double yCable) {
        g.setColor(new Color(70, 78, 92));
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine((int) Math.round(x), (int) Math.round(ySol), (int) Math.round(x), (int) Math.round(yCable));
        g.setColor(new Color(110, 120, 138));
        g.drawLine((int) Math.round(x - 3.2), (int) Math.round(yCable), (int) Math.round(x + 3.2), (int) Math.round(yCable));
    }

    /** Gare : petit bâtiment avec toit coloré et drapeau. */
    public static void gare(Graphics2D g, double x, double y, Color accent, boolean ouverte) {
        pave(g, x, y, 17, 13, 9, new Color(209, 217, 226), new Color(150, 160, 176), new Color(232, 238, 244));
        g.setColor(ouverte ? accent : new Color(120, 126, 138));
        double ax = 17 * C30;
        double ay = 8.5;
        double bx = -13 * C30;
        double by = 6.5;
        double ox = x - (ax + bx) / 2;
        double oy = y - (ay + by) / 2 - 9;
        g.fill(poly(ox - 1.5, oy, ox + ax + 1.5, oy + ay, ox + ax + bx + 1.5, oy + ay + by, ox + bx - 1.5, oy + by));
        g.setColor(new Color(40, 50, 66));
        g.fill(new RoundRectangle2D.Double(x - 2, y - 7, 4, 7, 1, 1));
    }

    /** Skieur (de dos / de face selon le sens de déplacement). */
    public static void skieur(Graphics2D g, double x, double y, double dirX, double temps, Color veste,
                              boolean assis) {
        double sens = dirX >= 0 ? 1 : -1;
        double bob = Math.sin(temps * 9) * 0.9;
        if (assis) {
            g.setColor(new Color(40, 44, 58));
            g.fill(new RoundRectangle2D.Double(x - 2.2, y - 5.5, 4.4, 5, 2, 2));
            g.setColor(veste);
            g.fill(new RoundRectangle2D.Double(x - 2.6, y - 11, 5.2, 6.4, 2.4, 2.4));
            g.setColor(new Color(244, 214, 186));
            g.fill(new Ellipse2D.Double(x - 1.9, y - 14.4, 3.8, 3.8));
            g.setColor(Palette.luminosite(veste, 0.75));
            g.fill(new Path2D.Double(new java.awt.geom.Arc2D.Double(x - 2.2, y - 15.2, 4.4, 4, 0, 180, java.awt.geom.Arc2D.CHORD)));
            g.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(30, 34, 46));
            g.draw(new java.awt.geom.Line2D.Double(x - 2, y - 1, x - 2 + sens * 5, y + 1));
            return;
        }
        y += bob * 0.4;
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(34, 38, 52));
        g.draw(new java.awt.geom.Line2D.Double(x - sens * 5, y + 0.6, x + sens * 6.5, y - 0.6)); // skis
        g.setColor(new Color(36, 42, 64));
        g.setStroke(new BasicStroke(2.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new java.awt.geom.Line2D.Double(x - 0.5 * sens, y, x + 0.8 * sens, y - 4.2)); // jambes
        g.setColor(veste);
        g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new java.awt.geom.Line2D.Double(x + 0.8 * sens, y - 4.2, x + 1.8 * sens, y - 8.4 + bob * 0.3)); // buste penché
        g.setColor(new Color(244, 214, 186));
        g.fill(new Ellipse2D.Double(x + 1.8 * sens - 1.9, y - 12.2 + bob * 0.3, 3.8, 3.8));
        g.setColor(Palette.luminosite(veste, 0.7));
        g.fill(new java.awt.geom.Arc2D.Double(x + 1.8 * sens - 2.1, y - 12.8 + bob * 0.3, 4.2, 3.6, 0, 180, java.awt.geom.Arc2D.CHORD));
        g.setColor(new Color(240, 240, 250));
        g.setStroke(new BasicStroke(0.8f));
        g.draw(new java.awt.geom.Line2D.Double(x + 1.4 * sens, y - 7, x - 3 * sens, y - 2 + Math.sin(temps * 9) * 0.8)); // bâton
    }

    /** Cabine de télécabine / téléphérique. */
    public static void cabine(Graphics2D g, double x, double yCable, Color couleur, boolean eclairee) {
        g.setColor(new Color(60, 66, 80));
        g.setStroke(new BasicStroke(1f));
        g.draw(new java.awt.geom.Line2D.Double(x, yCable, x, yCable + 5));
        RoundRectangle2D.Double corps = new RoundRectangle2D.Double(x - 5.5, yCable + 4.5, 11, 8.6, 3.2, 3.2);
        g.setPaint(new GradientPaint((float) x, (float) (yCable + 4), Palette.luminosite(couleur, 1.2),
                (float) x, (float) (yCable + 13), Palette.luminosite(couleur, 0.78)));
        g.fill(corps);
        g.setColor(eclairee ? new Color(255, 232, 150) : new Color(205, 232, 250, 235));
        g.fill(new RoundRectangle2D.Double(x - 4.1, yCable + 6, 8.2, 3.4, 1.6, 1.6));
    }

    /** Siège de télésiège avec (ou sans) skieur assis. */
    public static void siege(Graphics2D g, double x, double yCable, Color veste, boolean occupe, double t) {
        g.setColor(new Color(60, 66, 80));
        g.setStroke(new BasicStroke(1f));
        g.draw(new java.awt.geom.Line2D.Double(x, yCable, x, yCable + 7));
        g.setColor(new Color(214, 70, 60));
        g.fill(new RoundRectangle2D.Double(x - 4.6, yCable + 6.6, 9.2, 2.2, 1.2, 1.2));
        if (occupe) {
            skieur(g, x, yCable + 7, 1, t, veste, true);
        }
    }

    /** Cercle lumineux additif (lampe, fenêtre). */
    public static void halo(Graphics2D g, double x, double y, double rayon, Color c, float intensite) {
        java.awt.RadialGradientPaint p = new java.awt.RadialGradientPaint(new Point2D.Double(x, y), (float) rayon,
                new float[] {0f, 1f}, new Color[] {Palette.alpha(c, (int) (255 * intensite)), Palette.alpha(c, 0)});
        g.setPaint(p);
        g.fill(new Ellipse2D.Double(x - rayon, y - rayon, rayon * 2, rayon * 2));
    }
}
